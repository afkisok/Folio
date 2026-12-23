package com.example.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Continuous superellipse rounded-rectangle shape (n ≈ 2.5) approximating
 * CSS corner-shape: superellipse(1.322) while keeping straight edges cleanly flat
 * at any aspect ratio.
 */
class SquircleShape(
    private val topStart: Dp,
    private val topEnd: Dp,
    private val bottomEnd: Dp,
    private val bottomStart: Dp,
    private val exponent: Double = DEFAULT_EXPONENT,
) : Shape {

    constructor(
        radius: Dp,
        exponent: Double = DEFAULT_EXPONENT,
    ) : this(radius, radius, radius, radius, exponent)

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Generic(Path())

        val maxRadius = min(w, h) / 2f
        val (tlRaw, trRaw, brRaw, blRaw) = with(density) {
            if (layoutDirection == LayoutDirection.Ltr) {
                listOf(topStart.toPx(), topEnd.toPx(), bottomEnd.toPx(), bottomStart.toPx())
            } else {
                listOf(topEnd.toPx(), topStart.toPx(), bottomStart.toPx(), bottomEnd.toPx())
            }
        }
        val tl = tlRaw.coerceIn(0f, maxRadius)
        val tr = trRaw.coerceIn(0f, maxRadius)
        val br = brRaw.coerceIn(0f, maxRadius)
        val bl = blRaw.coerceIn(0f, maxRadius)

        val path = Path()
        val exp = 2.0 / exponent

        fun traceCorner(
            cx: Float,
            cy: Float,
            radius: Float,
            startDeg: Double,
            endDeg: Double,
            moveToFirst: Boolean = false,
        ) {
            if (radius <= 0.5f) {
                if (moveToFirst) path.moveTo(cx, cy) else path.lineTo(cx, cy)
                return
            }
            val steps = CORNER_STEPS
            for (i in 0..steps) {
                val t = startDeg + (endDeg - startDeg) * (i.toDouble() / steps.toDouble())
                val rad = Math.toRadians(t)
                val cosT = cos(rad)
                val sinT = sin(rad)
                val x = cx + (sign(cosT) * abs(cosT).pow(exp) * radius).toFloat()
                val y = cy + (sign(sinT) * abs(sinT).pow(exp) * radius).toFloat()
                if (i == 0 && moveToFirst) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
            }
        }

        // Top-left (180° -> 270°)
        traceCorner(tl, tl, tl, 180.0, 270.0, moveToFirst = true)
        // Top-right (270° -> 360°)
        traceCorner(w - tr, tr, tr, 270.0, 360.0)
        // Bottom-right (0° -> 90°)
        traceCorner(w - br, h - br, br, 0.0, 90.0)
        // Bottom-left (90° -> 180°)
        traceCorner(bl, h - bl, bl, 90.0, 180.0)
        path.close()

        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SquircleShape) return false
        return topStart == other.topStart &&
            topEnd == other.topEnd &&
            bottomEnd == other.bottomEnd &&
            bottomStart == other.bottomStart &&
            exponent == other.exponent
    }

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        result = 31 * result + exponent.hashCode()
        return result
    }

    companion object {
        const val DEFAULT_EXPONENT = 2.5
        private const val CORNER_STEPS = 14
    }
}

/**
 * Shared concentric corner geometry tokens obeying R_outer = R_inner + padding.
 * Optically relaxed upward for continuous superellipse (n ≈ 2.5) corners.
 */
object FolioRadii {
    val HeroCard: Dp = 32.dp
    val Tray: Dp = 26.dp

    // Modal sheet nesting: 36dp outer sheet - 16dp horizontal padding = 20dp nested card
    val SheetTop: Dp = 36.dp
    val SheetHorizontalPadding: Dp = 16.dp
    val SheetNestedCard: Dp = 20.dp

    // Nested field inside a padded card (padding = 12dp -> 24dp = 12dp + 12dp)
    val InputCard: Dp = 24.dp
    val InputCardPadding: Dp = 12.dp
    val InnerField: Dp = 12.dp
}
