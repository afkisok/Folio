package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FolioWidgetType
import com.example.data.WidgetSize
import com.example.ui.theme.EditorialSerif
import com.example.ui.theme.FolioPalette
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.INTER_OPENTYPE_TABULAR
import com.example.ui.theme.TABULAR_NUMERALS
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class FocusMode {
    POMO,
    SPRINT_15,
    BREATH,
}

private enum class PomoPhase(val durationSeconds: Int, val isBreak: Boolean) {
    FOCUS(25 * 60, false),
    BREAK(5 * 60, true),
}

internal data class BreathCadenceSnapshot(
    val phaseIndex: Int,
    val expansion: Float,
    val holdShimmer: Float,
    val exhaleRipple: Float,
    val phaseProgress: Float,
)

/**
 * Computes continuous 4s Inhale -> 4s Hold -> 4s Exhale somatic curves driven by frame-accurate
 * elapsed milliseconds, or a tranquil resting swell when paused.
 */
internal fun computeBreathCadence(
    elapsedMillis: Long,
    isRunning: Boolean,
    idlePulse: Float,
    reducedMotion: Boolean,
): BreathCadenceSnapshot {
    if (reducedMotion) {
        return BreathCadenceSnapshot(
            phaseIndex = 0,
            expansion = 0.65f,
            holdShimmer = 0f,
            exhaleRipple = 0f,
            phaseProgress = 0.5f,
        )
    }
    if (!isRunning) {
        val easedIdle = 0.5f - 0.5f * cos(idlePulse * PI).toFloat()
        return BreathCadenceSnapshot(
            phaseIndex = 0,
            expansion = 0.34f + 0.18f * easedIdle,
            holdShimmer = 0f,
            exhaleRipple = 0f,
            phaseProgress = easedIdle,
        )
    }
    val cycleMs = (elapsedMillis.coerceAtLeast(0L) % 12_000L).toFloat()
    return when {
        cycleMs < 4_000f -> {
            val t = (cycleMs / 4_000f).coerceIn(0f, 1f)
            val expansion = (0.5f - 0.5f * cos(t * PI)).toFloat()
            BreathCadenceSnapshot(
                phaseIndex = 0,
                expansion = expansion,
                holdShimmer = 0f,
                exhaleRipple = 0f,
                phaseProgress = t,
            )
        }
        cycleMs < 8_000f -> {
            val t = ((cycleMs - 4_000f) / 4_000f).coerceIn(0f, 1f)
            val buoyantHover = 1.0f + 0.032f * sin(t * PI).toFloat()
            BreathCadenceSnapshot(
                phaseIndex = 1,
                expansion = buoyantHover,
                holdShimmer = t,
                exhaleRipple = 0f,
                phaseProgress = t,
            )
        }
        else -> {
            val t = ((cycleMs - 8_000f) / 4_000f).coerceIn(0f, 1f)
            val expansion = (0.5f * (1.0 + cos(t * PI))).toFloat()
            BreathCadenceSnapshot(
                phaseIndex = 2,
                expansion = expansion,
                holdShimmer = 0f,
                exhaleRipple = t,
                phaseProgress = t,
            )
        }
    }
}

/**
 * Computes a watchmaker's mechanical escapement second angle (degrees, 0° at 12 o'clock)
 * with a crisp sub-second impulse snap and subtle spring settle on every 1s beat.
 */
internal fun computeEscapementSecondAngle(elapsedMillis: Long): Float {
    val safeMs = elapsedMillis.coerceAtLeast(0L)
    val wholeSeconds = (safeMs / 1_000L) % 60L
    val subSec = (safeMs % 1_000L) / 1_000f
    // Crisp 240ms mechanical snap with slight damped recoil, resting taut for the remaining 760ms
    val impulse = if (subSec < 0.24f) {
        val u = subSec / 0.24f
        val damped = 1f - exp((-6.5f * u).toDouble()).toFloat() * cos((9.0f * u).toDouble()).toFloat()
        damped.coerceIn(0f, 1.08f)
    } else {
        1f
    }
    return (wholeSeconds + impulse) * 6f
}

/**
 * Computes how tightly scattered attention motes align into deep-flow concentric orbits
 * in 15m Focus mode based on running state and session progress.
 */
internal fun computeFocusLockFactor(progress: Float, isRunning: Boolean): Float {
    val clamped = progress.coerceIn(0f, 1f)
    return if (isRunning) {
        (0.45f + 0.55f * clamped).coerceIn(0.45f, 1f)
    } else {
        (0.18f + 0.25f * clamped).coerceIn(0.18f, 0.43f)
    }
}

/**
 * Editorial timer tile with distinct from-scratch Canvas animations and ambient atmospheres:
 * - Pomodoro (`Pomo`): Precision watchmaker chronometer escapement, counter-rotating Vernier gears,
 *   60-tick bezel, second-beat ruby jewel, and session milestone pips (Focus vs. warm Break wash).
 * - Focus (`15m`): Converging depth-tunnel aperture frames, locking golden-angle constellation motes,
 *   opposing caliper reticle arcs, and crimson laser-lock core.
 * - Breathe (`Breath`): Continuous 4-4-4 somatic phase engine driving a phyllotaxis dot-matrix
 *   lotus bloom, 6-lobe harmonic breath wave, hold shimmer halo, exhale ripples, and card tide.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusTimerWidgetCard(
    cardShape: Shape,
    widgetSize: WidgetSize = FolioWidgetType.TIMER.defaultSize,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()

    var selectedMode by remember { mutableStateOf(FocusMode.POMO) }
    var pomoPhase by remember { mutableStateOf(PomoPhase.FOCUS) }
    var pomoSessionCount by remember { mutableIntStateOf(1) }
    var autoAdvancePhase by remember { mutableStateOf(true) }

    var remainingMillis by remember { mutableLongStateOf(PomoPhase.FOCUS.durationSeconds * 1_000L) }
    var phaseElapsedMillis by remember { mutableLongStateOf(0L) }
    var isRunning by remember { mutableStateOf(false) }

    // Frame-accurate countdown & animation clock when active
    LaunchedEffect(isRunning, selectedMode, pomoPhase) {
        if (!isRunning) return@LaunchedEffect
        var lastFrameMs = withFrameMillis { it }
        while (isRunning && remainingMillis > 0L) {
            val nowFrameMs = withFrameMillis { it }
            val deltaMs = (nowFrameMs - lastFrameMs).coerceIn(0L, 250L)
            lastFrameMs = nowFrameMs
            if (deltaMs > 0L) {
                phaseElapsedMillis += deltaMs
                remainingMillis = (remainingMillis - deltaMs).coerceAtLeast(0L)
            }
            if (remainingMillis == 0L) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                if (selectedMode == FocusMode.POMO) {
                    if (pomoPhase == PomoPhase.FOCUS) {
                        pomoPhase = PomoPhase.BREAK
                        remainingMillis = PomoPhase.BREAK.durationSeconds * 1_000L
                        phaseElapsedMillis = 0L
                        isRunning = autoAdvancePhase
                    } else {
                        pomoPhase = PomoPhase.FOCUS
                        remainingMillis = PomoPhase.FOCUS.durationSeconds * 1_000L
                        phaseElapsedMillis = 0L
                        pomoSessionCount += 1
                        isRunning = autoAdvancePhase
                    }
                } else {
                    isRunning = false
                }
            }
        }
    }

    val totalSeconds = when (selectedMode) {
        FocusMode.POMO -> pomoPhase.durationSeconds
        FocusMode.SPRINT_15 -> 15 * 60
        FocusMode.BREATH -> 120
    }
    val totalMillis = totalSeconds * 1_000L
    val remainingSeconds = ((remainingMillis + 999L) / 1_000L).toInt().coerceIn(0, totalSeconds)
    val rawProgress = if (totalMillis > 0L) {
        ((totalMillis - remainingMillis).toFloat() / totalMillis.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val smoothProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = if (reducedMotion) snap() else FolioMotion.calmSpring(),
        label = "focus_progress_spring",
    )

    // Continuous ambient motion channels (non-blocking for Compose test idling)
    val transition = rememberInfiniteTransition(label = "focus_vibes_infinite")
    val continuousCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "continuous_cycle",
    )
    val idleBreathPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "idle_breath_pulse",
    )
    val activeFactor by animateFloatAsState(
        targetValue = if (isRunning) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else FolioMotion.calmSpring(),
        label = "focus_active_factor",
    )

    val isBreathMode = selectedMode == FocusMode.BREATH
    val isBreakPhase = selectedMode == FocusMode.POMO && pomoPhase.isBreak
    val breathCadence = computeBreathCadence(
        elapsedMillis = phaseElapsedMillis,
        isRunning = isRunning,
        idlePulse = idleBreathPulse,
        reducedMotion = reducedMotion,
    )

    val statusLabel = when {
        !isRunning && remainingSeconds == totalSeconds -> stringResource(R.string.widgets_focus_ready)
        remainingSeconds == 0 -> stringResource(R.string.widgets_focus_complete)
        isBreathMode && breathCadence.phaseIndex == 0 -> stringResource(R.string.widgets_focus_inhale)
        isBreathMode && breathCadence.phaseIndex == 1 -> stringResource(R.string.widgets_focus_hold)
        isBreathMode -> stringResource(R.string.widgets_focus_exhale)
        selectedMode == FocusMode.POMO && pomoPhase.isBreak -> stringResource(R.string.widgets_focus_phase_break)
        selectedMode == FocusMode.POMO -> "${stringResource(R.string.widgets_focus_phase_focus)} #$pomoSessionCount"
        else -> stringResource(R.string.widgets_focus_label)
    }

    val accentTint by animateColorAsState(
        targetValue = when {
            isBreakPhase -> palette.crimson
            isBreathMode && isRunning -> palette.crimson
            selectedMode == FocusMode.SPRINT_15 && isRunning -> palette.crimson
            else -> palette.inkPrimary
        },
        animationSpec = if (reducedMotion) snap() else FolioMotion.colorSpec(),
        label = "focus_accent_tint",
    )

    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60
    val countdownText = String.format(Locale.US, "%02d:%02d", minutes, seconds)

    val modePomoLabel = stringResource(R.string.widgets_focus_mode_pomo)
    val mode15Label = stringResource(R.string.widgets_focus_mode_15m)
    val modeBreathLabel = stringResource(R.string.widgets_focus_mode_breath)
    val startDesc = stringResource(R.string.widgets_focus_start)
    val pauseDesc = stringResource(R.string.widgets_focus_pause)
    val resetDesc = stringResource(R.string.widgets_focus_reset)

    val isCompactSquare = widgetSize.cols <= 2
    val cardInteraction = remember { MutableInteractionSource() }
    val longPressMod = if (onLongPress != null) {
        Modifier.combinedClickable(
            interactionSource = cardInteraction,
            indication = null,
            onClick = {},
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongPress()
            },
        )
    } else {
        Modifier
    }

    EditorialCard(
        modifier = modifier
            .fillMaxWidth()
            .then(longPressMod)
            .testTag("widget_focus_card"),
        shape = cardShape,
        elevationLevel = ElevationLevel.L3_HERO,
        containerColor = palette.surface,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize(),
        ) {
            // Subtle card-wide ambient atmosphere matched to each mode's vibe
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .testTag("focus_ambient_backdrop"),
            ) {
                drawCardModeAtmosphere(
                    mode = selectedMode,
                    isBreakPhase = isBreakPhase,
                    isRunning = isRunning,
                    reducedMotion = reducedMotion,
                    activeFactor = activeFactor,
                    continuousCycle = continuousCycle,
                    breathCadence = breathCadence,
                    palette = palette,
                )
            }

            if (isCompactSquare) {
                // 2x2 square layout: top (42dp canvas + timer + start/pause), bottom (compact mode pills)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnimatedContent(
                            targetState = selectedMode,
                            transitionSpec = {
                                if (reducedMotion) {
                                    fadeIn(snap()) togetherWith fadeOut(snap())
                                } else {
                                    (fadeIn(FolioMotion.fadeSpring()) + scaleIn(
                                        initialScale = 0.88f,
                                        animationSpec = FolioMotion.calmSpring(),
                                    )) togetherWith (fadeOut(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 460f)) + scaleOut(
                                        targetScale = 0.90f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
                                    ))
                                }
                            },
                            label = "focus_canvas_mode_transition_2x2",
                        ) { mode ->
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("focus_animation_canvas"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.size(42.dp)) {
                                    when (mode) {
                                        FocusMode.POMO -> drawPomodoroChronoDial(
                                            progress = smoothProgress,
                                            elapsedMillis = phaseElapsedMillis,
                                            sessionCount = pomoSessionCount,
                                            isBreakPhase = isBreakPhase,
                                            isRunning = isRunning,
                                            activeFactor = activeFactor,
                                            continuousCycle = continuousCycle,
                                            reducedMotion = reducedMotion,
                                            palette = palette,
                                        )
                                        FocusMode.SPRINT_15 -> drawFocusTunnelReticle(
                                            progress = smoothProgress,
                                            isRunning = isRunning,
                                            activeFactor = activeFactor,
                                            continuousCycle = continuousCycle,
                                            reducedMotion = reducedMotion,
                                            palette = palette,
                                        )
                                        FocusMode.BREATH -> drawBreathPhyllotaxisBloom(
                                            cadence = breathCadence,
                                            isRunning = isRunning,
                                            activeFactor = activeFactor,
                                            continuousCycle = continuousCycle,
                                            reducedMotion = reducedMotion,
                                            palette = palette,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = EditorialSerif,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 18.sp,
                                    lineHeight = 20.sp,
                                    fontFeatureSettings = TABULAR_NUMERALS,
                                ),
                                color = if (isBreakPhase) palette.crimson else palette.inkPrimary,
                                maxLines = 1,
                                modifier = Modifier.testTag("widget_focus_countdown"),
                            )
                            Text(
                                text = statusLabel.uppercase(Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.6.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = if (isBreakPhase || ((isBreathMode || selectedMode == FocusMode.SPRINT_15) && isRunning)) {
                                    palette.crimson
                                } else {
                                    palette.inkTertiary
                                },
                                maxLines = 1,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (!isRunning && remainingMillis < totalMillis) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        remainingMillis = totalMillis
                                        phaseElapsedMillis = 0L
                                    }
                                    .testTag("widget_focus_reset_button")
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = resetDesc
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else if (selectedMode == FocusMode.POMO) {
                            Box(
                                modifier = Modifier
                                    .widthIn(min = 48.dp)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        autoAdvancePhase = !autoAdvancePhase
                                    }
                                    .testTag("focus_pomo_auto_toggle")
                                    .semantics {
                                        role = Role.Switch
                                        contentDescription = if (autoAdvancePhase) {
                                            "Pomodoro phase advance is automatic. Tap for manual."
                                        } else {
                                            "Pomodoro phase advance is manual. Tap for automatic."
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (autoAdvancePhase) {
                                        stringResource(R.string.widgets_focus_auto_phase)
                                    } else {
                                        stringResource(R.string.widgets_focus_manual_phase)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = GeometricSans,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = if (autoAdvancePhase) palette.crimson else palette.inkTertiary,
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        val buttonScale by animateFloatAsState(
                            targetValue = if (isRunning) 1.04f else 1.0f,
                            animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                            label = "focus_toggle_scale_2x2",
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (remainingMillis == 0L) {
                                        remainingMillis = totalMillis
                                        phaseElapsedMillis = 0L
                                        isRunning = true
                                    } else {
                                        isRunning = !isRunning
                                    }
                                }
                                .testTag("widget_focus_toggle_button")
                                .semantics {
                                    role = Role.Button
                                    contentDescription = if (isRunning) pauseDesc else startDesc
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((34f * buttonScale).dp)
                                    .clip(CircleShape)
                                    .background(if (isRunning) accentTint else palette.secondaryButton),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isRunning) Color.White else palette.inkPrimary,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }

                    // Compact 3-mode selector strip across bottom of 2x2 tile
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(
                            FocusMode.POMO to modePomoLabel,
                            FocusMode.SPRINT_15 to mode15Label,
                            FocusMode.BREATH to modeBreathLabel,
                        ).forEach { (mode, label) ->
                            val selected = selectedMode == mode
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) palette.inkPrimary else Color.Transparent,
                                animationSpec = if (reducedMotion) snap() else FolioMotion.colorSpec(),
                                label = "focus_pill_bg_2x2_${mode.name}",
                            )
                            val pillText by animateColorAsState(
                                targetValue = if (selected) palette.canvas else palette.inkSecondary,
                                animationSpec = if (reducedMotion) snap() else FolioMotion.colorSpec(),
                                label = "focus_pill_text_2x2_${mode.name}",
                            )
                            val tag = when (mode) {
                                FocusMode.POMO -> "focus_mode_pomo"
                                FocusMode.SPRINT_15 -> "focus_mode_15m"
                                FocusMode.BREATH -> "focus_mode_breath"
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isRunning = false
                                        selectedMode = mode
                                        phaseElapsedMillis = 0L
                                        remainingMillis = when (mode) {
                                            FocusMode.POMO -> {
                                                pomoPhase = PomoPhase.FOCUS
                                                PomoPhase.FOCUS.durationSeconds * 1_000L
                                            }
                                            FocusMode.SPRINT_15 -> 15 * 60 * 1_000L
                                            FocusMode.BREATH -> 120 * 1_000L
                                        }
                                    }
                                    .testTag(tag)
                                    .semantics {
                                        role = Role.RadioButton
                                        contentDescription = "$label focus mode"
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(pillBg)
                                        .then(
                                            if (!selected) {
                                                Modifier.border(1.dp, palette.seam, RoundedCornerShape(percent = 50))
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = GeometricSans,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                        ),
                                        color = pillText,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // 2x4 full-width editorial layout
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedContent(
                        targetState = selectedMode,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                (fadeIn(FolioMotion.fadeSpring()) + scaleIn(
                                    initialScale = 0.88f,
                                    animationSpec = FolioMotion.calmSpring(),
                                )) togetherWith (fadeOut(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 460f)) + scaleOut(
                                    targetScale = 0.90f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
                                ))
                            }
                        },
                        label = "focus_canvas_mode_transition",
                    ) { mode ->
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .testTag("focus_animation_canvas"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.size(84.dp)) {
                                when (mode) {
                                    FocusMode.POMO -> drawPomodoroChronoDial(
                                        progress = smoothProgress,
                                        elapsedMillis = phaseElapsedMillis,
                                        sessionCount = pomoSessionCount,
                                        isBreakPhase = isBreakPhase,
                                        isRunning = isRunning,
                                        activeFactor = activeFactor,
                                        continuousCycle = continuousCycle,
                                        reducedMotion = reducedMotion,
                                        palette = palette,
                                    )
                                    FocusMode.SPRINT_15 -> drawFocusTunnelReticle(
                                        progress = smoothProgress,
                                        isRunning = isRunning,
                                        activeFactor = activeFactor,
                                        continuousCycle = continuousCycle,
                                        reducedMotion = reducedMotion,
                                        palette = palette,
                                    )
                                    FocusMode.BREATH -> drawBreathPhyllotaxisBloom(
                                        cadence = breathCadence,
                                        isRunning = isRunning,
                                        activeFactor = activeFactor,
                                        continuousCycle = continuousCycle,
                                        reducedMotion = reducedMotion,
                                        palette = palette,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = EditorialSerif,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 27.sp,
                                    lineHeight = 29.sp,
                                    fontFeatureSettings = TABULAR_NUMERALS,
                                ),
                                color = if (isBreakPhase) palette.crimson else palette.inkPrimary,
                                modifier = Modifier.testTag("widget_focus_countdown"),
                            )
                            Column(
                                modifier = Modifier.padding(bottom = 3.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = statusLabel.uppercase(Locale.getDefault()),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = GeometricSans,
                                        fontSize = 9.5.sp,
                                        letterSpacing = 0.9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = if (isBreakPhase || ((isBreathMode || selectedMode == FocusMode.SPRINT_15) && isRunning)) {
                                        palette.crimson
                                    } else {
                                        palette.inkTertiary
                                    },
                                    maxLines = 1,
                                )
                                if (isBreathMode && isRunning) {
                                    Canvas(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(2.5.dp),
                                    ) {
                                        drawRoundRect(
                                            color = palette.seam,
                                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                            size = size,
                                        )
                                        drawRoundRect(
                                            color = palette.crimson,
                                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                            size = Size(
                                                width = (size.width * breathCadence.phaseProgress).coerceAtLeast(2.dp.toPx()),
                                                height = size.height,
                                            ),
                                        )
                                    }
                                }
                            }

                            if (selectedMode == FocusMode.POMO) {
                                Spacer(modifier = Modifier.weight(1f))
                                Box(
                                    modifier = Modifier
                                        .widthIn(min = 48.dp)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(percent = 50))
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            autoAdvancePhase = !autoAdvancePhase
                                        }
                                        .testTag("focus_pomo_auto_toggle")
                                        .semantics {
                                            role = Role.Switch
                                            contentDescription = if (autoAdvancePhase) {
                                                "Pomodoro phase advance is automatic. Tap for manual."
                                            } else {
                                                "Pomodoro phase advance is manual. Tap for automatic."
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (autoAdvancePhase) {
                                            stringResource(R.string.widgets_focus_auto_phase)
                                        } else {
                                            stringResource(R.string.widgets_focus_manual_phase)
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = GeometricSans,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = if (autoAdvancePhase) palette.crimson else palette.inkTertiary,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(
                                FocusMode.POMO to modePomoLabel,
                                FocusMode.SPRINT_15 to mode15Label,
                                FocusMode.BREATH to modeBreathLabel,
                            ).forEach { (mode, label) ->
                                val selected = selectedMode == mode
                                val pillBg by animateColorAsState(
                                    targetValue = if (selected) palette.inkPrimary else Color.Transparent,
                                    animationSpec = if (reducedMotion) snap() else FolioMotion.colorSpec(),
                                    label = "focus_pill_bg_${mode.name}",
                                )
                                val pillText by animateColorAsState(
                                    targetValue = if (selected) palette.canvas else palette.inkSecondary,
                                    animationSpec = if (reducedMotion) snap() else FolioMotion.colorSpec(),
                                    label = "focus_pill_text_${mode.name}",
                                )
                                val tag = when (mode) {
                                    FocusMode.POMO -> "focus_mode_pomo"
                                    FocusMode.SPRINT_15 -> "focus_mode_15m"
                                    FocusMode.BREATH -> "focus_mode_breath"
                                }
                                Box(
                                    modifier = Modifier
                                        .widthIn(min = 48.dp)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(percent = 50))
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            isRunning = false
                                            selectedMode = mode
                                            phaseElapsedMillis = 0L
                                            remainingMillis = when (mode) {
                                                FocusMode.POMO -> {
                                                    pomoPhase = PomoPhase.FOCUS
                                                    PomoPhase.FOCUS.durationSeconds * 1_000L
                                                }
                                                FocusMode.SPRINT_15 -> 15 * 60 * 1_000L
                                                FocusMode.BREATH -> 120 * 1_000L
                                            }
                                        }
                                        .testTag(tag)
                                        .semantics {
                                            role = Role.RadioButton
                                            contentDescription = "$label focus mode"
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(percent = 50))
                                            .background(pillBg)
                                            .then(
                                                if (!selected) {
                                                    Modifier.border(
                                                        width = 1.dp,
                                                        color = palette.seam,
                                                        shape = RoundedCornerShape(percent = 50),
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = GeometricSans,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                            ),
                                            color = pillText,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!isRunning && remainingMillis < totalMillis) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    remainingMillis = totalMillis
                                    phaseElapsedMillis = 0L
                                }
                                .testTag("widget_focus_reset_button")
                                .semantics {
                                    role = Role.Button
                                    contentDescription = resetDesc
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    val buttonScale by animateFloatAsState(
                        targetValue = if (isRunning) 1.04f else 1.0f,
                        animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                        label = "focus_toggle_scale",
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (remainingMillis == 0L) {
                                    remainingMillis = totalMillis
                                    phaseElapsedMillis = 0L
                                    isRunning = true
                                } else {
                                    isRunning = !isRunning
                                }
                            }
                            .testTag("widget_focus_toggle_button")
                            .semantics {
                                role = Role.Button
                                contentDescription = if (isRunning) pauseDesc else startDesc
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size((38f * buttonScale).dp)
                                .clip(CircleShape)
                                .background(if (isRunning) accentTint else palette.secondaryButton),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = if (isRunning) Color.White else palette.inkPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCardModeAtmosphere(
    mode: FocusMode,
    isBreakPhase: Boolean,
    isRunning: Boolean,
    reducedMotion: Boolean,
    activeFactor: Float,
    continuousCycle: Float,
    breathCadence: BreathCadenceSnapshot,
    palette: FolioPalette,
) {
    when (mode) {
        FocusMode.POMO -> {
            // Subtle chronometer drafting ticks + warm crimson glow during Break phase
            if (isBreakPhase) {
                drawRect(
                    brush = Brush.radialGradient(
                        0f to palette.crimson.copy(alpha = 0.085f + 0.045f * activeFactor),
                        0.65f to palette.crimson.copy(alpha = 0.025f),
                        1f to Color.Transparent,
                        center = Offset(52.dp.toPx(), size.height * 0.5f),
                        radius = size.width * 0.65f,
                    )
                )
            }
            val driftX = if (isRunning && !reducedMotion) (continuousCycle * 16.dp.toPx()) else 0f
            val stepPx = 16.dp.toPx()
            val tickAlpha = 0.055f + 0.03f * activeFactor
            var x = (driftX % stepPx)
            while (x < size.width) {
                drawLine(
                    color = palette.inkTertiary.copy(alpha = tickAlpha),
                    start = Offset(x, 0f),
                    end = Offset(x, 3.dp.toPx()),
                    strokeWidth = 0.8.dp.toPx(),
                )
                drawLine(
                    color = palette.inkTertiary.copy(alpha = tickAlpha),
                    start = Offset(x, size.height - 3.dp.toPx()),
                    end = Offset(x, size.height),
                    strokeWidth = 0.8.dp.toPx(),
                )
                x += stepPx
            }
        }

        FocusMode.SPRINT_15 -> {
            // Deep Focus: converging editorial horizon vignette & calibrated corner sight-lines
            val focalCenter = Offset(52.dp.toPx(), size.height * 0.5f)
            val tint = if (isRunning) palette.crimson else palette.inkPrimary
            drawRect(
                brush = Brush.radialGradient(
                    0f to tint.copy(alpha = 0.04f + 0.05f * activeFactor),
                    0.55f to tint.copy(alpha = 0.015f),
                    1f to Color.Transparent,
                    center = focalCenter,
                    radius = size.width * 0.52f,
                )
            )
            val inset = 10.dp.toPx()
            val bracket = 9.dp.toPx()
            val cornerAlpha = 0.08f + 0.07f * activeFactor
            // Subtle top-right & bottom-right alignment hairlines
            drawLine(
                color = palette.inkTertiary.copy(alpha = cornerAlpha),
                start = Offset(size.width - inset - bracket, inset),
                end = Offset(size.width - inset, inset),
                strokeWidth = 0.9.dp.toPx(),
            )
            drawLine(
                color = palette.inkTertiary.copy(alpha = cornerAlpha),
                start = Offset(size.width - inset, inset),
                end = Offset(size.width - inset, inset + bracket),
                strokeWidth = 0.9.dp.toPx(),
            )
        }

        FocusMode.BREATH -> {
            // Breath: fluid horizontal tide wave rising & falling smoothly with lung expansion
            val exp = breathCadence.expansion.coerceIn(0f, 1.05f)
            val tideBaseY = size.height * (0.78f - 0.34f * exp)
            val wavePhase = continuousCycle * (2f * PI).toFloat() * 2f
            val wavePath = Path().apply {
                moveTo(0f, size.height)
                lineTo(0f, tideBaseY)
                val samples = 24
                for (i in 0..samples) {
                    val fx = i.toFloat() / samples.toFloat()
                    val px = fx * size.width
                    val amp = (5f + 5f * exp).dp.toPx()
                    val py = tideBaseY + sin(fx * PI * 2.2 + wavePhase).toFloat() * amp
                    lineTo(px, py)
                }
                lineTo(size.width, size.height)
                close()
            }
            val waveColor = if (isRunning) palette.crimson else palette.inkSecondary
            drawPath(
                path = wavePath,
                brush = Brush.verticalGradient(
                    0f to waveColor.copy(alpha = 0.045f + 0.045f * exp),
                    1f to Color.Transparent,
                    startY = tideBaseY - 8.dp.toPx(),
                    endY = size.height,
                ),
            )
        }
    }
}

/**
 * 1. POMODORO: Mechanical Watchmaker Chrono-Escapement
 */
private fun DrawScope.drawPomodoroChronoDial(
    progress: Float,
    elapsedMillis: Long,
    sessionCount: Int,
    isBreakPhase: Boolean,
    isRunning: Boolean,
    activeFactor: Float,
    continuousCycle: Float,
    reducedMotion: Boolean,
    palette: FolioPalette,
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val outerR = size.minDimension * 0.45f
    val innerTrackR = outerR * 0.72f
    val primaryColor = if (isBreakPhase) palette.crimson else palette.inkPrimary
    val accentColor = palette.crimson

    // 1. 60-tick precision chronometer chapter ring
    val litTicks = (progress * 60f).roundToInt().coerceIn(0, 60)
    for (i in 0 until 60) {
        val isMajor = i % 5 == 0
        val angleRad = (i * 6.0 - 90.0) * (PI / 180.0)
        val cosA = cos(angleRad).toFloat()
        val sinA = sin(angleRad).toFloat()
        val tickLen = if (isMajor) 4.2.dp.toPx() else 2.2.dp.toPx()
        val startR = outerR - tickLen
        val isLit = i < litTicks || (isRunning && i == litTicks)
        drawLine(
            color = when {
                isLit -> primaryColor.copy(alpha = if (isMajor) 0.92f else 0.65f)
                isMajor -> palette.inkSecondary.copy(alpha = 0.32f)
                else -> palette.seam.copy(alpha = 0.85f)
            },
            start = Offset(cx + startR * cosA, cy + startR * sinA),
            end = Offset(cx + outerR * cosA, cy + outerR * sinA),
            strokeWidth = (if (isMajor) 1.35f else 0.8f).dp.toPx(),
            cap = StrokeCap.Round,
        )
    }

    // 2. Counter-rotating inner Vernier dot-matrix gear (24 micro teeth)
    val gearAngleOffset = if (!reducedMotion) {
        if (isRunning) -(elapsedMillis / 1_000f) * 10f else -continuousCycle * 36f
    } else 0f
    val vernierCount = 24
    for (i in 0 until vernierCount) {
        val angleRad = (i * (360.0 / vernierCount) + gearAngleOffset) * (PI / 180.0)
        val vx = cx + innerTrackR * cos(angleRad).toFloat()
        val vy = cy + innerTrackR * sin(angleRad).toFloat()
        val isCardinal = i % 6 == 0
        drawCircle(
            color = if (isCardinal && isRunning) {
                accentColor.copy(alpha = 0.55f)
            } else {
                palette.inkTertiary.copy(alpha = 0.22f + 0.14f * activeFactor)
            },
            radius = (if (isCardinal) 1.25f else 0.8f).dp.toPx(),
            center = Offset(vx, vy),
        )
    }

    // 3. Recessed hairline track + smooth Pomodoro arc
    val arcR = outerR * 0.86f
    drawCircle(
        color = palette.seam,
        radius = arcR,
        center = Offset(cx, cy),
        style = Stroke(width = 1.4.dp.toPx()),
    )
    if (progress > 0.002f) {
        drawArc(
            color = primaryColor.copy(alpha = 0.88f),
            startAngle = -90f,
            sweepAngle = 360f * progress,
            useCenter = false,
            topLeft = Offset(cx - arcR, cy - arcR),
            size = Size(arcR * 2f, arcR * 2f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    // 4. Mechanical escapement second-hand & orbiting ruby jewel
    val secAngleDeg = if (isRunning && !reducedMotion) {
        computeEscapementSecondAngle(elapsedMillis)
    } else if (!reducedMotion) {
        continuousCycle * 360f
    } else {
        0f
    }
    val secRad = (secAngleDeg - 90f) * (PI / 180.0)
    val jewelR = arcR
    val jx = cx + (jewelR * cos(secRad)).toFloat()
    val jy = cy + (jewelR * sin(secRad)).toFloat()

    // Trailing motion arc behind the escapement jewel when running
    if (activeFactor > 0.05f && !reducedMotion) {
        drawArc(
            color = accentColor.copy(alpha = 0.36f * activeFactor),
            startAngle = secAngleDeg - 90f - 28f,
            sweepAngle = 28f,
            useCenter = false,
            topLeft = Offset(cx - jewelR, cy - jewelR),
            size = Size(jewelR * 2f, jewelR * 2f),
            style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    // Fine mechanical hand with counterweight tail
    val handEndR = innerTrackR * 0.92f
    val tailR = outerR * 0.16f
    drawLine(
        color = primaryColor.copy(alpha = 0.48f + 0.38f * activeFactor),
        start = Offset(cx - (tailR * cos(secRad)).toFloat(), cy - (tailR * sin(secRad)).toFloat()),
        end = Offset(cx + (handEndR * cos(secRad)).toFloat(), cy + (handEndR * sin(secRad)).toFloat()),
        strokeWidth = 1.15.dp.toPx(),
        cap = StrokeCap.Round,
    )

    // Ruby escapement jewel on perimeter
    drawCircle(
        color = accentColor.copy(alpha = 0.24f + 0.22f * activeFactor),
        radius = 4.2.dp.toPx(),
        center = Offset(jx, jy),
    )
    drawCircle(
        color = accentColor,
        radius = 2.1.dp.toPx(),
        center = Offset(jx, jy),
    )

    // 5. Four Pomodoro cycle milestone pips nestled near the inner hub
    val completedInCycle = ((sessionCount - 1) % 4) + 1
    val pipRadius = outerR * 0.40f
    for (p in 0 until 4) {
        val pipDeg = 60.0 + p * 20.0 // clean bottom-right to bottom-left arc
        val pipRad = pipDeg * (PI / 180.0)
        val px = cx + (pipRadius * cos(pipRad)).toFloat()
        val py = cy + (pipRadius * sin(pipRad)).toFloat()
        val filled = p < completedInCycle
        drawCircle(
            color = if (filled) accentColor.copy(alpha = 0.85f) else palette.inkTertiary.copy(alpha = 0.24f),
            radius = (if (filled) 1.45f else 1.0f).dp.toPx(),
            center = Offset(px, py),
        )
    }

    // Center watchmaker jewel pivot
    drawCircle(
        color = primaryColor,
        radius = 3.0.dp.toPx(),
        center = Offset(cx, cy),
    )
    drawCircle(
        color = palette.surface,
        radius = 1.1.dp.toPx(),
        center = Offset(cx, cy),
    )
}

/**
 * 2. 15m FOCUS: Deep Flow Convergence Tunnel & Constellation Lock Reticle
 */
private fun DrawScope.drawFocusTunnelReticle(
    progress: Float,
    isRunning: Boolean,
    activeFactor: Float,
    continuousCycle: Float,
    reducedMotion: Boolean,
    palette: FolioPalette,
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val maxR = size.minDimension * 0.45f
    val lockFactor = computeFocusLockFactor(progress, isRunning)
    val accent = if (isRunning) palette.crimson else palette.inkPrimary

    // 1. Subtle outer target circle
    drawCircle(
        color = palette.seam,
        radius = maxR,
        center = Offset(cx, cy),
        style = Stroke(width = 1.dp.toPx()),
    )

    // 2. Four converging nested rounded-aperture frames drifting inward into flow state
    val frameCount = 4
    for (layer in 0 until frameCount) {
        val rawPhase = if (reducedMotion) {
            (layer.toFloat() / frameCount)
        } else {
            val speed = if (isRunning) 2.5f else 1.0f
            ((continuousCycle * speed + layer.toFloat() / frameCount) % 1.0f)
        }
        // Converge from outer radius inward toward core (1.0 -> 0.22)
        val scale = 1.0f - rawPhase * 0.78f
        val halfSide = maxR * 0.72f * scale
        // Fade cleanly in at outer edge and dissolve softly near the focal core
        val edgeFade = sin(rawPhase * PI).toFloat().coerceIn(0f, 1f)
        val frameAlpha = edgeFade * (0.20f + 0.30f * activeFactor)
        val baseAngle = if (layer % 2 == 0) 0f else 45f
        val driftRot = if (!reducedMotion) continuousCycle * (if (layer % 2 == 0) 30f else -30f) else 0f

        rotate(degrees = baseAngle + driftRot, pivot = Offset(cx, cy)) {
            drawRoundRect(
                color = (if (layer == 0 && isRunning) palette.crimson else palette.inkSecondary)
                    .copy(alpha = frameAlpha),
                topLeft = Offset(cx - halfSide, cy - halfSide),
                size = Size(halfSide * 2f, halfSide * 2f),
                cornerRadius = CornerRadius((5.5f * scale).dp.toPx(), (5.5f * scale).dp.toPx()),
                style = Stroke(width = (1.1f * (0.65f + 0.35f * scale)).dp.toPx()),
            )
        }
    }

    // 3. 18 Golden-angle constellation motes locking inward as focus deepens
    val moteCount = 18
    val goldenAngleRad = 137.508 * (PI / 180.0)
    val spinRad = if (!reducedMotion) {
        continuousCycle * (if (isRunning) 4f else 1.5f) * PI
    } else 0.0
    for (i in 0 until moteCount) {
        val normIdx = (i + 1).toFloat() / moteCount.toFloat()
        val baseDist = maxR * (0.26f + 0.66f * sqrt(normIdx))
        // As lockFactor rises, scattered outer motes tighten inward into calm harmonic orbits
        val tightDist = baseDist * (1.0f - 0.24f * lockFactor)
        val wobble = if (!reducedMotion) {
            (1.0f - lockFactor) * 3.2.dp.toPx() * sin(continuousCycle * 6.0 * PI + i).toFloat()
        } else 0f
        val r = (tightDist + wobble).coerceAtMost(maxR * 0.94f)
        val theta = i * goldenAngleRad + spinRad * (if (i % 2 == 0) 1.0 else -0.6)
        val mx = cx + (r * cos(theta)).toFloat()
        val my = cy + (r * sin(theta)).toFloat()
        val moteAlpha = (0.22f + 0.55f * (1f - normIdx * 0.5f) * (0.4f + 0.6f * lockFactor))
            .coerceIn(0.15f, 0.88f)
        drawCircle(
            color = if (i < 4 && isRunning) palette.crimson.copy(alpha = moteAlpha) else palette.inkPrimary.copy(alpha = moteAlpha),
            radius = (0.9f + 0.9f * (1f - normIdx * 0.5f)).dp.toPx(),
            center = Offset(mx, my),
        )
    }

    // 4. Dual opposing caliper reticle arcs tightening inward when locked in
    val reticleR = maxR * (0.64f - 0.08f * activeFactor)
    val caliperRot = if (!reducedMotion) continuousCycle * (if (isRunning) -180f else -45f) else 0f
    drawArc(
        color = palette.inkPrimary.copy(alpha = 0.62f + 0.26f * activeFactor),
        startAngle = caliperRot - 52f,
        sweepAngle = 104f,
        useCenter = false,
        topLeft = Offset(cx - reticleR, cy - reticleR),
        size = Size(reticleR * 2f, reticleR * 2f),
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
    )
    drawArc(
        color = accent.copy(alpha = 0.68f + 0.26f * activeFactor),
        startAngle = caliperRot + 180f - 52f,
        sweepAngle = 104f,
        useCenter = false,
        topLeft = Offset(cx - reticleR, cy - reticleR),
        size = Size(reticleR * 2f, reticleR * 2f),
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
    )

    // 5. Outer session progress ring + crisp crosshair core
    if (progress > 0.002f) {
        drawArc(
            color = accent.copy(alpha = 0.85f),
            startAngle = -90f,
            sweepAngle = 360f * progress,
            useCenter = false,
            topLeft = Offset(cx - maxR, cy - maxR),
            size = Size(maxR * 2f, maxR * 2f),
            style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    val crossLen = (5.5f - 1.2f * activeFactor).dp.toPx()
    val gap = 2.2.dp.toPx()
    val crossColor = accent.copy(alpha = 0.55f + 0.35f * activeFactor)
    drawLine(crossColor, Offset(cx - crossLen, cy), Offset(cx - gap, cy), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
    drawLine(crossColor, Offset(cx + gap, cy), Offset(cx + crossLen, cy), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
    drawLine(crossColor, Offset(cx, cy - crossLen), Offset(cx, cy - gap), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
    drawLine(crossColor, Offset(cx, cy + gap), Offset(cx, cy + crossLen), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)

    drawCircle(
        color = palette.crimson.copy(alpha = 0.18f + 0.25f * activeFactor),
        radius = (4.8f - 1.2f * activeFactor).dp.toPx(),
        center = Offset(cx, cy),
    )
    drawCircle(
        color = accent,
        radius = 2.2.dp.toPx(),
        center = Offset(cx, cy),
    )
}

/**
 * 3. BREATHE: Continuous 4-4-4 Phyllotaxis Lotus Bloom, Harmonic Wave & Exhale Ripples
 */
private fun DrawScope.drawBreathPhyllotaxisBloom(
    cadence: BreathCadenceSnapshot,
    isRunning: Boolean,
    activeFactor: Float,
    continuousCycle: Float,
    reducedMotion: Boolean,
    palette: FolioPalette,
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val maxR = size.minDimension * 0.45f
    val exp = cadence.expansion
    val coreTint = palette.crimson

    // 1. Soft translucent bioluminescent radial aura expanding with lung volume
    val auraR = maxR * (0.65f + 0.35f * exp)
    drawCircle(
        brush = Brush.radialGradient(
            0f to coreTint.copy(alpha = 0.16f + 0.16f * exp * (0.4f + 0.6f * activeFactor)),
            0.65f to coreTint.copy(alpha = 0.06f * exp),
            1f to Color.Transparent,
            center = Offset(cx, cy),
            radius = auraR.coerceAtLeast(1f),
        ),
        radius = auraR,
        center = Offset(cx, cy),
    )

    // 2. Exhale water ripples expanding outward as breath releases
    if (cadence.phaseIndex == 2 && cadence.exhaleRipple > 0f && !reducedMotion) {
        val r1 = maxR * (0.45f + 0.55f * cadence.exhaleRipple)
        val a1 = ((1f - cadence.exhaleRipple).pow(1.4f) * 0.42f).coerceIn(0f, 0.42f)
        drawCircle(
            color = coreTint.copy(alpha = a1),
            radius = r1,
            center = Offset(cx, cy),
            style = Stroke(width = 1.3.dp.toPx()),
        )
        val p2 = (cadence.exhaleRipple - 0.25f).coerceIn(0f, 1f)
        if (p2 > 0f) {
            val r2 = maxR * (0.42f + 0.56f * p2)
            val a2 = ((1f - p2).pow(1.4f) * 0.28f).coerceIn(0f, 0.28f)
            drawCircle(
                color = palette.inkSecondary.copy(alpha = a2),
                radius = r2,
                center = Offset(cx, cy),
                style = Stroke(width = 1.0.dp.toPx()),
            )
        }
    }

    // 3. Outer 6-petal harmonic cosine blossom contour
    val petalCount = 6
    val contourSamples = 72
    val petalR = maxR * (0.48f + 0.46f * exp)
    val petalDepth = (0.08f + 0.10f * exp)
    val petalRotRad = if (!reducedMotion) {
        continuousCycle * 2.0 * PI * 0.5 + (exp * 0.45)
    } else 0.0
    val petalPath = Path()
    for (s in 0..contourSamples) {
        val theta = (s.toFloat() / contourSamples.toFloat()) * (2.0 * PI)
        val wave = cos(petalCount * (theta - petalRotRad))
        val r = petalR * (1f - petalDepth + petalDepth * wave.toFloat())
        val px = cx + (r * cos(theta)).toFloat()
        val py = cy + (r * sin(theta)).toFloat()
        if (s == 0) petalPath.moveTo(px, py) else petalPath.lineTo(px, py)
    }
    petalPath.close()

    drawPath(
        path = petalPath,
        color = coreTint.copy(alpha = 0.07f + 0.08f * exp),
    )
    drawPath(
        path = petalPath,
        color = coreTint.copy(alpha = 0.34f + 0.42f * exp),
        style = Stroke(width = 1.25.dp.toPx()),
    )

    // 4. Hold phase luminous azimuthal shimmer sweep (visualizes the 4-second Hold stillness)
    if (cadence.phaseIndex == 1 && isRunning && !reducedMotion) {
        val holdAngle = -90f + 360f * cadence.holdShimmer
        drawArc(
            color = coreTint.copy(alpha = 0.85f),
            startAngle = holdAngle - 38f,
            sweepAngle = 76f,
            useCenter = false,
            topLeft = Offset(cx - petalR, cy - petalR),
            size = Size(petalR * 2f, petalR * 2f),
            style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    // 5. 34 Fibonacci phyllotaxis dot-matrix particles blooming & folding in spiral harmony
    val particleCount = 34
    val goldenAngle = 137.508 * (PI / 180.0)
    val spiralTwist = if (!reducedMotion) (exp * 0.65) + continuousCycle * PI * 0.5 else 0.0
    for (i in 1..particleCount) {
        val norm = i.toFloat() / particleCount.toFloat()
        val radiusFraction = sqrt(norm)
        val r = maxR * (0.14f + 0.72f * exp) * radiusFraction
        val theta = i * goldenAngle + spiralTwist
        val dx = cx + (r * cos(theta)).toFloat()
        val dy = cy + (r * sin(theta)).toFloat()

        // During Hold phase, boost dots near the rotating shimmer wave
        val holdBoost = if (cadence.phaseIndex == 1 && isRunning && !reducedMotion) {
            val shimmerAngle = (-0.5 * PI) + cadence.holdShimmer * 2.0 * PI
            val delta = absAngleDiffRad(theta, shimmerAngle)
            (1f - (delta / 0.85f)).coerceIn(0f, 1f) * 0.45f
        } else 0f

        val dotAlpha = ((0.24f + 0.62f * exp) * (1f - 0.35f * norm) + holdBoost).coerceIn(0.14f, 0.96f)
        val dotSize = (1.0f + 1.1f * (1f - norm * 0.45f) * (0.55f + 0.45f * exp) + holdBoost * 0.9f).dp.toPx()
        drawCircle(
            color = if (i % 3 == 0) palette.inkPrimary.copy(alpha = dotAlpha * 0.65f) else coreTint.copy(alpha = dotAlpha),
            radius = dotSize,
            center = Offset(dx, dy),
        )
    }

    // 6. Central somatic heart dot
    drawCircle(
        color = coreTint.copy(alpha = 0.28f + 0.32f * exp),
        radius = (4.2f + 2.6f * exp).dp.toPx(),
        center = Offset(cx, cy),
    )
    drawCircle(
        color = coreTint,
        radius = (2.2f + 1.4f * exp).dp.toPx(),
        center = Offset(cx, cy),
    )
}

private fun absAngleDiffRad(a: Double, b: Double): Float {
    val diff = ((a - b + PI) % (2.0 * PI) + 2.0 * PI) % (2.0 * PI) - PI
    return kotlin.math.abs(diff).toFloat()
}
