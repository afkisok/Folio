package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FolioWidgetType
import com.example.data.WidgetSize
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Monochrome geometric Google "G" mark drawn in the active theme ink color.
 */
@Composable
fun GoogleLogoMark(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.testTag("widget_google_logo")) {
        val s = size.minDimension / 24f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = 9.2f * s
        val innerR = 5.55f * s
        val barTop = cy - 1.75f * s
        val barBottom = cy + 1.75f * s

        val outerRect = Rect(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
        val innerRect = Rect(cx - innerR, cy - innerR, cx + innerR, cy + innerR)

        val outerStartAngle = -10.967f
        val outerEndAngle = 316.5f
        val outerSweep = outerEndAngle - outerStartAngle // +327.467 deg
        val innerEndAngle = 18.38f
        val innerSweep = innerEndAngle - outerEndAngle // -298.12 deg

        val cutRad = (outerEndAngle * PI / 180.0)
        val innerCutX = cx + (innerR * cos(cutRad)).toFloat()
        val innerCutY = cy + (innerR * sin(cutRad)).toFloat()

        val outerStartRad = (outerStartAngle * PI / 180.0)
        val outerStartX = cx + (outerR * cos(outerStartRad)).toFloat()

        val path = Path().apply {
            moveTo(cx, barTop)
            lineTo(outerStartX, barTop)
            arcTo(
                rect = outerRect,
                startAngleDegrees = outerStartAngle,
                sweepAngleDegrees = outerSweep,
                forceMoveTo = false,
            )
            lineTo(innerCutX, innerCutY)
            arcTo(
                rect = innerRect,
                startAngleDegrees = outerEndAngle,
                sweepAngleDegrees = innerSweep,
                forceMoveTo = false,
            )
            lineTo(cx, barBottom)
            close()
        }

        drawPath(path = path, color = tint)
    }
}

/**
 * Google Search bar widget supporting 1x1 (circular badge), 1x2, 1x3, and 1x4 capsule pill footprints.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GoogleSearchWidgetCard(
    cardShape: Shape,
    widgetSize: WidgetSize = FolioWidgetType.GOOGLE_SEARCH.defaultSize,
    onOpenGoogleSearch: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.985f else 1f,
        animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
        label = "google_search_widget_scale",
    )

    val placeholder = stringResource(R.string.widgets_google_search_placeholder)
    val shortAction = stringResource(R.string.widgets_google_search_action)
    val searchLabel = stringResource(R.string.widgets_google_search_label)
    val effectiveShape = if (widgetSize.cols >= 2) RoundedCornerShape(percent = 50) else cardShape

    EditorialCard(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag("widget_google_search_card")
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenGoogleSearch()
                },
                onLongClick = onLongPress?.let { callback ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        callback()
                    }
                },
            )
            .semantics {
                role = Role.Button
                contentDescription = placeholder
            },
        shape = effectiveShape,
        elevationLevel = ElevationLevel.L3_HERO,
        containerColor = palette.surface,
    ) {
        when (widgetSize.cols) {
            1 -> {
                // 1x1 circular Google badge (height == width, CircleShape)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.nestedField)
                            .border(1.dp, palette.seam, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        GoogleLogoMark(
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            2 -> {
                // 1x2 compact Google Search pill
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GoogleLogoMark(
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = shortAction,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = GeometricSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                        ),
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = searchLabel,
                        tint = palette.inkPrimary.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            else -> {
                // 1x3 and 1x4 Google Search bar pill
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GoogleLogoMark(
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (widgetSize.cols >= 4) placeholder else shortAction,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = GeometricSans,
                            fontWeight = FontWeight.Normal,
                            fontSize = 15.sp,
                        ),
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(palette.nestedField)
                            .border(1.dp, palette.seam, RoundedCornerShape(percent = 50))
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = searchLabel,
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Instant inline Google Search modal fallback shown when the standalone Google App search
 * activity is unavailable on the device.
 */
@Composable
fun GoogleSearchSheet(
    onSubmitQuery: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val focusRequester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    fun submitIfValid() {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            onDismiss()
            onSubmitQuery(trimmed)
        }
    }

    ExpandedModalScaffold(
        eyebrow = AnnotatedString(stringResource(R.string.widgets_google_search_label)),
        onDismiss = onDismiss,
        testTag = "google_search_sheet",
    ) { horizontalPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(percent = 50))
                    .background(palette.nestedField)
                    .border(1.dp, palette.seam, RoundedCornerShape(percent = 50))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GoogleLogoMark(
                    tint = palette.inkPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.widgets_google_search_placeholder),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = GeometricSans,
                                fontSize = 16.sp,
                            ),
                            color = palette.inkTertiary,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = GeometricSans,
                            fontSize = 16.sp,
                            color = palette.inkPrimary,
                        ),
                        cursorBrush = SolidColor(palette.crimson),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitIfValid() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("google_search_modal_input"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorialPillButton(
                    text = stringResource(R.string.widgets_google_search_action),
                    filled = true,
                    enabled = query.isNotBlank(),
                    testTag = "google_search_modal_submit",
                    onClick = { submitIfValid() },
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
