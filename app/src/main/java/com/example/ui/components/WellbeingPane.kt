package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppUsageEntry
import com.example.data.LauncherApp
import com.example.data.WellbeingUiState
import com.example.data.formatUsageDuration
import com.example.ui.theme.EditorialSerif
import com.example.ui.theme.FolioRadii
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.INTER_OPENTYPE_TABULAR
import com.example.ui.theme.SquircleShape
import com.example.ui.theme.TABULAR_NUMERALS
import java.util.Calendar

/**
 * Page 2 (Right): Digital Wellbeing pane backed by Android UsageStatsManager.
 * Styled strictly in Folio's monochrome editorial palette with accent period & top-rim highlights.
 */
@Composable
fun WellbeingPane(
    wellbeingState: WellbeingUiState,
    showAppIcons: Boolean,
    dotMatrixIcons: Map<String, ImageBitmap>,
    isPageActive: Boolean,
    bottomPadding: Dp = 112.dp,
    appTimeLimits: Map<String, Int> = emptyMap(),
    onRequestUsageAccess: () -> Unit,
    onLaunchApp: (LauncherApp) -> Unit,
    onLaunchPackage: (String) -> Unit,
    onOpenAppLimit: (AppUsageEntry) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val heroShape = SquircleShape(FolioRadii.HeroCard)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("wellbeing_pane"),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 10.dp,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (wellbeingState) {
            WellbeingUiState.PermissionRequired -> {
                item(key = "wellbeing_perm_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                    ) {
                        MicroLabel(text = stringResource(R.string.wellbeing_eyebrow))
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "0m",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = EditorialSerif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 36.sp,
                                    lineHeight = 40.sp,
                                    letterSpacing = (-0.8).sp,
                                    fontFeatureSettings = TABULAR_NUMERALS,
                                ),
                                color = palette.inkSecondary,
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Box(modifier = Modifier.padding(bottom = 7.dp)) {
                                CrimsonPeriodDot(size = 7.dp)
                            }
                        }
                    }
                }
                item(key = "wellbeing_perm_card") {
                    EditorialCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wellbeing_permission_card"),
                        shape = heroShape,
                        elevationLevel = ElevationLevel.L3_HERO,
                        containerColor = palette.surface,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.wellbeing_permission_title),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = GeometricSans,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                ),
                                color = palette.inkPrimary,
                            )
                            Text(
                                text = stringResource(R.string.wellbeing_permission_desc),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                ),
                                color = palette.inkSecondary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            EditorialPillButton(
                                text = stringResource(R.string.wellbeing_permission_action),
                                filled = true,
                                testTag = "wellbeing_grant_button",
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRequestUsageAccess()
                                },
                            )
                        }
                    }
                }
            }

            WellbeingUiState.Loading -> {
                item(key = "wellbeing_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 80.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = palette.inkSecondary,
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            is WellbeingUiState.Ready -> {
                val snapshot = wellbeingState.snapshot
                val totalLabel = formatUsageDuration(snapshot.totalScreenTimeMillis)

                // Hero Screen Time masthead with serif readout & crimson accent period
                item(key = "wellbeing_hero") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 4.dp)
                            .testTag("wellbeing_hero_total"),
                    ) {
                        MicroLabel(text = stringResource(R.string.wellbeing_eyebrow))
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = totalLabel,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = EditorialSerif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 40.sp,
                                    lineHeight = 44.sp,
                                    letterSpacing = (-0.9).sp,
                                    fontFeatureSettings = TABULAR_NUMERALS,
                                ),
                                color = palette.inkPrimary,
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Box(modifier = Modifier.padding(bottom = 8.dp)) {
                                CrimsonPeriodDot(size = 7.dp)
                            }
                        }
                    }
                }

                // Monochrome Dot-Matrix / Capsule Hourly Activity Chart
                item(key = "wellbeing_hourly_chart") {
                    HourlyActivityChartCard(
                        hourlyUsageMillis = snapshot.hourlyUsageMillis,
                        isPageActive = isPageActive,
                        cardShape = heroShape,
                    )
                }

                // Top Apps Breakdown Card styled identically to Home pinned apps card
                item(key = "wellbeing_top_apps") {
                    TopAppsBreakdownCard(
                        topApps = snapshot.topApps,
                        appTimeLimits = appTimeLimits,
                        showAppIcons = showAppIcons,
                        dotMatrixIcons = dotMatrixIcons,
                        cardShape = heroShape,
                        onLaunchApp = onLaunchApp,
                        onLaunchPackage = onLaunchPackage,
                        onOpenAppLimit = onOpenAppLimit,
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlyActivityChartCard(
    hourlyUsageMillis: List<Long>,
    isPageActive: Boolean,
    cardShape: SquircleShape,
) {
    val palette = FolioThemeTokens.palette
    val reducedMotion = rememberReducedMotion()
    val riseAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(isPageActive, hourlyUsageMillis, reducedMotion) {
        if (reducedMotion) {
            riseAnim.snapTo(1f)
        } else if (isPageActive) {
            riseAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 260f),
            )
        }
    }

    val buckets = remember(hourlyUsageMillis) {
        if (hourlyUsageMillis.size == 24) hourlyUsageMillis else List(24) { hourlyUsageMillis.getOrElse(it) { 0L } }
    }
    val maxBucket = remember(buckets) { (buckets.maxOrNull() ?: 0L).coerceAtLeast(1L) }
    val peakHour = remember(buckets) {
        val maxVal = buckets.maxOrNull() ?: 0L
        if (maxVal > 0L) buckets.indexOf(maxVal) else -1
    }
    val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }

    val activeBarColor = palette.inkPrimary
    val mutedBarColor = palette.inkSecondary.copy(alpha = 0.35f)
    val emptyDotColor = palette.inkTertiary.copy(alpha = 0.28f)
    val accentDotColor = palette.crimson

    EditorialCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wellbeing_hourly_chart_card"),
        shape = cardShape,
        elevationLevel = ElevationLevel.L3_HERO,
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 15.dp),
        ) {
            MicroLabel(text = stringResource(R.string.wellbeing_hourly_label))
            Spacer(modifier = Modifier.height(14.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .semantics {
                        contentDescription = "Hourly screen time bar chart across 24 hours"
                    },
            ) {
                val count = 24
                val colWidth = size.width / count.toFloat()
                val dotRadius = (colWidth * 0.22f).coerceIn(1.6.dp.toPx(), 2.8.dp.toPx())
                val rows = 8
                val topPad = dotRadius * 1.5f
                val bottomPad = dotRadius * 1.5f
                val usableHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val stepY = usableHeight / (rows - 1).coerceAtLeast(1)
                val reveal = riseAnim.value

                for (hour in 0 until count) {
                    val cx = colWidth * (hour + 0.5f)
                    val rawFrac = (buckets[hour].toFloat() / maxBucket.toFloat()).coerceIn(0f, 1f)
                    val activeDots = if (buckets[hour] > 0L) {
                        ((rawFrac * rows * reveal).toInt()).coerceIn(1, rows)
                    } else {
                        0
                    }
                    val isPeak = hour == peakHour && activeDots > 0
                    val isCurrent = hour == currentHour

                    for (r in 0 until rows) {
                        val y = size.height - bottomPad - (r * stepY)
                        val isFilled = r < activeDots
                        val color = when {
                            isFilled && isPeak && r == activeDots - 1 -> accentDotColor
                            isFilled && isCurrent -> activeBarColor
                            isFilled -> activeBarColor.copy(alpha = 0.78f)
                            r == 0 -> if (isCurrent) accentDotColor.copy(alpha = 0.55f) else mutedBarColor
                            else -> emptyDotColor.copy(alpha = 0.14f)
                        }
                        drawCircle(
                            color = color,
                            radius = if (isFilled) dotRadius else dotRadius * 0.65f,
                            center = Offset(cx, y),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf("12a", "6a", "12p", "6p", "11p").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = GeometricSans,
                            fontSize = 10.sp,
                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                        ),
                        color = palette.inkTertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopAppsBreakdownCard(
    topApps: List<AppUsageEntry>,
    appTimeLimits: Map<String, Int>,
    showAppIcons: Boolean,
    dotMatrixIcons: Map<String, ImageBitmap>,
    cardShape: SquircleShape,
    onLaunchApp: (LauncherApp) -> Unit,
    onLaunchPackage: (String) -> Unit,
    onOpenAppLimit: (AppUsageEntry) -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    var isExpanded by remember { mutableStateOf(false) }

    val canExpand = topApps.size > 3
    val displayedApps = if (isExpanded || !canExpand) topApps else topApps.take(3)
    val expandCd = stringResource(
        if (isExpanded) R.string.wellbeing_top_apps_collapse else R.string.wellbeing_top_apps_expand
    )
    val limitBadgeLabel = stringResource(R.string.wellbeing_limit_badge)

    EditorialCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wellbeing_top_apps_card"),
        shape = cardShape,
        elevationLevel = ElevationLevel.L3_HERO,
        containerColor = palette.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MicroLabel(text = stringResource(R.string.wellbeing_top_apps_label))
            Text(
                text = "Tap row for limit",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = GeometricSans,
                    fontSize = 10.sp,
                ),
                color = palette.inkTertiary,
            )
        }
        EditorialDivider(startPadding = 22.dp, endPadding = 22.dp)

        if (topApps.isEmpty()) {
            Text(
                text = stringResource(R.string.wellbeing_empty),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = GeometricSans,
                    fontSize = 13.sp,
                ),
                color = palette.inkSecondary,
                modifier = Modifier.padding(horizontal = 26.dp, vertical = 22.dp),
            )
        } else {
            displayedApps.forEachIndexed { index, entry ->
                val durationLabel = formatUsageDuration(entry.durationMillis)
                val limitMinutes = appTimeLimits[entry.packageName]
                val limitMillis = limitMinutes?.let { it * 60_000L }
                val isLimitReached = limitMillis != null && entry.durationMillis >= limitMillis
                val progressFraction = if (limitMillis != null && limitMillis > 0L) {
                    (entry.durationMillis.toFloat() / limitMillis.toFloat()).coerceIn(0.03f, 1f)
                } else {
                    entry.shareFraction.coerceIn(0.03f, 1f)
                }
                val isFadedEdgeRow = !isExpanded && canExpand && index == 2

                Box(modifier = Modifier.fillMaxWidth()) {
                    TactileRow(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenAppLimit(entry)
                        },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            val app = entry.launchApp
                            if (app != null) {
                                onLaunchApp(app)
                            } else {
                                onLaunchPackage(entry.packageName)
                            }
                        },
                        minHeight = 54.dp,
                        modifier = Modifier.testTag("wellbeing_app_row_$index"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (showAppIcons) {
                                    val iconBitmap = remember(dotMatrixIcons, entry.packageName) {
                                        dotMatrixIcons[entry.packageName]
                                    }
                                    if (iconBitmap != null) {
                                        Image(
                                            bitmap = iconBitmap,
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.size(26.dp))
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                }
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = GeometricSans,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 15.sp,
                                        lineHeight = 19.sp,
                                        letterSpacing = (-0.15).sp,
                                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                    ),
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isLimitReached) {
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .clip(RoundedCornerShape(percent = 50))
                                            .background(palette.crimson.copy(alpha = 0.14f))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                            .testTag("wellbeing_limit_badge_$index"),
                                    ) {
                                        Text(
                                            text = limitBadgeLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = GeometricSans,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = palette.crimson,
                                        )
                                    }
                                } else if (limitMinutes != null) {
                                    Row(
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .clip(RoundedCornerShape(percent = 50))
                                            .border(1.dp, palette.seam, RoundedCornerShape(percent = 50))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Timer,
                                            contentDescription = null,
                                            tint = palette.inkTertiary,
                                            modifier = Modifier.size(10.dp),
                                        )
                                        Text(
                                            text = formatUsageDuration(limitMillis!!),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = GeometricSans,
                                                fontSize = 9.5.sp,
                                                fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                            ),
                                            color = palette.inkSecondary,
                                        )
                                    }
                                }
                                Text(
                                    text = durationLabel,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = GeometricSans,
                                        fontSize = 12.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                    ),
                                    color = if (isLimitReached) palette.crimson else palette.inkSecondary,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            // Hairline share / daily limit progress bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(palette.seam),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressFraction)
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(
                                            when {
                                                isLimitReached -> palette.crimson
                                                limitMillis != null -> palette.crimson.copy(alpha = 0.65f)
                                                index == 0 -> palette.inkPrimary
                                                else -> palette.inkSecondary.copy(alpha = 0.65f)
                                            }
                                        ),
                                )
                            }
                        }
                    }

                    // Bottom gradient fade into card surface / subtle crimson tint before the V-arrow toggle
                    if (isFadedEdgeRow) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.55f to palette.surface.copy(alpha = 0.72f),
                                        1.0f to palette.surface,
                                    )
                                ),
                        )
                    }
                }
                if (index < displayedApps.lastIndex) {
                    EditorialDivider(startPadding = 22.dp, endPadding = 22.dp)
                }
            }

            // Downwards/Upwards V-arrow toggle to expand/collapse past the top 3 apps
            if (canExpand) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isExpanded = !isExpanded
                            }
                            .testTag("wellbeing_top_apps_expand_button")
                            .semantics {
                                role = Role.Button
                                contentDescription = expandCd
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = palette.crimson,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
