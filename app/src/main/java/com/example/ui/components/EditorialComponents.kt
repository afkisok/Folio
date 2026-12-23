package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.ui.theme.FolioRadii
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.SquircleShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Physical elevation hierarchy communicating exact spatial distance from the canvas.
 */
enum class ElevationLevel {
    L0_RECESSED,
    L1_FLAT,
    L2_STANDARD,
    L3_HERO,
    L4_OVERLAY,
}

/**
 * Motion profiles per specification:
 * - calmSpring: critically damped, zero-jitter settle for layout/resize/expand
 * - tactileSpring: crisp, critically damped press feel for buttons, tiles, and rows
 * - snappySpring: ultra-smooth minimal-overshoot settle for sliding pill indicators & handles
 * - colorSpec: clean 150ms easing for color transitions (prevents RGB spring overshoot/flicker)
 */
object FolioMotion {
    fun <T> calmSpring(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.90f,
        stiffness = 340f,
    )

    fun calmSizeSpring(): FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 380f,
    )

    fun <T> subtleSpring(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.88f,
        stiffness = 340f,
    )

    fun <T> fadeSpring(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 360f,
    )

    fun <T> tactileSpring(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.86f,
        stiffness = 430f,
    )

    fun <T> snappySpring(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.90f,
        stiffness = 460f,
    )

    fun <T> colorSpec(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 500f,
    )
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
        scale == 0f
    }
}

/**
 * Flush 1dp top-edge specular rim highlight that wraps smoothly around rounded corners
 * using a multi-stop vertical falloff with a subtle soft center sheen.
 */
fun Modifier.topEdgeSpecularRim(
    shape: Shape,
    color: Color,
    fadeHeight: Dp = 36.dp,
): Modifier = if (color.alpha <= 0f) {
    this
} else {
    this.drawWithContent {
        drawContent()
        val strokePx = 1.dp.toPx()
        val fadeEndPx = fadeHeight.toPx().coerceAtMost(size.height).coerceAtLeast(1f)
        val verticalGradient = Brush.verticalGradient(
            0f to color,
            0.28f to color.copy(alpha = color.alpha * 0.60f),
            0.62f to color.copy(alpha = color.alpha * 0.18f),
            1f to Color.Transparent,
            startY = 0f,
            endY = fadeEndPx,
        )
        val centerSheen = Brush.radialGradient(
            0f to color.copy(alpha = color.alpha * 0.45f),
            0.65f to color.copy(alpha = color.alpha * 0.12f),
            1f to Color.Transparent,
            center = Offset(size.width * 0.5f, 0f),
            radius = (size.width * 0.52f).coerceAtLeast(1f),
        )
        val outline = shape.createOutline(size, layoutDirection, this)
        val shapePath = Path().apply { addOutline(outline) }
        drawContext.canvas.save()
        drawContext.canvas.clipPath(shapePath)
        drawPath(
            path = shapePath,
            brush = verticalGradient,
            style = Stroke(width = strokePx * 2f),
        )
        drawPath(
            path = shapePath,
            brush = centerSheen,
            style = Stroke(width = strokePx * 1.6f),
        )
        drawContext.canvas.restore()
    }
}

/**
 * Cached deterministic monochrome micro-grain shader tile (96×96, zero per-frame allocations)
 * to eliminate 8-bit color banding across dark-mode gradients and lend matte-metal tactility.
 */
private object DarkSurfaceGrainCache {
    private const val TILE_SIZE = 96

    val brush: ShaderBrush by lazy {
        val pixels = IntArray(TILE_SIZE * TILE_SIZE)
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                var h = (x * 374761393) xor (y * 668265263)
                h = (h xor (h ushr 13)) * 1274126177
                val n = ((h xor (h ushr 16)) and 0xFF) // 0..255 uniform noise
                // Center-weighted bipolar monochrome grain: subtle +/- speckles, ultra-low opacity
                val centered = n - 128
                val isLight = centered >= 0
                val mag = (abs(centered) / 128f)
                // Shaped grain density so ~35% texels carry ultra-subtle 1..7 alpha
                val alphaByte = (mag * mag * 7.5f).toInt().coerceIn(0, 8)
                val rgb = if (isLight) 0xFFFFFF else 0x000000
                pixels[y * TILE_SIZE + x] = (alphaByte shl 24) or rgb
            }
        }
        val bmp = android.graphics.Bitmap.createBitmap(
            pixels,
            TILE_SIZE,
            TILE_SIZE,
            android.graphics.Bitmap.Config.ARGB_8888,
        ).asImageBitmap()
        ShaderBrush(ImageShader(bmp, TileMode.Repeated, TileMode.Repeated))
    }
}

/**
 * Refined overhead highlight wash for elevated dark-mode planes: combines a smooth
 * multi-stop exponential vertical falloff, an understated top-center ambient glow, and
 * an ultra-subtle monochrome micro-grain texture so surfaces read like matte anodized slate
 * without gradient banding.
 */
fun Modifier.darkTopHighlightGradient(
    peakAlpha: Float = 0.036f,
    fadeHeight: Dp = 64.dp,
): Modifier = if (peakAlpha <= 0f) {
    this
} else {
    this.drawBehind {
        val fadeEndPx = fadeHeight.toPx().coerceAtMost(size.height).coerceAtLeast(1f)
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = peakAlpha),
                0.20f to Color.White.copy(alpha = peakAlpha * 0.56f),
                0.50f to Color.White.copy(alpha = peakAlpha * 0.20f),
                0.80f to Color.White.copy(alpha = peakAlpha * 0.04f),
                1f to Color.Transparent,
                startY = 0f,
                endY = fadeEndPx,
            )
        )
        val glowRadius = (size.width * 0.65f).coerceAtLeast(1f)
        drawRect(
            brush = Brush.radialGradient(
                0f to Color.White.copy(alpha = peakAlpha * 0.42f),
                0.55f to Color.White.copy(alpha = peakAlpha * 0.12f),
                1f to Color.Transparent,
                center = Offset(size.width * 0.5f, 0f),
                radius = glowRadius,
            )
        )
        // Ultra-subtle monochrome micro-grain pass breaking dark-mode banding
        drawRect(
            brush = DarkSurfaceGrainCache.brush,
            alpha = 0.85f,
        )
    }
}

/**
 * Flush 1dp bottom-edge specular catchlight that curves smoothly around rounded recessed planes
 * (search bars, text inputs, trays, and segmented tracks).
 */
fun Modifier.bottomEdgeSpecularRim(
    shape: Shape,
    color: Color,
    fadeHeight: Dp = 20.dp,
): Modifier = if (color.alpha <= 0f) {
    this
} else {
    this.drawWithContent {
        drawContent()
        val strokePx = 1.dp.toPx()
        val fadeStartPx = (size.height - fadeHeight.toPx()).coerceAtLeast(0f)
        val gradient = Brush.verticalGradient(
            colors = listOf(Color.Transparent, color),
            startY = fadeStartPx,
            endY = size.height.coerceAtLeast(1f),
        )
        val outline = shape.createOutline(size, layoutDirection, this)
        val shapePath = Path().apply { addOutline(outline) }
        drawContext.canvas.save()
        drawContext.canvas.clipPath(shapePath)
        drawPath(
            path = shapePath,
            brush = gradient,
            style = Stroke(width = strokePx * 2f),
        )
        drawContext.canvas.restore()
    }
}

/**
 * L0 Recessed tray smooth inward shadow + faint dark-mode bottom catchlight.
 */
fun Modifier.recessedTrayDepth(
    shape: Shape,
    insetShadowColor: Color,
    bottomCatchlight: Color,
): Modifier = this.drawWithContent {
    drawContent()
    val outline = shape.createOutline(size, layoutDirection, this)
    val clipPath = Path().apply { addOutline(outline) }
    val topDepthPx = 18.dp.toPx().coerceAtMost(size.height * 0.55f)
    val sideDepthPx = 10.dp.toPx().coerceAtMost(size.width * 0.12f)
    drawContext.canvas.save()
    drawContext.canvas.clipPath(clipPath)
    // Multi-stop smooth top inward shadow
    drawRect(
        brush = Brush.verticalGradient(
            0f to insetShadowColor,
            0.35f to insetShadowColor.copy(alpha = insetShadowColor.alpha * 0.45f),
            0.72f to insetShadowColor.copy(alpha = insetShadowColor.alpha * 0.12f),
            1f to Color.Transparent,
            startY = 0f,
            endY = topDepthPx,
        )
    )
    // Whisper-soft side shadows
    drawRect(
        brush = Brush.horizontalGradient(
            0f to insetShadowColor.copy(alpha = insetShadowColor.alpha * 0.35f),
            0.5f to insetShadowColor.copy(alpha = insetShadowColor.alpha * 0.10f),
            1f to Color.Transparent,
            startX = 0f,
            endX = sideDepthPx,
        )
    )
    drawRect(
        brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.5f to insetShadowColor.copy(alpha = insetShadowColor.alpha * 0.10f),
            1f to insetShadowColor.copy(alpha = insetShadowColor.alpha * 0.35f),
            startX = size.width - sideDepthPx,
            endX = size.width,
        )
    )
    // Faint dark-mode bottom catchlight
    if (bottomCatchlight.alpha > 0f) {
        val strokePx = 1.dp.toPx()
        val fadeStartPx = (size.height - 16.dp.toPx()).coerceAtLeast(0f)
        drawPath(
            path = clipPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, bottomCatchlight),
                startY = fadeStartPx,
                endY = size.height.coerceAtLeast(1f),
            ),
            style = Stroke(width = strokePx * 1.5f),
        )
    }
    drawContext.canvas.restore()
}

/**
 * Intentional dashed void outline reserved exclusively for empty/canceled states.
 */
fun Modifier.dashedVoidOutline(
    shape: Shape,
    color: Color,
    strokeWidth: Dp = 1.dp,
): Modifier = this.drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply { addOutline(outline) }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = strokeWidth.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f),
        ),
    )
}

/**
 * Borderless elevated tonal surface following the strict L0–L4 hierarchy.
 */
@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    shape: Shape = SquircleShape(FolioRadii.HeroCard),
    elevationLevel: ElevationLevel = ElevationLevel.L1_FLAT,
    containerColor: Color = when (elevationLevel) {
        ElevationLevel.L0_RECESSED -> FolioThemeTokens.palette.tray
        ElevationLevel.L1_FLAT,
        ElevationLevel.L3_HERO,
        -> FolioThemeTokens.palette.surface
        ElevationLevel.L2_STANDARD,
        ElevationLevel.L4_OVERLAY,
        -> FolioThemeTokens.palette.floating
    },
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val shadowDp = when (elevationLevel) {
        ElevationLevel.L0_RECESSED, ElevationLevel.L1_FLAT -> 0.dp
        ElevationLevel.L2_STANDARD -> 8.dp
        ElevationLevel.L3_HERO -> if (palette.isDark) 14.dp else 12.dp
        ElevationLevel.L4_OVERLAY -> 20.dp
    }
    val shadowColor = when (elevationLevel) {
        ElevationLevel.L2_STANDARD -> palette.shadowContact
        else -> palette.shadowAmbient
    }

    val shadowMod = if (shadowDp > 0.dp) {
        Modifier.shadow(
            elevation = shadowDp,
            shape = shape,
            ambientColor = shadowColor,
            spotColor = shadowColor,
            clip = false,
        )
    } else {
        Modifier
    }

    val rimMod = if (palette.isDark) {
        when (elevationLevel) {
            ElevationLevel.L0_RECESSED -> Modifier.bottomEdgeSpecularRim(shape, palette.catchlightL0)
            ElevationLevel.L1_FLAT -> Modifier.topEdgeSpecularRim(shape, palette.rimL1)
            ElevationLevel.L2_STANDARD -> Modifier.topEdgeSpecularRim(shape, palette.rimL2)
            ElevationLevel.L3_HERO -> Modifier.topEdgeSpecularRim(shape, palette.rimL3)
            ElevationLevel.L4_OVERLAY -> Modifier.topEdgeSpecularRim(shape, palette.rimL4)
        }
    } else {
        Modifier
    }

    val surfaceHighlightMod = if (palette.isDark) {
        when (elevationLevel) {
            ElevationLevel.L0_RECESSED -> Modifier
            ElevationLevel.L1_FLAT -> Modifier.darkTopHighlightGradient(peakAlpha = 0.026f, fadeHeight = 52.dp)
            ElevationLevel.L2_STANDARD -> Modifier.darkTopHighlightGradient(peakAlpha = 0.032f, fadeHeight = 64.dp)
            ElevationLevel.L3_HERO -> Modifier.darkTopHighlightGradient(peakAlpha = 0.038f, fadeHeight = 84.dp)
            ElevationLevel.L4_OVERLAY -> Modifier.darkTopHighlightGradient(peakAlpha = 0.042f, fadeHeight = 88.dp)
        }
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .then(shadowMod)
            .clip(shape)
            .then(rimMod),
        shape = shape,
        color = containerColor,
        border = null,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = surfaceHighlightMod, content = content)
    }
}

/**
 * Low-opacity internal structural seam strictly inside surfaces (rgba 0.06 light / 0.075 dark).
 */
@Composable
fun EditorialDivider(
    modifier: Modifier = Modifier,
    startPadding: Dp = 0.dp,
    endPadding: Dp = 0.dp,
) {
    HorizontalDivider(
        modifier = modifier.padding(start = startPadding, end = endPadding),
        thickness = 1.dp,
        color = FolioThemeTokens.palette.seam,
    )
}

@Composable
fun MicroLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = FolioThemeTokens.palette.inkSecondary,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = modifier,
    )
}

@Composable
fun CrimsonPeriodDot(
    modifier: Modifier = Modifier,
    size: Dp = 7.dp,
) {
    val palette = FolioThemeTokens.palette
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(palette.crimson)
    )
}

/**
 * Borderless capsule pill button with snappy tactile compression (0.945f on press)
 * and optional L2 detached floating shadow + specular rim.
 */
@Composable
fun EditorialPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    detached: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null,
    contentDesc: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
) {
    val palette = FolioThemeTokens.palette
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val baseBg = if (filled) palette.inkPrimary else palette.tray
    val pressedBg = if (filled) palette.inkPrimary.copy(alpha = 0.88f) else palette.pressed
    val bg by animateColorAsState(
        targetValue = if (pressed && enabled) pressedBg else baseBg,
        animationSpec = if (reducedMotion) snap() else FolioMotion.colorSpec(),
        label = "pill_bg",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.965f else 1f,
        animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
        label = "pill_scale",
    )
    val contentColor = if (filled) palette.canvas else palette.inkPrimary
    val pillShape = RoundedCornerShape(percent = 50)

    val shadowMod = if (detached && enabled) {
        Modifier.shadow(
            elevation = if (pressed) 3.dp else 7.dp,
            shape = pillShape,
            ambientColor = palette.shadowContact,
            spotColor = palette.shadowContact,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .then(
                if (contentDesc != null) {
                    Modifier.semantics { contentDescription = contentDesc }
                } else {
                    Modifier
                }
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .then(shadowMod)
                .clip(pillShape)
                .background(bg)
                .then(
                    if (palette.isDark && !filled) {
                        Modifier
                            .darkTopHighlightGradient(peakAlpha = 0.034f, fadeHeight = 32.dp)
                            .topEdgeSpecularRim(pillShape, palette.rimL2, fadeHeight = 28.dp)
                    } else {
                        Modifier
                    }
                )
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Box(modifier = Modifier.padding(end = 6.dp)) { leadingIcon() }
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (filled) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
            )
            if (trailingIcon != null) {
                Box(modifier = Modifier.padding(start = 6.dp)) { trailingIcon() }
            }
        }
    }
}

/**
 * Secondary row with subtle translucent tonal wash + delicate horizontal nudge
 * (2dp right) on active press, preserving clean typography baselines and rims.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TactileRow(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    minHeight: Dp = 56.dp,
    content: @Composable () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val washColor = if (palette.isDark) {
        Color.White.copy(alpha = 0.035f)
    } else {
        palette.hover
    }
    val bg by animateColorAsState(
        targetValue = if (pressed) washColor else Color.Transparent,
        animationSpec = if (reducedMotion) snap() else FolioMotion.colorSpec(),
        label = "row_bg",
    )
    val nudgeX by animateDpAsState(
        targetValue = if (pressed && !reducedMotion) 1.5.dp else 0.dp,
        animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
        label = "row_nudge",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = minHeight)
            .background(bg)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = nudgeX.toPx() }
        ) {
            content()
        }
    }
}

data class RecessedPillOption(
    val label: String,
    val testTag: String,
    val showDropdownIndicator: Boolean = false,
)

/**
 * Recessed outer capsule pill containing filter options and a fluid sliding active pill:
 * - Holding any unselected option stretches the active pill toward it, scaling directly
 *   with the horizontal distance from the current selection and capped at 25% of the smallest option width.
 * - Height remains strictly invariant across stretch, glide, and press interactions.
 * - Animating left and right edges with critically damped springs keeps the outer left or right edge
 *   constant and flush when stretching at or settling onto either end of the selector.
 */
@Composable
fun RecessedPillSelector(
    options: List<RecessedPillOption>,
    selectedIndex: Int,
    reducedMotion: Boolean,
    barTestTag: String,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectionProgress: Float = selectedIndex.toFloat(),
    isTrackingPager: Boolean = false,
    onReselectIndex: ((Int) -> Unit)? = null,
    optionOverlay: (@Composable (index: Int) -> Unit)? = null,
) {
    val palette = FolioThemeTokens.palette
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val trackShape = RoundedCornerShape(percent = 50)
    val scrollState = rememberScrollState()
    val optionStructureKey = remember(options) { options.map { it.testTag } }
    val boundsMap = remember(optionStructureKey) { mutableStateMapOf<Int, Pair<Float, Float>>() }
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    var hasInitializedIndicator by remember(optionStructureKey) { mutableStateOf(false) }
    var heldIndex by remember(optionStructureKey) { mutableStateOf<Int?>(null) }

    var prevSelectedIndex by remember(optionStructureKey) { mutableIntStateOf(selectedIndex) }
    var lastTravelDirection by remember(optionStructureKey) { mutableIntStateOf(0) } // -1 = left, +1 = right
    if (selectedIndex != prevSelectedIndex) {
        lastTravelDirection = if (selectedIndex > prevSelectedIndex) 1 else -1
        prevSelectedIndex = selectedIndex
    }

    val lastOptIdx = options.lastIndex.coerceAtLeast(0)
    val clampedProgress = selectionProgress.coerceIn(0f, lastOptIdx.toFloat())
    val floorIdx = floor(clampedProgress).toInt().coerceIn(0, lastOptIdx)
    val ceilIdx = ceil(clampedProgress).toInt().coerceIn(0, lastOptIdx)
    val pageFrac = (clampedProgress - floorIdx).coerceIn(0f, 1f)

    var prevProgress by remember(optionStructureKey) { mutableStateOf(clampedProgress) }
    var dragVelocityDirection by remember(optionStructureKey) { mutableIntStateOf(0) }
    val progressDelta = clampedProgress - prevProgress
    if (abs(progressDelta) > 0.002f) {
        dragVelocityDirection = if (progressDelta > 0f) 1 else -1
        prevProgress = clampedProgress
    }

    val selectedBounds = boundsMap[selectedIndex]
    val floorBounds = boundsMap[floorIdx]
    val ceilBounds = boundsMap[ceilIdx]
    LaunchedEffect(selectedBounds) {
        if (selectedBounds != null && !hasInitializedIndicator) {
            hasInitializedIndicator = true
        }
    }

    val baseLeft = if (floorBounds != null && ceilBounds != null) {
        lerp(floorBounds.first, ceilBounds.first, pageFrac)
    } else {
        selectedBounds?.first ?: 0f
    }
    val baseRight = if (floorBounds != null && ceilBounds != null) {
        lerp(floorBounds.first + floorBounds.second, ceilBounds.first + ceilBounds.second, pageFrac)
    } else {
        (selectedBounds?.first ?: 0f) + (selectedBounds?.second ?: 0f)
    }
    val baseWidth = (baseRight - baseLeft).coerceAtLeast(0f)

    val minRowLeft = boundsMap[0]?.first ?: 0f
    val maxRowRight = boundsMap[lastOptIdx]?.let { it.first + it.second }
        ?: boundsMap.values.maxOfOrNull { it.first + it.second }
        ?: baseRight
    val smallestPillWidth = boundsMap.values
        .minOfOrNull { it.second }
        ?.takeIf { it > 0f }
        ?: baseWidth
    val maxStretchPx = smallestPillWidth * 0.25f

    val heldBounds = heldIndex?.takeIf { it != selectedIndex }?.let { boundsMap[it] }

    // Predictive stretch during horizontal pager drag OR distance-scaled stretch when holding an unselected pill.
    val (targetLeft, targetRight) = when {
        selectedBounds != null && heldBounds != null && !isTrackingPager -> {
            val heldLeft = heldBounds.first
            val heldRight = heldLeft + heldBounds.second
            val baseCenter = baseLeft + baseWidth / 2f
            val heldCenter = heldLeft + heldBounds.second / 2f
            if (heldCenter >= baseCenter) {
                val distance = (heldRight - baseRight).coerceAtLeast(0f)
                val maxSpan = (maxRowRight - baseRight).coerceAtLeast(1f)
                val stretch = (maxStretchPx * (distance / maxSpan).coerceIn(0f, 1f)).coerceAtMost(maxStretchPx)
                baseLeft to (baseRight + stretch).coerceAtMost(maxRowRight)
            } else {
                val distance = (baseLeft - heldLeft).coerceAtLeast(0f)
                val maxSpan = (baseLeft - minRowLeft).coerceAtLeast(1f)
                val stretch = (maxStretchPx * (distance / maxSpan).coerceIn(0f, 1f)).coerceAtMost(maxStretchPx)
                (baseLeft - stretch).coerceAtLeast(minRowLeft) to baseRight
            }
        }
        isTrackingPager && pageFrac > 0.005f && pageFrac < 0.995f -> {
            val predictiveReach = (sin(pageFrac * PI).toFloat() * maxStretchPx * 0.55f).coerceAtMost(maxStretchPx)
            val direction = if (dragVelocityDirection != 0) dragVelocityDirection else if (pageFrac >= 0.5f) -1 else 1
            if (direction > 0) {
                baseLeft to (baseRight + predictiveReach).coerceAtMost(maxRowRight)
            } else {
                (baseLeft - predictiveReach).coerceAtLeast(minRowLeft) to baseRight
            }
        }
        else -> baseLeft to baseRight
    }

    // Smooth tracking spring during pager swipes + asymmetric critically damped springs for taps/holds.
    val isStretchingOnly = heldBounds != null && !isTrackingPager
    val pagerTrackSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 1800f,
        )
    }
    val leadingEdgeSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 440f,
        )
    }
    val trailingEdgeSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 285f,
        )
    }
    val holdStretchSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 380f,
        )
    }

    val leftSpec = when {
        reducedMotion || !hasInitializedIndicator -> snap()
        isTrackingPager -> pagerTrackSpec
        isStretchingOnly -> holdStretchSpec
        lastTravelDirection < 0 -> leadingEdgeSpec
        lastTravelDirection > 0 -> trailingEdgeSpec
        else -> holdStretchSpec
    }
    val rightSpec = when {
        reducedMotion || !hasInitializedIndicator -> snap()
        isTrackingPager -> pagerTrackSpec
        isStretchingOnly -> holdStretchSpec
        lastTravelDirection > 0 -> leadingEdgeSpec
        lastTravelDirection < 0 -> trailingEdgeSpec
        else -> holdStretchSpec
    }

    val animatedLeft by animateFloatAsState(
        targetValue = targetLeft,
        animationSpec = leftSpec,
        label = "recessed_pill_left",
    )
    val animatedRight by animateFloatAsState(
        targetValue = targetRight,
        animationSpec = rightSpec,
        label = "recessed_pill_right",
    )

    val clampedLeft = animatedLeft.coerceIn(minRowLeft, maxRowRight.coerceAtLeast(minRowLeft))
    val clampedRight = animatedRight.coerceIn(clampedLeft, maxRowRight.coerceAtLeast(clampedLeft))
    val drawWidthPx = (clampedRight - clampedLeft).coerceAtLeast(0f)

    // Keep the sliding pill centered in the horizontal scroll viewport smoothly while swiping OR tapping
    LaunchedEffect(clampedProgress, floorBounds, ceilBounds, viewportWidthPx, isTrackingPager) {
        if (isTrackingPager && floorBounds != null && ceilBounds != null && viewportWidthPx > 0 && scrollState.maxValue > 0) {
            val pillCenter = (baseLeft + baseRight) / 2f
            val centerScroll = (pillCenter - viewportWidthPx / 2f)
                .roundToInt()
                .coerceIn(0, scrollState.maxValue)
            scrollState.scrollTo(centerScroll)
        }
    }

    LaunchedEffect(selectedIndex, selectedBounds, viewportWidthPx, isTrackingPager) {
        if (!isTrackingPager && selectedBounds != null && viewportWidthPx > 0 && scrollState.maxValue > 0) {
            val (itemLeft, itemWidth) = selectedBounds
            val centerScroll = (itemLeft + itemWidth / 2f - viewportWidthPx / 2f)
                .roundToInt()
                .coerceIn(0, scrollState.maxValue)
            if (reducedMotion) {
                scrollState.scrollTo(centerScroll)
            } else {
                scrollState.animateScrollTo(
                    value = centerScroll,
                    animationSpec = FolioMotion.calmSpring(),
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag(barTestTag),
    ) {
        val minRowWidth = (maxWidth - 8.dp).coerceAtLeast(0.dp)
        val useEqualSegments = options.size <= 3
        val showLeftFade by remember(useEqualSegments) {
            derivedStateOf { !useEqualSegments && scrollState.value > 2 }
        }
        val showRightFade by remember(useEqualSegments) {
            derivedStateOf {
                !useEqualSegments && scrollState.maxValue > 2 && scrollState.value < scrollState.maxValue - 2
            }
        }
        val leftFadeWeight by animateFloatAsState(
            targetValue = if (showLeftFade) 1f else 0f,
            animationSpec = if (reducedMotion) snap() else FolioMotion.fadeSpring(),
            label = "pill_left_fade",
        )
        val rightFadeWeight by animateFloatAsState(
            targetValue = if (showRightFade) 1f else 0f,
            animationSpec = if (reducedMotion) snap() else FolioMotion.fadeSpring(),
            label = "pill_right_fade",
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(trackShape)
                .background(palette.nestedField)
                .recessedTrayDepth(
                    shape = trackShape,
                    insetShadowColor = palette.insetShadow,
                    bottomCatchlight = palette.catchlightL0,
                )
                .onSizeChanged { viewportWidthPx = it.width }
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            // Static outer viewport mask applies smooth edge alpha fades while pills scroll beneath
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(trackShape)
                    .then(
                        if (!useEqualSegments && (leftFadeWeight > 0.01f || rightFadeWeight > 0.01f)) {
                            Modifier
                                .graphicsLayer {
                                    compositingStrategy = CompositingStrategy.Offscreen
                                }
                                .drawWithContent {
                                    drawContent()
                                    val w = size.width.coerceAtLeast(1f)
                                    val fadeWidthPx = 24.dp.toPx().coerceAtMost(w * 0.18f)
                                    val stopFrac = (fadeWidthPx / w).coerceIn(0.01f, 0.25f)
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            0f to Color.Black.copy(alpha = 1f - leftFadeWeight),
                                            stopFrac to Color.Black,
                                            (1f - stopFrac) to Color.Black,
                                            1f to Color.Black.copy(alpha = 1f - rightFadeWeight),
                                            startX = 0f,
                                            endX = w,
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .then(
                            if (useEqualSegments) Modifier else Modifier.horizontalScroll(scrollState)
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                // Smooth sliding & stretching active capsule with strictly constant 40.dp height
                if (drawWidthPx > 0f) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(x = clampedLeft.roundToInt(), y = 0) }
                            .width(with(density) { drawWidthPx.toDp() })
                            .height(40.dp)
                            .clip(trackShape)
                            .background(palette.primaryButton),
                    )
                }

                Row(
                    modifier = Modifier
                        .then(
                            if (useEqualSegments) Modifier.fillMaxWidth() else Modifier.widthIn(min = minRowWidth)
                        )
                        .height(48.dp),
                    horizontalArrangement = if (useEqualSegments) {
                        Arrangement.SpaceEvenly
                    } else {
                        Arrangement.spacedBy(2.dp)
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    options.forEachIndexed { index, option ->
                        val isSelected = index == selectedIndex
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()

                        LaunchedEffect(pressed) {
                            if (pressed) {
                                heldIndex = index
                                if (!isSelected) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            } else if (heldIndex == index) {
                                heldIndex = null
                            }
                        }

                        val activeProximity = (1f - abs(clampedProgress - index)).coerceIn(0f, 1f)
                        val targetFg = when {
                            isTrackingPager -> lerpColor(palette.inkSecondary, palette.primaryButtonText, activeProximity)
                            isSelected -> palette.primaryButtonText
                            pressed -> palette.inkPrimary
                            else -> palette.inkSecondary
                        }
                        val fg by animateColorAsState(
                            targetValue = targetFg,
                            animationSpec = if (reducedMotion || isTrackingPager) snap() else FolioMotion.colorSpec(),
                            label = "recessed_opt_fg",
                        )
                        Box(
                            modifier = Modifier
                                .then(if (useEqualSegments) Modifier.weight(1f) else Modifier)
                                .defaultMinSize(minWidth = 48.dp)
                                .height(48.dp)
                                .onGloballyPositioned { coords ->
                                    boundsMap[index] = coords.positionInParent().x to coords.size.width.toFloat()
                                }
                                .clip(trackShape)
                                .testTag(option.testTag)
                                .semantics {
                                    role = Role.Tab
                                    selected = isSelected
                                }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = {
                                        if (!isSelected) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectIndex(index)
                                        } else if (onReselectIndex != null) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onReselectIndex(index)
                                        }
                                    },
                                )
                                .padding(horizontal = if (useEqualSegments) 10.dp else 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = GeometricSans,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = fg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = if (useEqualSegments) {
                                        Modifier.weight(1f, fill = false)
                                    } else {
                                        Modifier
                                    },
                                )
                                if (option.showDropdownIndicator) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = fg,
                                        modifier = Modifier
                                            .padding(start = 2.dp)
                                            .size(14.dp),
                                    )
                                }
                            }
                            optionOverlay?.invoke(index)
                        }
                    }
                }
                }
            }
        }
    }
}

/**
 * Tactile capsule icon pill shared between expanded app modals and home quick actions.
 */
@Composable
fun ActionIconPillButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    iconColor: Color,
    applyTopRim: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp,
    height: Dp = 50.dp,
) {
    ActionIconPillScaffold(
        contentDescription = contentDescription,
        containerColor = containerColor,
        applyTopRim = applyTopRim,
        onClick = onClick,
        testTag = testTag,
        modifier = modifier,
        height = height,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun ActionIconPillButton(
    painter: Painter,
    contentDescription: String,
    containerColor: Color,
    iconColor: Color,
    applyTopRim: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 22.dp,
    height: Dp = 50.dp,
) {
    ActionIconPillScaffold(
        contentDescription = contentDescription,
        containerColor = containerColor,
        applyTopRim = applyTopRim,
        onClick = onClick,
        testTag = testTag,
        modifier = modifier,
        height = height,
    ) {
        Icon(
            painter = painter,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun ActionIconPillScaffold(
    contentDescription: String,
    containerColor: Color,
    applyTopRim: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    height: Dp = 50.dp,
    iconContent: @Composable () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.95f else 1f,
        animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
        label = "action_icon_pill_scale",
    )
    val bg by animateColorAsState(
        targetValue = if (pressed) {
            containerColor.copy(alpha = (containerColor.alpha * 0.84f).coerceAtLeast(0.18f))
        } else {
            containerColor
        },
        animationSpec = if (reducedMotion) snap() else FolioMotion.colorSpec(),
        label = "action_icon_pill_bg",
    )
    val pillShape = RoundedCornerShape(percent = 50)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(pillShape)
            .background(bg)
            .then(
                if (applyTopRim) {
                    Modifier
                        .darkTopHighlightGradient(peakAlpha = 0.038f, fadeHeight = (height * 0.72f).coerceAtMost(44.dp))
                        .topEdgeSpecularRim(pillShape, palette.rimL2, fadeHeight = (height * 0.65f).coerceAtMost(34.dp))
                } else {
                    Modifier
                }
            )
            .testTag(testTag)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        iconContent()
    }
}
