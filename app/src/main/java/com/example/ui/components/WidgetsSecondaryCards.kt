package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FolioWidgetType
import com.example.data.WeatherUiState
import com.example.data.WidgetSize
import com.example.ui.theme.EditorialSerif
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.INTER_OPENTYPE_TABULAR
import com.example.ui.theme.TABULAR_NUMERALS
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Adaptive Weather & Haze widget supporting 4x4, 3x4, 2x4, 1x4, 2x3, 2x2, and 1x2 sizes.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeatherHazeStripCard(
    weatherState: WeatherUiState,
    currentTimeMillis: Long,
    cardShape: Shape,
    widgetSize: WidgetSize = FolioWidgetType.WEATHER.defaultSize,
    onOpenWeather: () -> Unit,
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
        label = "weather_strip_scale",
    )

    val snapshot = when (weatherState) {
        is WeatherUiState.Ready -> weatherState.snapshot
        is WeatherUiState.Loading -> weatherState.cached
        is WeatherUiState.Error -> weatherState.cached
        WeatherUiState.Idle -> null
    }
    val hourOfDay = remember(currentTimeMillis) {
        Calendar.getInstance().apply { timeInMillis = currentTimeMillis }.get(Calendar.HOUR_OF_DAY)
    }
    val isDaytime = remember(snapshot, currentTimeMillis, hourOfDay) {
        val snapshotDay = snapshot?.isDaytime
        if (snapshotDay != null && abs(currentTimeMillis - snapshot.updatedAtMillis) < 45 * 60_000L) {
            snapshotDay
        } else {
            hourOfDay in 6..18
        }
    }
    val weatherGlyph = resolveWeatherGlyph(
        condition = snapshot?.condition,
        iconCode = snapshot?.iconCode,
        isDaytime = isDaytime,
        isError = weatherState is WeatherUiState.Error && weatherState.cached == null,
        isIdle = weatherState is WeatherUiState.Idle,
    )
    val weatherStyle = rememberWeatherVisualStyle(
        glyph = weatherGlyph,
        hourOfDay = hourOfDay,
    )
    val pm25 = snapshot?.pm25
    val isHazyAir = (pm25 != null && pm25 >= 55.0) || snapshot?.condition.equals("Hazy", ignoreCase = true)
    val statusLine = when {
        snapshot == null -> stringResource(R.string.widgets_weather_unavailable)
        pm25 != null -> "${snapshot.condition} · PM ${pm25.roundToInt()}"
        else -> snapshot.condition
    }
    val tempString = if (snapshot != null) "${snapshot.temperatureC.roundToInt()}°" else "—"

    EditorialCard(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag("widget_weather_strip")
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenWeather()
                },
                onLongClick = onLongPress?.let { cb ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        cb()
                    }
                },
            )
            .semantics {
                role = Role.Button
                contentDescription = if (snapshot != null) {
                    "Weather ${snapshot.temperatureC.roundToInt()} degrees, $statusLine. Tap to open weather."
                } else {
                    "Weather unavailable. Tap to open weather."
                }
            },
        shape = cardShape,
        elevationLevel = ElevationLevel.L3_HERO,
        containerColor = palette.surface,
    ) {
        when {
            widgetSize.rows == 1 && widgetSize.cols <= 2 -> {
                // 1x2 compact weather pill card
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WeatherDotIcon(
                        style = weatherStyle,
                        size = 22.dp,
                        reducedMotion = reducedMotion,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tempString,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = EditorialSerif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                lineHeight = 22.sp,
                                fontFeatureSettings = TABULAR_NUMERALS,
                            ),
                            color = palette.inkPrimary,
                            maxLines = 1,
                        )
                        Text(
                            text = snapshot?.city?.takeIf { it.isNotBlank() } ?: statusLine,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = GeometricSans,
                                fontSize = 11.sp,
                            ),
                            color = if (isHazyAir) palette.crimson else palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            widgetSize.rows == 1 -> {
                // 1x4 slim Weather & Haze strip
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WeatherDotIcon(
                        style = weatherStyle,
                        size = 24.dp,
                        reducedMotion = reducedMotion,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = tempString,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = EditorialSerif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    lineHeight = 24.sp,
                                    fontFeatureSettings = TABULAR_NUMERALS,
                                ),
                                color = palette.inkPrimary,
                            )
                            if (snapshot?.city?.isNotBlank() == true) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = snapshot.city,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = GeometricSans,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = palette.inkTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(bottom = 2.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = GeometricSans,
                                fontSize = 11.5.sp,
                                fontWeight = if (isHazyAir) FontWeight.SemiBold else FontWeight.Normal,
                                fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                            ),
                            color = if (isHazyAir) palette.crimson else palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val ticks = snapshot?.hourlyForecast?.take(4).orEmpty()
                    if (ticks.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 8.dp),
                        ) {
                            ticks.forEach { tick ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = tick.hourLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = GeometricSans,
                                            fontSize = 10.sp,
                                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                        ),
                                        color = palette.inkTertiary,
                                    )
                                    Text(
                                        text = "${tick.temperatureC.roundToInt()}°",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = EditorialSerif,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = TABULAR_NUMERALS,
                                        ),
                                        color = palette.inkPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            widgetSize.rows == 2 && widgetSize.cols == 2 -> {
                // 2x2 square weather card
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MicroLabel(text = stringResource(R.string.widgets_weather_label))
                        WeatherDotIcon(
                            style = weatherStyle,
                            size = 22.dp,
                            reducedMotion = reducedMotion,
                        )
                    }
                    Column {
                        Text(
                            text = tempString,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = EditorialSerif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 28.sp,
                                lineHeight = 30.sp,
                                fontFeatureSettings = TABULAR_NUMERALS,
                            ),
                            color = palette.inkPrimary,
                        )
                        if (snapshot?.city?.isNotBlank() == true) {
                            Text(
                                text = snapshot.city,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GeometricSans,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                ),
                                color = palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = GeometricSans,
                                fontSize = 11.sp,
                                fontWeight = if (isHazyAir) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (isHazyAir) palette.crimson else palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (snapshot != null) {
                            Text(
                                text = "Wind ${snapshot.windKmh.roundToInt()} km/h",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 10.5.sp,
                                    fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                ),
                                color = palette.inkTertiary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            widgetSize.rows == 2 -> {
                // 2x3 and 2x4 weather + hourly forecast row
                val tickLimit = if (widgetSize.cols >= 4) 6 else 4
                val ticks = snapshot?.hourlyForecast?.take(tickLimit).orEmpty()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WeatherDotIcon(
                            style = weatherStyle,
                            size = 30.dp,
                            reducedMotion = reducedMotion,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = tempString,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = EditorialSerif,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 30.sp,
                                        lineHeight = 32.sp,
                                        fontFeatureSettings = TABULAR_NUMERALS,
                                    ),
                                    color = palette.inkPrimary,
                                )
                                if (snapshot?.city?.isNotBlank() == true) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = snapshot.city,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = GeometricSans,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.5.sp,
                                        ),
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(bottom = 3.dp),
                                    )
                                }
                            }
                            Text(
                                text = statusLine + if (snapshot != null) " · ${snapshot.windKmh.roundToInt()} km/h" else "",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 11.5.sp,
                                    fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                ),
                                color = if (isHazyAir) palette.crimson else palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    EditorialDivider()

                    if (ticks.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ticks.forEach { tick ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = tick.hourLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = GeometricSans,
                                            fontSize = 10.sp,
                                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                        ),
                                        color = palette.inkTertiary,
                                    )
                                    Text(
                                        text = "${tick.temperatureC.roundToInt()}°",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = EditorialSerif,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = TABULAR_NUMERALS,
                                        ),
                                        color = palette.inkPrimary,
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = GeometricSans),
                            color = palette.inkTertiary,
                        )
                    }
                }
            }

            else -> {
                // 3x4 and 4x4 full editorial weather report with temperature curve + hourly strip
                val ticks = snapshot?.hourlyForecast?.take(6).orEmpty()
                val curveLineColor = palette.inkPrimary
                val curveDotColor = palette.crimson
                val gridLineColor = palette.seam

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            MicroLabel(text = stringResource(R.string.widgets_weather_label))
                            if (snapshot?.city?.isNotBlank() == true) {
                                Text(
                                    text = snapshot.city,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = EditorialSerif,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 20.sp,
                                    ),
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        WeatherDotIcon(
                            style = weatherStyle,
                            size = 34.dp,
                            reducedMotion = reducedMotion,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = tempString,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = EditorialSerif,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (widgetSize.rows >= 4) 48.sp else 40.sp,
                                lineHeight = 50.sp,
                                fontFeatureSettings = TABULAR_NUMERALS,
                            ),
                            color = palette.inkPrimary,
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = snapshot?.condition ?: stringResource(R.string.widgets_weather_unavailable),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = GeometricSans,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                ),
                                color = if (isHazyAir) palette.crimson else palette.inkPrimary,
                            )
                            if (snapshot != null) {
                                val metrics = buildString {
                                    append("Wind ${snapshot.windKmh.roundToInt()} km/h")
                                    if (pm25 != null) append(" · PM2.5 ${pm25.roundToInt()}")
                                }
                                Text(
                                    text = metrics,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = GeometricSans,
                                        fontSize = 11.sp,
                                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                    ),
                                    color = palette.inkTertiary,
                                )
                            }
                        }
                    }

                    // Hourly trend sparkline + labels
                    if (ticks.size >= 2) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (widgetSize.rows >= 4) 68.dp else 44.dp),
                        ) {
                            val minT = ticks.minOf { it.temperatureC }.toFloat()
                            val maxT = ticks.maxOf { it.temperatureC }.toFloat()
                            val span = (maxT - minT).coerceAtLeast(2f)
                            val padX = 14.dp.toPx()
                            val padY = 10.dp.toPx()
                            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                            val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

                            drawLine(
                                color = gridLineColor,
                                start = Offset(0f, size.height - 2.dp.toPx()),
                                end = Offset(size.width, size.height - 2.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )

                            val path = Path()
                            val pts = ticks.mapIndexed { idx, tick ->
                                val fx = idx.toFloat() / (ticks.size - 1).toFloat()
                                val fy = 1f - ((tick.temperatureC.toFloat() - minT) / span)
                                Offset(padX + fx * usableW, padY + fy * usableH)
                            }
                            pts.forEachIndexed { idx, pt ->
                                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                            }
                            drawPath(
                                path = path,
                                color = curveLineColor.copy(alpha = 0.72f),
                                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
                            )
                            pts.forEachIndexed { idx, pt ->
                                drawCircle(
                                    color = if (idx == 0) curveDotColor else curveLineColor,
                                    radius = if (idx == 0) 3.4.dp.toPx() else 2.4.dp.toPx(),
                                    center = pt,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            ticks.forEach { tick ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = tick.hourLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = GeometricSans,
                                            fontSize = 10.sp,
                                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                        ),
                                        color = palette.inkTertiary,
                                    )
                                    Text(
                                        text = "${tick.temperatureC.roundToInt()}°",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = EditorialSerif,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = TABULAR_NUMERALS,
                                        ),
                                        color = palette.inkPrimary,
                                    )
                                }
                            }
                        }
                    } else {
                        EditorialDivider()
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = GeometricSans),
                            color = palette.inkTertiary,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Adaptive Scratchpad Note widget supporting 2x4, 1x4, 1x3, 1x2, and 1x1 sizes.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CompactScratchpadWidgetCard(
    note: String,
    cardShape: Shape,
    widgetSize: WidgetSize = FolioWidgetType.NOTE.defaultSize,
    onEditNote: () -> Unit,
    onOpenKeep: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val keepButtonDesc = stringResource(R.string.widgets_open_keep)
    val placeholder = stringResource(R.string.widgets_scratchpad_placeholder)
    val label = stringResource(R.string.widgets_scratchpad_label)
    val editInteraction = remember { MutableInteractionSource() }

    EditorialCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("widget_scratchpad_card"),
        shape = cardShape,
        elevationLevel = ElevationLevel.L3_HERO,
        containerColor = palette.surface,
    ) {
        when {
            widgetSize.rows == 1 && widgetSize.cols == 1 -> {
                // 1x1 circular note tile (height == width, CircleShape)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .minimumInteractiveComponentSize()
                        .combinedClickable(
                            interactionSource = editInteraction,
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onEditNote()
                            },
                            onLongClick = onLongPress?.let { cb ->
                                {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    cb()
                                }
                            },
                        )
                        .padding(10.dp)
                        .testTag("widget_scratchpad_input")
                        .semantics {
                            role = Role.Button
                            contentDescription = if (note.isBlank()) {
                                "Scratchpad empty. Tap to jot a note."
                            } else {
                                "Scratchpad note: $note. Tap to edit."
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            MicroLabel(text = "NOTE")
                            if (note.isNotBlank()) {
                                CrimsonPeriodDot(size = 4.dp)
                            }
                        }
                        Text(
                            text = note.ifBlank { "Jot…" },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = GeometricSans,
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                            ),
                            color = if (note.isBlank()) palette.inkTertiary else palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            widgetSize.rows >= 2 -> {
                // 2x4 expanded multi-line note card
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MicroLabel(text = label)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenKeep()
                                }
                                .testTag("widget_scratchpad_keep_button")
                                .semantics {
                                    role = Role.Button
                                    contentDescription = keepButtonDesc
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                interactionSource = editInteraction,
                                indication = null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onEditNote()
                                },
                                onLongClick = onLongPress?.let { cb ->
                                    {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        cb()
                                    }
                                },
                            )
                            .padding(end = 12.dp)
                            .testTag("widget_scratchpad_input")
                            .semantics {
                                role = Role.Button
                                contentDescription = if (note.isBlank()) {
                                    "Scratchpad empty. Tap to jot a note."
                                } else {
                                    "Scratchpad note: $note. Tap to edit."
                                }
                            },
                    ) {
                        Text(
                            text = note.ifBlank { placeholder },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GeometricSans,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                            ),
                            color = if (note.isBlank()) palette.inkTertiary else palette.inkPrimary,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            else -> {
                // 1x2, 1x3, 1x4 compact strip
                val showKeepButton = widgetSize.cols >= 3
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = if (widgetSize.cols <= 2) 14.dp else 18.dp,
                            end = if (showKeepButton) 6.dp else 14.dp,
                            top = 6.dp,
                            bottom = 6.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                interactionSource = editInteraction,
                                indication = null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onEditNote()
                                },
                                onLongClick = onLongPress?.let { cb ->
                                    {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        cb()
                                    }
                                },
                            )
                            .padding(vertical = 8.dp, horizontal = 2.dp)
                            .testTag("widget_scratchpad_input")
                            .semantics {
                                role = Role.Button
                                contentDescription = if (note.isBlank()) {
                                    "Scratchpad empty. Tap to jot a note."
                                } else {
                                    "Scratchpad note: $note. Tap to edit."
                                }
                            },
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MicroLabel(text = if (widgetSize.cols <= 2) "NOTE" else label)
                        Text(
                            text = note.ifBlank { placeholder },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GeometricSans,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                            ),
                            color = if (note.isBlank()) palette.inkTertiary else palette.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (showKeepButton) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenKeep()
                                }
                                .testTag("widget_scratchpad_keep_button")
                                .semantics {
                                    role = Role.Button
                                    contentDescription = keepButtonDesc
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

