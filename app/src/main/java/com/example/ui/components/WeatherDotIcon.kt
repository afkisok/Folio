package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.WeatherAmberDark
import com.example.ui.theme.WeatherAmberLight
import com.example.ui.theme.WeatherCloudDark
import com.example.ui.theme.WeatherCloudLight
import com.example.ui.theme.WeatherRainDark
import com.example.ui.theme.WeatherRainLight
import com.example.ui.theme.WeatherSnowDark
import com.example.ui.theme.WeatherSnowLight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class WeatherGlyph {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_CLOUDY_DAY,
    PARTLY_CLOUDY_NIGHT,
    CLOUDY,
    FOG,
    RAIN,
    SNOW,
    STORM,
    OFFLINE,
    IDLE,
}

data class WeatherVisualStyle(
    val glyph: WeatherGlyph,
    val primaryColor: Color,
    val secondaryColor: Color = primaryColor,
)

fun resolveWeatherGlyph(
    condition: String?,
    iconCode: Int? = null,
    isDaytime: Boolean = true,
    isError: Boolean = false,
    isIdle: Boolean = false,
): WeatherGlyph {
    if (!condition.isNullOrBlank()) {
        val lowerCheck = condition.lowercase()
        if ("hazy" in lowerCheck || "haze" in lowerCheck) {
            return WeatherGlyph.FOG
        }
    }

    if (iconCode != null) {
        when (iconCode) {
            1, 2, 30, 31 -> return if (isDaytime) WeatherGlyph.CLEAR_DAY else WeatherGlyph.CLEAR_NIGHT
            33, 34 -> return if (isDaytime) WeatherGlyph.CLEAR_DAY else WeatherGlyph.CLEAR_NIGHT
            3, 4, 6 -> return if (isDaytime) WeatherGlyph.PARTLY_CLOUDY_DAY else WeatherGlyph.PARTLY_CLOUDY_NIGHT
            35, 36, 38 -> return if (isDaytime) WeatherGlyph.PARTLY_CLOUDY_DAY else WeatherGlyph.PARTLY_CLOUDY_NIGHT
            5, 7, 8 -> return WeatherGlyph.CLOUDY
            11 -> return WeatherGlyph.FOG
            12, 13, 14, 18, 25, 26, 29, 39, 40 -> return WeatherGlyph.RAIN
            15, 16, 17, 41, 42 -> return WeatherGlyph.STORM
            19, 20, 21, 22, 23, 24, 32, 43, 44 -> return WeatherGlyph.SNOW
        }
    }

    if (condition.isNullOrBlank()) {
        return when {
            isError -> WeatherGlyph.OFFLINE
            isIdle -> if (isDaytime) WeatherGlyph.CLEAR_DAY else WeatherGlyph.CLEAR_NIGHT
            else -> WeatherGlyph.CLOUDY
        }
    }

    val lower = condition.lowercase()
    return when {
        "storm" in lower || "thunder" in lower || "hail" in lower -> WeatherGlyph.STORM
        "snow" in lower || "freezing" in lower || "sleet" in lower || "ice" in lower -> WeatherGlyph.SNOW
        "rain" in lower || "drizzle" in lower || "shower" in lower -> WeatherGlyph.RAIN
        "fog" in lower || "mist" in lower || "haze" in lower || "hazy" in lower -> WeatherGlyph.FOG
        "partly" in lower || "intermittent" in lower || "mostly cloudy" in lower -> {
            if (isDaytime) WeatherGlyph.PARTLY_CLOUDY_DAY else WeatherGlyph.PARTLY_CLOUDY_NIGHT
        }
        "overcast" in lower || "cloud" in lower -> WeatherGlyph.CLOUDY
        "clear" in lower || "sun" in lower || "fair" in lower -> {
            if (isDaytime) WeatherGlyph.CLEAR_DAY else WeatherGlyph.CLEAR_NIGHT
        }
        else -> WeatherGlyph.CLOUDY
    }
}

@Composable
fun rememberWeatherVisualStyle(
    glyph: WeatherGlyph,
    hourOfDay: Int = 12,
): WeatherVisualStyle {
    val palette = FolioThemeTokens.palette
    val isDark = palette.isDark
    val amber = if (isDark) WeatherAmberDark else WeatherAmberLight
    val rain = if (isDark) WeatherRainDark else WeatherRainLight
    val snow = if (isDark) WeatherSnowDark else WeatherSnowLight
    val cloud = if (isDark) WeatherCloudDark else WeatherCloudLight
    val isWarmHour = hourOfDay in 6..8 || hourOfDay in 17..19

    return when (glyph) {
        WeatherGlyph.CLEAR_DAY -> WeatherVisualStyle(
            glyph = glyph,
            primaryColor = amber,
            secondaryColor = if (isWarmHour) palette.crimson.copy(alpha = 0.88f) else amber.copy(alpha = 0.78f),
        )
        WeatherGlyph.CLEAR_NIGHT -> WeatherVisualStyle(
            glyph = glyph,
            primaryColor = palette.inkPrimary,
            secondaryColor = snow,
        )
        WeatherGlyph.PARTLY_CLOUDY_DAY -> WeatherVisualStyle(
            glyph = glyph,
            primaryColor = palette.inkPrimary,
            secondaryColor = amber,
        )
        WeatherGlyph.PARTLY_CLOUDY_NIGHT -> WeatherVisualStyle(
            glyph = glyph,
            primaryColor = palette.inkPrimary,
            secondaryColor = snow,
        )
        WeatherGlyph.CLOUDY,
        WeatherGlyph.FOG,
        -> WeatherVisualStyle(
            glyph = glyph,
            primaryColor = palette.inkPrimary,
            secondaryColor = cloud,
        )
        WeatherGlyph.RAIN -> WeatherVisualStyle(
            glyph = glyph,
            primaryColor = rain,
            secondaryColor = palette.inkPrimary,
        )
        WeatherGlyph.STORM -> WeatherVisualStyle(
            glyph = glyph,
            primaryColor = amber,
            secondaryColor = palette.inkPrimary,
        )
        WeatherGlyph.SNOW -> WeatherVisualStyle(
            glyph = glyph,
            primaryColor = snow,
            secondaryColor = palette.inkPrimary,
        )
        WeatherGlyph.IDLE -> WeatherVisualStyle(
            glyph = glyph,
            primaryColor = palette.inkTertiary,
        )
        WeatherGlyph.OFFLINE -> WeatherVisualStyle(
            glyph = glyph,
            primaryColor = palette.inkSecondary,
        )
    }
}

// 11×11 sculpted multi-weight dot-matrix weather glyphs:
// Primary weights:   'A' = core (100%), '1' = body (84%), 'a' = micro bevel (58%)
// Secondary weights: 'B' = core (96%),  '2' = body (80%), 'b' = micro glint (54%)
// Empty space:       '.'
private val ClearDayPattern = arrayOf(
    ".....2.....",
    ".b.......b.",
    "..2.....2..",
    "....1A1....",
    "...1AAA1...",
    "2.1AAAAA1.2",
    "...1AAA1...",
    "....1A1....",
    "..2.....2..",
    ".b.......b.",
    ".....2.....",
)

private val ClearNightPattern = arrayOf(
    "........B..",
    "....a11a...",
    "..a1AA.....",
    ".1AAA......",
    ".AAA.......",
    ".AAA.....2.",
    ".1AAA......",
    "..a1AA...b.",
    "....a111a..",
    "...........",
    "...........",
)

private val PartlyCloudyDayPattern = arrayOf(
    "......2....",
    "....b..B.b.",
    "......BBB..",
    "..a11.bB2.2",
    ".1AAA1..b..",
    "1AAAAA11a..",
    "AAAAAAA11..",
    "1AAAAAAA1..",
    ".1111111...",
    "...........",
    "...........",
)

private val PartlyCloudyNightPattern = arrayOf(
    "......b22..",
    ".......BB..",
    "........B2.",
    "..a11...2b.",
    ".1AAA1.....",
    "1AAAAA11a..",
    "AAAAAAA11..",
    "1AAAAAAA1..",
    ".1111111...",
    "...........",
    "...........",
)

private val CloudyPattern = arrayOf(
    "...........",
    "...........",
    "...a11a....",
    "..1AAAA1...",
    ".1AAAAAA1a.",
    ".AAAAAAAA1.",
    "aAAAAAAAAA1",
    "1AAAAAAAAA1",
    ".111111111.",
    "...........",
    "...........",
)

private val FogPattern = arrayOf(
    "...........",
    "...........",
    "..a11111a..",
    "...........",
    ".b222222b..",
    "...........",
    "a111111a...",
    "...........",
    "..b22222b..",
    "...........",
    "...........",
)

private val RainPattern = arrayOf(
    "...b22b....",
    "..2BBBB2b..",
    ".2BBBBBBB2.",
    "2BBBBBBBBB2",
    ".222222222.",
    "...........",
    "..1...1...1",
    ".a...a...a.",
    "...1...1...",
    "..a...a....",
    ".1...1.....",
)

private val SnowPattern = arrayOf(
    ".....2.....",
    "..b..1..b..",
    "...1.1.1...",
    ".b..aAa..b.",
    "...aAAAa...",
    "211AAAAA112",
    "...aAAAa...",
    ".b..aAa..b.",
    "...1.1.1...",
    "..b..1..b..",
    ".....2.....",
)

private val StormPattern = arrayOf(
    "...b22b....",
    "..2BBBB2b..",
    ".2BBBBBBB2.",
    "2BBBBBBBBB2",
    ".2222.2222.",
    ".....1A....",
    "....1A.....",
    "...1AAA1...",
    ".....1A....",
    "....1a.....",
    "...a.......",
)

private val OfflinePattern = arrayOf(
    "...........",
    "...........",
    "..a.....a..",
    "...1...1...",
    "....1.1....",
    ".....A.....",
    "....1.1....",
    "...1...1...",
    "..a.....a..",
    "...........",
    "...........",
)

private val IdlePattern = arrayOf(
    "...........",
    "...........",
    "...........",
    "...........",
    "...........",
    "..a..1..a..",
    "...........",
    "...........",
    "...........",
    "...........",
    "...........",
)

private data class DotSpec(
    val isSecondary: Boolean,
    val baseRadiusRatio: Float,
    val baseAlpha: Float,
)

private fun dotSpecFor(ch: Char): DotSpec? = when (ch) {
    'A' -> DotSpec(isSecondary = false, baseRadiusRatio = 0.39f, baseAlpha = 1.00f)
    '1' -> DotSpec(isSecondary = false, baseRadiusRatio = 0.33f, baseAlpha = 0.92f)
    'a' -> DotSpec(isSecondary = false, baseRadiusRatio = 0.23f, baseAlpha = 0.74f)
    'B' -> DotSpec(isSecondary = true, baseRadiusRatio = 0.38f, baseAlpha = 0.96f)
    '2' -> DotSpec(isSecondary = true, baseRadiusRatio = 0.32f, baseAlpha = 0.88f)
    'b' -> DotSpec(isSecondary = true, baseRadiusRatio = 0.22f, baseAlpha = 0.70f)
    else -> null
}

/**
 * Precision 11×11 sculpted dot-matrix weather glyph with variable dot weights,
 * crisp negative space, and calm ambient physics.
 */
@Composable
fun WeatherDotIcon(
    style: WeatherVisualStyle,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    reducedMotion: Boolean = rememberReducedMotion(),
    contentDescription: String? = null,
) {
    val semanticsMod = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    AnimatedContent(
        targetState = style,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
                (fadeIn(tween(340, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.90f, animationSpec = tween(340, easing = FastOutSlowInEasing))) togetherWith
                    (fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                        scaleOut(targetScale = 0.94f, animationSpec = tween(220, easing = FastOutSlowInEasing)))
            }
        },
        label = "weather_glyph_transition",
        modifier = modifier.then(semanticsMod),
    ) { activeStyle ->
        val shouldAnimate = !reducedMotion &&
            activeStyle.glyph != WeatherGlyph.OFFLINE &&
            activeStyle.glyph != WeatherGlyph.IDLE

        val phase = if (shouldAnimate) {
            val transition = rememberInfiniteTransition(label = "weather_ambient_${activeStyle.glyph.name}")
            val animated by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3800, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "weather_cycle_phase",
            )
            animated
        } else {
            0f
        }

        val pattern = when (activeStyle.glyph) {
            WeatherGlyph.CLEAR_DAY -> ClearDayPattern
            WeatherGlyph.CLEAR_NIGHT -> ClearNightPattern
            WeatherGlyph.PARTLY_CLOUDY_DAY -> PartlyCloudyDayPattern
            WeatherGlyph.PARTLY_CLOUDY_NIGHT -> PartlyCloudyNightPattern
            WeatherGlyph.CLOUDY -> CloudyPattern
            WeatherGlyph.FOG -> FogPattern
            WeatherGlyph.RAIN -> RainPattern
            WeatherGlyph.SNOW -> SnowPattern
            WeatherGlyph.STORM -> StormPattern
            WeatherGlyph.OFFLINE -> OfflinePattern
            WeatherGlyph.IDLE -> IdlePattern
        }

        Canvas(modifier = Modifier.size(size)) {
            val grid = 11
            val cell = this.size.minDimension / grid.toFloat()
            val centerCoord = grid / 2f
            val theta = (phase * 2.0 * PI).toFloat()

            for (row in 0 until grid) {
                val line = pattern[row]
                val baseY = (row + 0.5f) * cell
                for (col in 0 until grid) {
                    val ch = line[col]
                    val spec = dotSpecFor(ch) ?: continue
                    val baseX = (col + 0.5f) * cell

                    var dx = 0f
                    var dy = 0f
                    var radiusScale = 1f
                    var alphaScale = 1f

                    if (shouldAnimate) {
                        when (activeStyle.glyph) {
                            WeatherGlyph.CLEAR_DAY -> {
                                if (spec.isSecondary) {
                                    val angleOffset = (row - centerCoord) * 0.35f + (col - centerCoord) * 0.35f
                                    val pulse = 0.5f + 0.5f * sin(theta + angleOffset)
                                    val vx = (col + 0.5f) - centerCoord
                                    val vy = (row + 0.5f) - centerCoord
                                    dx = (vx / centerCoord) * cell * 0.14f * pulse
                                    dy = (vy / centerCoord) * cell * 0.14f * pulse
                                    radiusScale = 0.80f + 0.28f * pulse
                                    alphaScale = 0.55f + 0.45f * pulse
                                } else {
                                    val breath = 0.5f + 0.5f * sin(theta)
                                    radiusScale = 0.95f + 0.07f * breath
                                }
                            }
                            WeatherGlyph.CLEAR_NIGHT -> {
                                if (spec.isSecondary) {
                                    val twinkle = 0.5f + 0.5f * sin(theta * 2f + row * 1.3f + col * 0.7f)
                                    radiusScale = 0.68f + 0.38f * twinkle
                                    alphaScale = 0.35f + 0.65f * twinkle
                                } else {
                                    dy = sin(theta) * cell * 0.14f
                                }
                            }
                            WeatherGlyph.PARTLY_CLOUDY_DAY -> {
                                if (!spec.isSecondary) {
                                    dx = sin(theta) * cell * 0.28f
                                } else {
                                    val sunPulse = 0.5f + 0.5f * sin(theta + col * 0.3f)
                                    radiusScale = 0.86f + 0.20f * sunPulse
                                    alphaScale = 0.68f + 0.32f * sunPulse
                                }
                            }
                            WeatherGlyph.PARTLY_CLOUDY_NIGHT -> {
                                if (!spec.isSecondary) {
                                    dx = sin(theta) * cell * 0.26f
                                } else {
                                    val moonGlow = 0.5f + 0.5f * sin(theta)
                                    alphaScale = 0.70f + 0.30f * moonGlow
                                }
                            }
                            WeatherGlyph.CLOUDY -> {
                                dx = sin(theta + (row - 5) * 0.16f) * cell * 0.32f
                                val depth = 0.5f + 0.5f * cos(theta + col * 0.25f)
                                alphaScale = 0.86f + 0.14f * depth
                            }
                            WeatherGlyph.FOG -> {
                                val dir = if (spec.isSecondary) -1f else 1f
                                dx = dir * sin(theta + row * 0.45f) * cell * 0.40f
                                alphaScale = 0.62f + 0.38f * (0.5f + 0.5f * sin(theta + row * 0.8f))
                            }
                            WeatherGlyph.RAIN -> {
                                if (spec.isSecondary) {
                                    dx = sin(theta) * cell * 0.20f
                                } else {
                                    val dropCycle = ((phase * 2.2f + col * 0.17f + row * 0.08f) % 1f)
                                    dx = -dropCycle * cell * 0.42f + cell * 0.18f
                                    dy = dropCycle * cell * 1.15f - cell * 0.45f
                                    alphaScale = (1.05f - dropCycle * 0.65f).coerceIn(0.25f, 1f)
                                }
                            }
                            WeatherGlyph.SNOW -> {
                                val shimmer = 0.5f + 0.5f * sin(theta * 2f + (row + col) * 0.65f)
                                dy = sin(theta + col * 0.35f) * cell * 0.14f
                                dx = cos(theta + row * 0.35f) * cell * 0.10f
                                radiusScale = if (spec.isSecondary) 0.78f + 0.32f * shimmer else 0.94f + 0.08f * shimmer
                                alphaScale = if (spec.isSecondary) 0.55f + 0.45f * shimmer else 0.85f + 0.15f * shimmer
                            }
                            WeatherGlyph.STORM -> {
                                if (spec.isSecondary) {
                                    dx = sin(theta) * cell * 0.22f
                                } else {
                                    // Crisp double-bolt flash cadence
                                    val boltPulse = sin(theta * 3f).coerceAtLeast(0f)
                                    val secondaryFlash = sin(theta * 3f + 0.9f).coerceAtLeast(0f) * 0.45f
                                    val flash = (boltPulse + secondaryFlash).coerceIn(0f, 1f)
                                    radiusScale = 0.90f + 0.16f * flash
                                    alphaScale = 0.42f + 0.58f * flash
                                }
                            }
                            WeatherGlyph.OFFLINE, WeatherGlyph.IDLE -> Unit
                        }
                    }

                    val baseColor = if (spec.isSecondary) activeStyle.secondaryColor else activeStyle.primaryColor
                    val finalAlpha = (baseColor.alpha * spec.baseAlpha * alphaScale).coerceIn(0f, 1f)
                    drawCircle(
                        color = baseColor.copy(alpha = finalAlpha),
                        radius = cell * spec.baseRadiusRatio * radiusScale,
                        center = Offset(baseX + dx, baseY + dy),
                    )
                }
            }
        }
    }
}
