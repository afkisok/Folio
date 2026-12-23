package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val GRID_SIZE = 16 // Crisp 16x16 dot matrix
private const val SAMPLE_SUB = 4
private const val SAMPLE_SIZE_PX = GRID_SIZE * SAMPLE_SUB // 64x64 downsample grid
private const val CELL_PX = 10
private const val OUTPUT_SIZE_PX = GRID_SIZE * CELL_PX // 160x160 ARGB_8888 output
private const val MAX_CACHE_KB = 24 * 1024 // 24 MB memory cap
private const val DOT_COLOR_LIGHT = 0xFF1A1A18.toInt()
private const val DOT_COLOR_DARK = 0xFFF2EFE9.toInt()

/**
 * Foreground-background hierarchical dot-matrix icon renderer:
 * 1. Uses AdaptiveIconDrawable monochrome mask (API 33+) or foreground layer directly when clean.
 * 2. Segments uniform carrier backgrounds on outer corners (or rounded-badge inset perimeter) via
 *    tight RGB color-distance masking so bright/white foreground subjects stay intact.
 * 3. Preserves mismatched full-bleed icons with crisp high-contrast luminance conversion.
 */
class AppIconRepository(context: Context) {

    private val appContext = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager

    private val cacheLock = Any()
    private val dotMatrixCache = object : LruCache<String, ImageBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val bytes = value.width * value.height * 4
            return (bytes / 1024).coerceAtLeast(1)
        }
    }

    private val _dotMatrixIcons = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    val dotMatrixIcons: StateFlow<Map<String, ImageBitmap>> = _dotMatrixIcons.asStateFlow()

    @Volatile
    private var activeIsDark: Boolean = false

    private fun cacheKey(packageName: String, isDark: Boolean): String = "$packageName|$isDark"

    suspend fun purgeLegacyDiskCache() = withContext(Dispatchers.IO) {
        try {
            val legacyDir = File(appContext.filesDir, "dot_matrix_icons")
            if (legacyDir.exists()) {
                legacyDir.deleteRecursively()
            }
        } catch (_: Exception) {
            // Safe ignore
        }
    }

    fun getCachedIcon(packageName: String, isDark: Boolean): ImageBitmap? = synchronized(cacheLock) {
        dotMatrixCache.get(cacheKey(packageName, isDark))
    }

    suspend fun ensureDotMatrixIcons(
        packages: List<String>,
        isDark: Boolean,
        prioritizeCount: Int = 6,
    ) = withContext(Dispatchers.Default) {
        activeIsDark = isDark
        if (packages.isEmpty()) {
            _dotMatrixIcons.value = emptyMap()
            return@withContext
        }

        val snapshot = LinkedHashMap<String, ImageBitmap>(packages.size)
        val missing = ArrayList<String>(packages.size)
        synchronized(cacheLock) {
            for (pkg in packages) {
                val cached = dotMatrixCache.get(cacheKey(pkg, isDark))
                if (cached != null) {
                    snapshot[pkg] = cached
                } else {
                    missing.add(pkg)
                }
            }
        }
        if (activeIsDark == isDark) {
            _dotMatrixIcons.value = snapshot.toMap()
        }

        if (missing.isEmpty()) return@withContext

        var batchCounter = 0
        for (idx in missing.indices) {
            if (activeIsDark != isDark) return@withContext
            val pkg = missing[idx]
            val rendered = renderForPackage(packageName = pkg, isDark = isDark)
            val key = cacheKey(pkg, isDark)
            synchronized(cacheLock) {
                dotMatrixCache.put(key, rendered)
            }
            snapshot[pkg] = rendered
            batchCounter++

            val shouldFlush = idx < prioritizeCount || batchCounter >= 10 || idx == missing.lastIndex
            if (shouldFlush && activeIsDark == isDark) {
                _dotMatrixIcons.value = snapshot.toMap()
                batchCounter = 0
            }
        }
    }

    suspend fun getOrRenderIcon(
        packageName: String,
        isDark: Boolean,
    ): ImageBitmap = withContext(Dispatchers.Default) {
        getCachedIcon(packageName, isDark)?.let { return@withContext it }
        val rendered = renderForPackage(packageName, isDark)
        synchronized(cacheLock) {
            dotMatrixCache.put(cacheKey(packageName, isDark), rendered)
        }
        if (activeIsDark == isDark) {
            _dotMatrixIcons.value = _dotMatrixIcons.value + (packageName to rendered)
        }
        rendered
    }

    fun clearPackage(packageName: String) {
        synchronized(cacheLock) {
            dotMatrixCache.remove(cacheKey(packageName, true))
            dotMatrixCache.remove(cacheKey(packageName, false))
        }
        _dotMatrixIcons.value = _dotMatrixIcons.value - packageName
    }

    private fun renderForPackage(
        packageName: String,
        isDark: Boolean,
    ): ImageBitmap {
        val drawable = try {
            packageManager.getApplicationIcon(packageName)
        } catch (_: Exception) {
            null
        }
        val bitmap = if (drawable != null) {
            renderDotMatrixBitmap(drawable = drawable, isDark = isDark)
        } else {
            createPlaceholderDotBitmap(isDark = isDark)
        }
        return bitmap.asImageBitmap()
    }

    companion object {

        private enum class SampleKind {
            MONOCHROME_ALPHA,
            ADAPTIVE_FOREGROUND,
            COMPOSITE,
        }

        private data class SourceSample(
            val pixels: IntArray,
            val kind: SampleKind,
        )

        /**
         * Converts any [Drawable] into a sharp 16×16 dot-matrix [Bitmap] using a hierarchical
         * foreground-background pipeline without monogram substitution.
         */
        fun renderDotMatrixBitmap(
            drawable: Drawable,
            isDark: Boolean,
        ): Bitmap {
            val sample = renderSourceSample(drawable)
            val grid = when (sample.kind) {
                SampleKind.MONOCHROME_ALPHA -> sampleAlphaGrid(sample.pixels)
                SampleKind.ADAPTIVE_FOREGROUND -> sampleForegroundSilhouetteGrid(sample.pixels, isDark)
                SampleKind.COMPOSITE -> sampleHierarchicalGrid(sample.pixels, isDark)
            }

            return if (grid.any { it > 0f }) {
                drawDotMatrix(grid, isDark)
            } else {
                val alphaFallback = sampleAlphaGrid(sample.pixels)
                if (alphaFallback.any { it > 0f }) {
                    drawDotMatrix(alphaFallback, isDark)
                } else {
                    createPlaceholderDotBitmap(isDark)
                }
            }
        }

        private fun renderSourceSample(drawable: Drawable): SourceSample {
            val bitmap = Bitmap.createBitmap(SAMPLE_SIZE_PX, SAMPLE_SIZE_PX, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val pixels = IntArray(SAMPLE_SIZE_PX * SAMPLE_SIZE_PX)

            if (drawable is AdaptiveIconDrawable) {
                val safeInset = (SAMPLE_SIZE_PX * 0.18f).toInt()

                // Tier 1a: Explicit system monochrome layer (API 33+)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val mono = try { drawable.monochrome } catch (_: Exception) { null }
                    if (mono != null) {
                        val drew = try {
                            mono.setBounds(
                                -safeInset,
                                -safeInset,
                                SAMPLE_SIZE_PX + safeInset,
                                SAMPLE_SIZE_PX + safeInset,
                            )
                            mono.draw(canvas)
                            true
                        } catch (_: Exception) {
                            false
                        }
                        if (drew && hasVisibleAlpha(bitmap)) {
                            bitmap.getPixels(pixels, 0, SAMPLE_SIZE_PX, 0, 0, SAMPLE_SIZE_PX, SAMPLE_SIZE_PX)
                            if (!bitmap.isRecycled) bitmap.recycle()
                            return SourceSample(pixels, SampleKind.MONOCHROME_ALPHA)
                        }
                        bitmap.eraseColor(0)
                    }
                }

                // Tier 1b: AdaptiveIconDrawable foreground layer directly
                val fg = try { drawable.foreground } catch (_: Exception) { null }
                if (fg != null) {
                    val drewFg = try {
                        fg.setBounds(
                            -safeInset,
                            -safeInset,
                            SAMPLE_SIZE_PX + safeInset,
                            SAMPLE_SIZE_PX + safeInset,
                        )
                        fg.draw(canvas)
                        true
                    } catch (_: Exception) {
                        false
                    }
                    if (drewFg && hasVisibleAlpha(bitmap)) {
                        bitmap.getPixels(pixels, 0, SAMPLE_SIZE_PX, 0, 0, SAMPLE_SIZE_PX, SAMPLE_SIZE_PX)
                        // If foreground itself uses transparent outer corners and no full-bleed carrier,
                        // keep it cleanly segmented without background bleed.
                        if (detectCarrierColor(pixels) == null) {
                            if (!bitmap.isRecycled) bitmap.recycle()
                            return SourceSample(pixels, SampleKind.ADAPTIVE_FOREGROUND)
                        }
                        // Foreground baked its own opaque carrier; classify hierarchically below.
                        if (!bitmap.isRecycled) bitmap.recycle()
                        return SourceSample(pixels, SampleKind.COMPOSITE)
                    }
                    bitmap.eraseColor(0)
                }
            }

            // Tier 2: Legacy / composite drawable
            try {
                drawable.setBounds(0, 0, SAMPLE_SIZE_PX, SAMPLE_SIZE_PX)
                drawable.draw(canvas)
            } catch (_: Exception) {
                // Leave blank
            }
            bitmap.getPixels(pixels, 0, SAMPLE_SIZE_PX, 0, 0, SAMPLE_SIZE_PX, SAMPLE_SIZE_PX)
            if (!bitmap.isRecycled) bitmap.recycle()
            return SourceSample(pixels, SampleKind.COMPOSITE)
        }

        private fun hasVisibleAlpha(bitmap: Bitmap): Boolean {
            for (y in 0 until bitmap.height step 2) {
                for (x in 0 until bitmap.width step 2) {
                    if (((bitmap.getPixel(x, y) ushr 24) and 0xFF) > 24) return true
                }
            }
            return false
        }

        private fun sampleAlphaGrid(pixels: IntArray): FloatArray {
            val grid = FloatArray(GRID_SIZE * GRID_SIZE)
            val cellArea = (SAMPLE_SUB * SAMPLE_SUB).toFloat()
            for (gy in 0 until GRID_SIZE) {
                val startY = gy * SAMPLE_SUB
                for (gx in 0 until GRID_SIZE) {
                    val startX = gx * SAMPLE_SUB
                    var alphaSum = 0f
                    for (dy in 0 until SAMPLE_SUB) {
                        val rowOffset = (startY + dy) * SAMPLE_SIZE_PX + startX
                        for (dx in 0 until SAMPLE_SUB) {
                            alphaSum += ((pixels[rowOffset + dx] ushr 24) and 0xFF) / 255f
                        }
                    }
                    grid[gy * GRID_SIZE + gx] = applyContrastCurve((alphaSum / cellArea).coerceIn(0f, 1f))
                }
            }
            return grid
        }

        private fun sampleForegroundSilhouetteGrid(pixels: IntArray, isDark: Boolean): FloatArray {
            val grid = FloatArray(GRID_SIZE * GRID_SIZE)
            val cellArea = (SAMPLE_SUB * SAMPLE_SUB).toFloat()
            for (gy in 0 until GRID_SIZE) {
                val startY = gy * SAMPLE_SUB
                for (gx in 0 until GRID_SIZE) {
                    val startX = gx * SAMPLE_SUB
                    var scoreSum = 0f
                    for (dy in 0 until SAMPLE_SUB) {
                        val rowOffset = (startY + dy) * SAMPLE_SIZE_PX + startX
                        for (dx in 0 until SAMPLE_SUB) {
                            val c = pixels[rowOffset + dx]
                            val a = ((c ushr 24) and 0xFF) / 255f
                            if (a <= 0.10f) continue
                            val lum = rgbLuminance(c)
                            val tonalWeight = if (isDark) lum else (1f - lum)
                            scoreSum += a * (0.74f + 0.26f * tonalWeight)
                        }
                    }
                    grid[gy * GRID_SIZE + gx] = applyContrastCurve((scoreSum / cellArea).coerceIn(0f, 1f))
                }
            }
            return grid
        }

        private fun sampleHierarchicalGrid(pixels: IntArray, isDark: Boolean): FloatArray {
            val carrierColor = detectCarrierColor(pixels)
            if (carrierColor != null) {
                return sampleBackgroundMaskedGrid(pixels, carrierColor)
            }

            // If corners are transparent and there's no rounded badge carrier, render pure silhouette
            val outerCorners = samplePatchColors(pixels, insetPx = 2)
            val transparentCorners = outerCorners.count { it == null }
            if (transparentCorners >= 3) {
                return sampleForegroundSilhouetteGrid(pixels, isDark)
            }

            // Full-bleed icon with mismatched outer corners: preserve entire illustration with crisp luminance
            val grid = FloatArray(GRID_SIZE * GRID_SIZE)
            val cellArea = (SAMPLE_SUB * SAMPLE_SUB).toFloat()
            for (gy in 0 until GRID_SIZE) {
                val startY = gy * SAMPLE_SUB
                for (gx in 0 until GRID_SIZE) {
                    val startX = gx * SAMPLE_SUB
                    var scoreSum = 0f
                    for (dy in 0 until SAMPLE_SUB) {
                        val rowOffset = (startY + dy) * SAMPLE_SIZE_PX + startX
                        for (dx in 0 until SAMPLE_SUB) {
                            val c = pixels[rowOffset + dx]
                            val a = ((c ushr 24) and 0xFF) / 255f
                            if (a <= 0.10f) continue
                            val lum = rgbLuminance(c)
                            val raw = if (isDark) lum else (1f - lum)
                            scoreSum += a * raw
                        }
                    }
                    grid[gy * GRID_SIZE + gx] = applyContrastCurve((scoreSum / cellArea).coerceIn(0f, 1f))
                }
            }
            return grid
        }

        private fun sampleBackgroundMaskedGrid(pixels: IntArray, bgColor: Int): FloatArray {
            val bgR = (bgColor ushr 16) and 0xFF
            val bgG = (bgColor ushr 8) and 0xFF
            val bgB = bgColor and 0xFF
            val bgLum = rgbLuminance(bgColor)

            val grid = FloatArray(GRID_SIZE * GRID_SIZE)
            val cellArea = (SAMPLE_SUB * SAMPLE_SUB).toFloat()
            val hardCut = 28f
            val softCut = 48f

            for (gy in 0 until GRID_SIZE) {
                val startY = gy * SAMPLE_SUB
                for (gx in 0 until GRID_SIZE) {
                    val startX = gx * SAMPLE_SUB
                    var scoreSum = 0f
                    for (dy in 0 until SAMPLE_SUB) {
                        val rowOffset = (startY + dy) * SAMPLE_SIZE_PX + startX
                        for (dx in 0 until SAMPLE_SUB) {
                            val c = pixels[rowOffset + dx]
                            val a = ((c ushr 24) and 0xFF) / 255f
                            if (a <= 0.12f) continue
                            val r = (c ushr 16) and 0xFF
                            val g = (c ushr 8) and 0xFF
                            val b = c and 0xFF
                            val dist = colorDistance(r, g, b, bgR, bgG, bgB)
                            if (dist <= hardCut) continue
                            val mask = ((dist - hardCut) / (softCut - hardCut)).coerceIn(0f, 1f)
                            val lumDelta = abs(rgbLuminance(c) - bgLum).coerceIn(0f, 1f)
                            scoreSum += a * mask * (0.80f + 0.20f * lumDelta)
                        }
                    }
                    grid[gy * GRID_SIZE + gx] = applyContrastCurve((scoreSum / cellArea).coerceIn(0f, 1f))
                }
            }
            return grid
        }

        /**
         * Detects a uniform carrier background color by checking the 4 outer corners first, then
         * checking the 18%-inset perimeter for rounded-rect / squircle carrier badges (only if an
         * inner foreground subject with distinct color exists inside the badge).
         */
        private fun detectCarrierColor(pixels: IntArray): Int? {
            val outer = samplePatchColors(pixels, insetPx = 2)
            findConsensusColor(outer, tolerance = 38f)?.let { return it }

            val transparentOuter = outer.count { it == null }
            if (transparentOuter >= 3) {
                val badgeInset = (SAMPLE_SIZE_PX * 0.18f).toInt().coerceAtLeast(6)
                val inner = samplePatchColors(pixels, insetPx = badgeInset)
                val badgeBg = findConsensusColor(inner, tolerance = 34f)
                if (badgeBg != null && hasDistinctInteriorForeground(pixels, badgeBg)) {
                    return badgeBg
                }
            }
            return null
        }

        private fun samplePatchColors(pixels: IntArray, insetPx: Int): List<Int?> {
            val maxCoord = (SAMPLE_SIZE_PX - insetPx - 2).coerceAtLeast(insetPx)
            val coords = listOf(
                insetPx to insetPx,
                maxCoord to insetPx,
                insetPx to maxCoord,
                maxCoord to maxCoord,
            )
            return coords.map { (sx, sy) ->
                var rSum = 0
                var gSum = 0
                var bSum = 0
                var count = 0
                for (dy in 0..1) {
                    val y = (sy + dy).coerceIn(0, SAMPLE_SIZE_PX - 1)
                    for (dx in 0..1) {
                        val x = (sx + dx).coerceIn(0, SAMPLE_SIZE_PX - 1)
                        val c = pixels[y * SAMPLE_SIZE_PX + x]
                        if (((c ushr 24) and 0xFF) >= 160) {
                            rSum += (c ushr 16) and 0xFF
                            gSum += (c ushr 8) and 0xFF
                            bSum += c and 0xFF
                            count++
                        }
                    }
                }
                if (count >= 2) {
                    (0xFF shl 24) or ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
                } else {
                    null
                }
            }
        }

        private fun findConsensusColor(samples: List<Int?>, tolerance: Float): Int? {
            val opaque = samples.filterNotNull()
            if (opaque.size < 3) return null

            for (seed in opaque) {
                val sr = (seed ushr 16) and 0xFF
                val sg = (seed ushr 8) and 0xFF
                val sb = seed and 0xFF
                val matching = opaque.filter { c ->
                    colorDistance(
                        (c ushr 16) and 0xFF,
                        (c ushr 8) and 0xFF,
                        c and 0xFF,
                        sr,
                        sg,
                        sb,
                    ) <= tolerance
                }
                if (matching.size >= 3) {
                    val avgR = matching.sumOf { (it ushr 16) and 0xFF } / matching.size
                    val avgG = matching.sumOf { (it ushr 8) and 0xFF } / matching.size
                    val avgB = matching.sumOf { it and 0xFF } / matching.size
                    return (0xFF shl 24) or (avgR shl 16) or (avgG shl 8) or avgB
                }
            }
            return null
        }

        private fun hasDistinctInteriorForeground(pixels: IntArray, carrier: Int): Boolean {
            val cr = (carrier ushr 16) and 0xFF
            val cg = (carrier ushr 8) and 0xFF
            val cb = carrier and 0xFF
            val margin = (SAMPLE_SIZE_PX * 0.22f).toInt()
            var total = 0
            var distinct = 0
            for (y in margin until (SAMPLE_SIZE_PX - margin) step 2) {
                for (x in margin until (SAMPLE_SIZE_PX - margin) step 2) {
                    val c = pixels[y * SAMPLE_SIZE_PX + x]
                    if (((c ushr 24) and 0xFF) < 120) continue
                    total++
                    val dist = colorDistance(
                        (c ushr 16) and 0xFF,
                        (c ushr 8) and 0xFF,
                        c and 0xFF,
                        cr,
                        cg,
                        cb,
                    )
                    if (dist > 44f) distinct++
                }
            }
            return total > 0 && (distinct.toFloat() / total.toFloat()) >= 0.04f
        }

        private fun applyContrastCurve(raw: Float): Float {
            if (raw < 0.16f) return 0f
            val normalized = ((raw - 0.16f) / 0.84f).coerceIn(0f, 1f)
            // Crisp S-curve boost without gray-wash compression
            val curved = normalized.pow(0.82f)
            return (0.20f + 0.80f * curved).coerceIn(0f, 1f)
        }

        private fun rgbLuminance(argb: Int): Float {
            val r = ((argb ushr 16) and 0xFF) / 255f
            val g = ((argb ushr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            return 0.299f * r + 0.587f * g + 0.114f * b
        }

        private fun colorDistance(r1: Int, g1: Int, b1: Int, r2: Int, g2: Int, b2: Int): Float {
            val dr = (r1 - r2).toFloat()
            val dg = (g1 - g2).toFloat()
            val db = (b1 - b2).toFloat()
            return sqrt(dr * dr + dg * dg + db * db)
        }

        private fun drawDotMatrix(grid: FloatArray, isDark: Boolean): Bitmap {
            val out = Bitmap.createBitmap(OUTPUT_SIZE_PX, OUTPUT_SIZE_PX, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val cellSize = CELL_PX.toFloat()

            val rMin = cellSize * 0.16f
            val rMax = cellSize * 0.44f
            val baseRgb = if (isDark) (DOT_COLOR_DARK and 0x00FFFFFF) else (DOT_COLOR_LIGHT and 0x00FFFFFF)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }

            for (gy in 0 until GRID_SIZE) {
                val cy = (gy + 0.5f) * cellSize
                for (gx in 0 until GRID_SIZE) {
                    val value = grid[gy * GRID_SIZE + gx]
                    if (value <= 0f) continue

                    val radius = rMin + (rMax - rMin) * value
                    val alphaByte = (255f * (0.52f + 0.48f * value)).roundToInt().coerceIn(0, 255)
                    paint.color = (alphaByte shl 24) or baseRgb

                    val cx = (gx + 0.5f) * cellSize
                    canvas.drawCircle(cx, cy, radius, paint)
                }
            }
            return out
        }

        private fun createPlaceholderDotBitmap(isDark: Boolean): Bitmap {
            val out = Bitmap.createBitmap(OUTPUT_SIZE_PX, OUTPUT_SIZE_PX, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = if (isDark) DOT_COLOR_DARK else DOT_COLOR_LIGHT
            }
            val center = OUTPUT_SIZE_PX / 2f
            val step = CELL_PX * 2.6f
            val r = CELL_PX * 0.38f
            for (dy in -1..1) {
                for (dx in -1..1) {
                    if (dx == 0 && dy == 0) {
                        canvas.drawCircle(center, center, r * 1.06f, paint)
                    } else if (abs(dx) + abs(dy) == 1) {
                        canvas.drawCircle(center + dx * step, center + dy * step, r * 0.84f, paint)
                    }
                }
            }
            return out
        }

        /**
         * Safely converts any [Drawable] (such as shortcut icons) into a crisp ARGB_8888
         * bitmap without unsafe casts. Returns null if rendering fails.
         */
        fun drawableToBitmap(
            drawable: Drawable,
            sizePx: Int = 128,
            fillBackground: Boolean = false,
        ): Bitmap? {
            return try {
                val safeSize = sizePx.coerceIn(16, 512)
                if (!fillBackground && drawable is BitmapDrawable) {
                    val src = drawable.bitmap
                    if (src != null && !src.isRecycled && src.width > 0 && src.height > 0) {
                        return if (src.width <= safeSize && src.height <= safeSize) {
                            src.copy(Bitmap.Config.ARGB_8888, false)
                        } else {
                            Bitmap.createScaledBitmap(src, safeSize, safeSize, true)
                        }
                    }
                }
                val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                if (fillBackground) {
                    canvas.drawColor(android.graphics.Color.WHITE)
                }
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bitmap
            } catch (_: Exception) {
                null
            }
        }
    }
}
