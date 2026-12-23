package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val REST_PAUSED_LEVELS = floatArrayOf(0.32f, 0.56f, 0.40f, 0.28f)
private val REST_IDLE_LEVELS = floatArrayOf(0.24f, 0.36f, 0.28f, 0.22f)
private val REDUCED_PLAYING_LEVELS = floatArrayOf(0.54f, 0.92f, 0.70f, 0.44f)
private val BAR_HARMONICS = floatArrayOf(1f, 2f, 1f, 2f)
private val BAR_PHASES = floatArrayOf(0f, 1.15f, 2.35f, 3.85f)
private val BAR_BASES = floatArrayOf(0.56f, 0.62f, 0.58f, 0.50f)
private val BAR_SWINGS = floatArrayOf(0.34f, 0.36f, 0.36f, 0.32f)

/**
 * Animated 4-bar waveform that smoothly morphs into a left- or right-pointing arrow
 * as [swipeProgress] moves toward -1f (→ next track) or +1f (← previous track).
 */
@Composable
fun MediaWaveformIcon(
    isPlaying: Boolean,
    hasMedia: Boolean,
    tint: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
    swipeProgress: Float = 0f,
) {
    val activeWeight by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else FolioMotion.calmSpring(),
        label = "media_waveform_weight",
    )

    val clampedSwipe = swipeProgress.coerceIn(-1f, 1f)
    val morphAmount = abs(clampedSwipe)
    val keepAnimating = !reducedMotion && (isPlaying || activeWeight > 0.01f) && morphAmount < 0.99f
    val phase = if (keepAnimating) {
        val transition = rememberInfiniteTransition(label = "media_waveform_loop")
        val animatedPhase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1350, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "media_waveform_phase",
        )
        animatedPhase
    } else {
        0f
    }

    Canvas(modifier = modifier.size(size)) {
        val barCount = 4
        val strokeWidthPx = (this.size.width * 0.135f).coerceAtLeast(1.5.dp.toPx())
        val left = strokeWidthPx / 2f
        val right = this.size.width - strokeWidthPx / 2f
        val usableWidth = (right - left).coerceAtLeast(1f)
        val stepX = usableWidth / (barCount - 1).coerceAtLeast(1)
        val centerY = this.size.height / 2f
        val maxHalfTravel = ((this.size.height - strokeWidthPx) / 2f).coerceAtLeast(0.5f)
        val idleLevels = if (hasMedia) REST_PAUSED_LEVELS else REST_IDLE_LEVELS

        val pointingLeft = clampedSwipe > 0f
        val arrowTipX = if (pointingLeft) left else right
        val headSpan = usableWidth * 0.42f
        val headWingX = if (pointingLeft) arrowTipX + headSpan else arrowTipX - headSpan
        val headHalfHeight = maxHalfTravel * 0.72f
        val shaftLeft = left
        val shaftRight = right

        for (i in 0 until barCount) {
            val rest = idleLevels[i]
            val targetAnimated = if (reducedMotion) {
                REDUCED_PLAYING_LEVELS[i]
            } else {
                val wave = sin((phase * BAR_HARMONICS[i] + BAR_PHASES[i]).toDouble()).toFloat()
                (BAR_BASES[i] + BAR_SWINGS[i] * wave).coerceIn(0.18f, 1f)
            }
            val fraction = (rest + (targetAnimated - rest) * activeWeight).coerceIn(0.15f, 1f)
            val halfSpan = maxHalfTravel * fraction
            val barX = left + stepX * i

            val waveStart = Offset(barX, centerY - halfSpan)
            val waveEnd = Offset(barX, centerY + halfSpan)

            val arrowStart: Offset
            val arrowEnd: Offset
            when (i) {
                0 -> {
                    arrowStart = Offset(headWingX, centerY - headHalfHeight)
                    arrowEnd = Offset(arrowTipX, centerY)
                }
                1 -> {
                    arrowStart = Offset(arrowTipX, centerY)
                    arrowEnd = Offset(headWingX, centerY + headHalfHeight)
                }
                else -> {
                    arrowStart = Offset(shaftLeft, centerY)
                    arrowEnd = Offset(shaftRight, centerY)
                }
            }

            val startX = waveStart.x + (arrowStart.x - waveStart.x) * morphAmount
            val startY = waveStart.y + (arrowStart.y - waveStart.y) * morphAmount
            val endX = waveEnd.x + (arrowEnd.x - waveEnd.x) * morphAmount
            val endY = waveEnd.y + (arrowEnd.y - waveEnd.y) * morphAmount

            drawLine(
                color = tint,
                start = Offset(startX, startY),
                end = Offset(endX, endY),
                strokeWidth = strokeWidthPx,
                cap = StrokeCap.Round,
            )
        }
    }
}
