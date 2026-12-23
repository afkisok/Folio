package com.example.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.INTER_OPENTYPE_TABULAR
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Shared radius matching CSS --radius-3xl: 1.6875rem (27dp) continuous superellipse.
 */
private val ModalCornerRadius: Dp = 28.dp

/**
 * Tracks the live open fraction (0f = dismissed, 1f = fully open) of all active
 * [ExpandedModalScaffold] instances so the home backdrop blur, zoom, and scrim
 * continuously track open/close springs, handle drags, and predictive back gestures.
 */
class ModalBackdropState {
    private val modalFractions = mutableStateMapOf<Any, Float>()

    val progress: Float
        get() = modalFractions.values.maxOrNull()?.coerceIn(0f, 1f) ?: 0f

    fun update(key: Any, fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped <= 0.001f) {
            modalFractions.remove(key)
        } else {
            modalFractions[key] = clamped
        }
    }

    fun remove(key: Any) {
        modalFractions.remove(key)
    }
}

val LocalModalBackdropState = staticCompositionLocalOf<ModalBackdropState?> { null }

/**
 * Adaptive expanded modal adapting the Expanded Modal Design Guidelines natively to Android Compose:
 * - Compact (< 600dp): flush bottom sheet with n = 2.5 superellipse top corners + solid overscroll skirt.
 * - Expanded (>= 600dp): centered floating dialog (max 512dp) with superellipse corners on all 4 sides.
 * - Zero outer borders, dark-mode flush 1dp top-edge specular catchlight (rgba(255,255,255,0.08)).
 * - Lightweight single-driver Motion (open/exit/drag synced 1:1 with scrim alpha, zero live blur).
 * - Fixed non-scrolling eyebrow header + internally scrolling body content.
 * - Drag dismissal isolated exclusively to the grab handle hitbox so scrolling never fights dismissal.
 */
@Composable
fun ExpandedModalScaffold(
    eyebrow: AnnotatedString,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    eyebrowContentDescription: String? = null,
    maxWidth: Dp = 512.dp,
    headerExtra: (@Composable ColumnScope.(horizontalPadding: Dp) -> Unit)? = null,
    content: @Composable ColumnScope.(horizontalPadding: Dp) -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()

    // Single unified progress driver: 0f = dismissed, 1f = fully open
    val progress = remember { Animatable(0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    val backProgress = remember { Animatable(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var isDismissing by remember { mutableStateOf(false) }
    var isDraggingHandle by remember { mutableStateOf(false) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }

    val flickVelocityThresholdPx = remember(density) { with(density) { 420.dp.toPx() } }
    val backdropState = LocalModalBackdropState.current
    val modalBackdropKey = remember { Any() }
    val fallbackTravelPx = remember(density) { with(density) { 420.dp.toPx() } }

    DisposableEffect(backdropState, modalBackdropKey) {
        onDispose {
            backdropState?.remove(modalBackdropKey)
        }
    }

    fun triggerDismiss(releaseVelocityPxPerSec: Float = 0f) {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            if (reducedMotion) {
                progress.snapTo(0f)
                backdropState?.remove(modalBackdropKey)
                onDismiss()
            } else {
                val targetDrag = sheetHeightPx.coerceAtLeast(fallbackTravelPx)
                launch {
                    dragOffsetPx.animateTo(
                        targetValue = targetDrag,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 380f,
                            visibilityThreshold = 0.5f,
                        ),
                        initialVelocity = releaseVelocityPxPerSec.coerceAtLeast(0f),
                    )
                }
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 390f,
                        visibilityThreshold = 0.002f,
                    ),
                )
                backdropState?.remove(modalBackdropKey)
                onDismiss()
            }
        }
    }

    LaunchedEffect(Unit) {
        if (reducedMotion) {
            progress.snapTo(1f)
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.90f,
                    stiffness = 350f,
                    visibilityThreshold = 0.002f,
                ),
            )
        }
    }

    PredictiveBackHandler(enabled = !isDismissing) { progressFlow: Flow<BackEventCompat> ->
        var crossedBackThreshold = false
        try {
            progressFlow.collect { backEvent ->
                backSwipeEdge = backEvent.swipeEdge
                backProgress.snapTo(backEvent.progress)
                if (backEvent.progress >= 0.45f && !crossedBackThreshold) {
                    crossedBackThreshold = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                } else if (backEvent.progress < 0.35f && crossedBackThreshold) {
                    crossedBackThreshold = false
                }
            }
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            triggerDismiss()
        } catch (_: CancellationException) {
            if (reducedMotion) {
                backProgress.snapTo(0f)
            } else {
                backProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 380f,
                    ),
                )
            }
        }
    }

    val desktopEnterTravelPx = remember(density) { with(density) { 20.dp.toPx() } }
    val desktopBackTravelPx = remember(density) { with(density) { 24.dp.toPx() } }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        val isDesktopCentered = this.maxWidth >= 600.dp
        val maxSheetHeight = this.maxHeight * 0.90f
        val horizontalPadding = if (isDesktopCentered) 24.dp else 20.dp

        LaunchedEffect(backdropState, modalBackdropKey, isDesktopCentered) {
            if (backdropState == null) return@LaunchedEffect
            snapshotFlow {
                val openP = progress.value.coerceIn(0f, 1f)
                val baseHeight = if (sheetHeightPx > 1f) sheetHeightPx else fallbackTravelPx
                val dragFrac = (dragOffsetPx.value / baseHeight).coerceIn(0f, 1f)
                val backFactor = backProgress.value.coerceIn(0f, 1f)
                val backScale = if (isDesktopCentered) 0.50f else 0.35f
                val visibleFromDrag = (1f - dragFrac).coerceIn(0f, 1f)
                minOf(openP, visibleFromDrag) * (1f - backFactor * backScale)
            }.collect { fraction ->
                backdropState.update(modalBackdropKey, fraction)
            }
        }

        // Scale the bounce-back threshold proportionally to the fraction of screen height occupied
        // (and lower than the previous fixed 100.dp so compact and tall sheets both dismiss cleanly).
        val boxMaxHeight = maxHeight
        val viewportHeightPx = with(density) { boxMaxHeight.toPx() }.coerceAtLeast(1f)
        val effectiveSheetHeightPx = if (sheetHeightPx > 1f) sheetHeightPx else viewportHeightPx * 0.55f
        val occupiedHeightFraction = (effectiveSheetHeightPx / viewportHeightPx).coerceIn(0.20f, 0.90f)
        val minThresholdPx = with(density) { 36.dp.toPx() }
        val maxThresholdPx = with(density) { 84.dp.toPx() }
        val dismissThresholdPx by rememberUpdatedState(
            (viewportHeightPx * occupiedHeightFraction * 0.11f).coerceIn(minThresholdPx, maxThresholdPx)
        )
        val minFlickOffsetPx by rememberUpdatedState(
            (dismissThresholdPx * 0.28f).coerceAtLeast(with(density) { 12.dp.toPx() })
        )

        val sheetShape = if (isDesktopCentered) {
            RoundedCornerShape(ModalCornerRadius)
        } else {
            RoundedCornerShape(
                topStart = ModalCornerRadius,
                topEnd = ModalCornerRadius,
                bottomEnd = 0.dp,
                bottomStart = 0.dp,
            )
        }

        // Full-viewport tap-to-dismiss hit target (visual darkening handled by full-bleed top scrim)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { triggerDismiss() },
                ),
        )

        val containerAlignment = if (isDesktopCentered) Alignment.Center else Alignment.BottomCenter
        val outerPadding = if (isDesktopCentered) PaddingValues(16.dp) else PaddingValues(0.dp)

        Box(
            modifier = Modifier
                .align(containerAlignment)
                .padding(outerPadding)
                .then(
                    if (isDesktopCentered) {
                        Modifier.widthIn(max = maxWidth).fillMaxWidth()
                    } else {
                        Modifier.fillMaxWidth()
                    }
                )
                .graphicsLayer {
                    val openProgress = progress.value
                    val backFactor = backProgress.value.coerceIn(0f, 1f)
                    val baseHeight = if (sheetHeightPx > 1f) sheetHeightPx else fallbackTravelPx
                    val enterTranslationPx = if (isDesktopCentered) {
                        desktopEnterTravelPx * (1f - openProgress)
                    } else {
                        baseHeight * (1f - openProgress)
                    }
                    val desktopScale = if (isDesktopCentered && !reducedMotion) {
                        0.972f + 0.028f * openProgress
                    } else {
                        1f
                    }
                    val predictiveTranslationY = if (!reducedMotion) {
                        if (isDesktopCentered) {
                            desktopBackTravelPx * backFactor
                        } else {
                            baseHeight * 0.25f * backFactor
                        }
                    } else {
                        0f
                    }
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    translationX = 0f
                    translationY = enterTranslationPx + dragOffsetPx.value + predictiveTranslationY
                    scaleX = desktopScale
                    scaleY = desktopScale
                    alpha = if (isDesktopCentered) openProgress else 1f
                }
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        ) {
            // Solid bottom skirt directly below mobile sheets so elastic overscroll never exposes canvas
            if (!isDesktopCentered) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(160.dp)
                        .offset { IntOffset(x = 0, y = with(density) { 159.dp.roundToPx() }) }
                        .background(palette.floating),
                )
            }

            // Borderless modal surface with upward-projecting shadow (mobile) or ambient dialog shadow (desktop)
            // + single dark-mode top-edge specular catchlight (rgba(255,255,255,0.08))
            val shadowElevation = if (isDesktopCentered) {
                if (palette.isDark) 32.dp else 26.dp
            } else {
                if (palette.isDark) 24.dp else 20.dp
            }

            val topRimColor = if (palette.isDark) {
                Color.White.copy(alpha = 0.14f)
            } else {
                Color.White.copy(alpha = 0.8f)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .onSizeChanged { measured ->
                        if (measured.height > 0) {
                            sheetHeightPx = measured.height.toFloat()
                        }
                    }
                    .shadow(
                        elevation = shadowElevation,
                        shape = sheetShape,
                        ambientColor = palette.shadowAmbient,
                        spotColor = palette.shadowAmbient,
                        clip = false,
                    )
                    .clip(sheetShape)
                    .background(palette.floating)
                    .then(
                        if (palette.isDark) {
                            Modifier.darkTopHighlightGradient(peakAlpha = 0.036f, fadeHeight = 80.dp)
                        } else {
                            Modifier
                        }
                    )
                    .topEdgeSpecularRim(
                        shape = sheetShape,
                        color = topRimColor,
                        fadeHeight = 40.dp,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}, // absorb taps inside modal
                    )
                    .imePadding(),
            ) {
                // Fixed non-scrolling grab handle + eyebrow header
                if (!isDesktopCentered) {
                    ModalGrabHandle(
                        isDragging = isDraggingHandle,
                        reducedMotion = reducedMotion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(flickVelocityThresholdPx) {
                                val velocityTracker = VelocityTracker()
                                var crossedDismissThreshold = false
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        isDraggingHandle = true
                                        crossedDismissThreshold = false
                                        velocityTracker.resetTracking()
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        val next = dragOffsetPx.value + dragAmount
                                        // Rubber-band resistance when pulling upward (elastic 0.16)
                                        val clamped = if (next < 0f) {
                                            dragOffsetPx.value + dragAmount * 0.16f
                                        } else {
                                            next
                                        }
                                        val nowCrossed = clamped > dismissThresholdPx
                                        if (nowCrossed != crossedDismissThreshold) {
                                            crossedDismissThreshold = nowCrossed
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        scope.launch { dragOffsetPx.snapTo(clamped) }
                                    },
                                    onDragEnd = {
                                        isDraggingHandle = false
                                        val velocityY = velocityTracker.calculateVelocity().y
                                        val offsetY = dragOffsetPx.value
                                        val shouldDismiss =
                                            (offsetY > dismissThresholdPx && velocityY > -200f) ||
                                                (offsetY > minFlickOffsetPx && velocityY > flickVelocityThresholdPx)
                                        if (shouldDismiss) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            triggerDismiss(velocityY)
                                        } else {
                                            scope.launch {
                                                if (reducedMotion) {
                                                    dragOffsetPx.snapTo(0f)
                                                } else {
                                                    dragOffsetPx.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = spring(
                                                            dampingRatio = 0.88f,
                                                            stiffness = 360f,
                                                        ),
                                                        initialVelocity = velocityY,
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        isDraggingHandle = false
                                        scope.launch {
                                            dragOffsetPx.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = 380f,
                                                ),
                                            )
                                        }
                                    },
                                )
                            },
                    )
                } else {
                    Spacer(modifier = Modifier.height(18.dp))
                }

                // Fixed Eyebrow Strip
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = GeometricSans,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                    ),
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding)
                        .then(
                            if (eyebrowContentDescription != null) {
                                Modifier.semantics { contentDescription = eyebrowContentDescription }
                            } else {
                                Modifier
                            }
                        ),
                )

                if (headerExtra != null) {
                    headerExtra(horizontalPadding)
                }

                Spacer(modifier = Modifier.height(14.dp))
                EditorialDivider(startPadding = horizontalPadding, endPadding = horizontalPadding)

                // Body content area (scrolls internally inside caller)
                content(horizontalPadding)

                if (!isDesktopCentered) {
                    Spacer(modifier = Modifier.navigationBarsPadding())
                }
            }
        }
    }
}

@Composable
private fun ModalGrabHandle(
    isDragging: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    var isTouched by remember { mutableStateOf(false) }
    val active = isDragging || isTouched

    val scaleX by animateFloatAsState(
        targetValue = if (active && !reducedMotion) 1.3f else 1f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = 450f,
        ),
        label = "grab_scale_x",
    )
    val scaleY by animateFloatAsState(
        targetValue = if (active && !reducedMotion) 1.25f else 1f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = 450f,
        ),
        label = "grab_scale_y",
    )
    val color by animateColorAsState(
        targetValue = if (active) palette.dragHandleActive else palette.dragHandle,
        animationSpec = if (reducedMotion) androidx.compose.animation.core.snap() else FolioMotion.colorSpec(),
        label = "grab_color",
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        isTouched = event.changes.any { it.pressed }
                    }
                }
            }
            .padding(top = 10.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 50.dp, height = 6.dp)
                .graphicsLayer {
                    this.scaleX = scaleX
                    this.scaleY = scaleY
                }
                .clip(RoundedCornerShape(percent = 50))
                .background(color),
        )
    }
}

/**
 * Shared untruncated modal heading matching the Expanded Modal typography spec.
 */
@Composable
fun ModalTitleHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineLarge.copy(
            fontFamily = GeometricSans,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            lineHeight = 26.sp,
            letterSpacing = (-0.4).sp,
            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
        ),
        color = FolioThemeTokens.palette.inkPrimary,
        modifier = modifier.semantics { heading() },
    )
}

/**
 * Shared modal row micro-label: 11.sp SemiBold uppercase, +1.2sp tracking.
 */
@Composable
fun ModalMicroLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = FolioThemeTokens.palette.inkSecondary,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = GeometricSans,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
        ),
        color = color,
        modifier = modifier,
    )
}

/**
 * Primary or secondary circular capsule pill button (h = 48.dp) matching the modal spec.
 */
@Composable
fun ModalCapsuleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    testTag: String? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reducedMotion) 0.968f else 1f,
        animationSpec = if (reducedMotion) androidx.compose.animation.core.snap() else FolioMotion.tactileSpring(),
        label = "modal_btn_scale",
    )
    val bgColor = if (primary) palette.primaryButton else palette.secondaryButton
    val fgColor = if (primary) palette.primaryButtonText else palette.inkPrimary
    val pillShape = RoundedCornerShape(percent = 50)

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.5f
            }
            .clip(pillShape)
            .background(bgColor)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = GeometricSans,
                fontSize = 12.sp,
                lineHeight = 12.sp,
                fontWeight = if (primary) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.em,
                fontFeatureSettings = INTER_OPENTYPE_TABULAR,
            ),
            color = fgColor,
            maxLines = 1,
        )
        if (trailingIcon != null) {
            Box(modifier = Modifier.padding(start = 6.dp)) { trailingIcon() }
        }
    }
}
