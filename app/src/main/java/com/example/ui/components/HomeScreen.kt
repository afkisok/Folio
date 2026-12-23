package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AgendaItem
import com.example.data.AlarmSnapshot
import com.example.data.AmbientCardType
import com.example.data.AppUsageEntry
import com.example.data.BatterySnapshot
import com.example.data.FolioWidgetType
import com.example.data.LauncherApp
import com.example.data.LauncherSettings
import com.example.data.MediaPlaybackUiState
import com.example.data.WeatherUiState
import com.example.data.WellbeingUiState
import com.example.data.WidgetPlacementConfig
import com.example.data.WidgetSize
import com.example.data.defaultWidgetConfigs
import com.example.ui.theme.EditorialSerif
import com.example.ui.theme.FolioRadii
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.INTER_OPENTYPE_TABULAR
import com.example.ui.theme.SquircleShape
import com.example.ui.theme.TABULAR_NUMERALS
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    settings: LauncherSettings,
    pinnedApps: List<LauncherApp>,
    showAppIcons: Boolean,
    dotMatrixIcons: Map<String, ImageBitmap>,
    isInert: Boolean,
    currentTimeMillis: Long,
    greetingResId: Int,
    customGreeting: String?,
    weatherState: WeatherUiState,
    mediaState: MediaPlaybackUiState,
    activeAmbientCard: AmbientCardType = AmbientCardType.WEATHER,
    batterySnapshot: BatterySnapshot = BatterySnapshot(100, false),
    alarmSnapshot: AlarmSnapshot = AlarmSnapshot(null, null),
    todayAgenda: List<AgendaItem> = emptyList(),
    upcomingAgenda: List<AgendaItem> = emptyList(),
    displayedYearMonth: Pair<Int, Int> = remember {
        val c = Calendar.getInstance()
        c.get(Calendar.YEAR) to c.get(Calendar.MONTH)
    },
    monthlyAgenda: List<AgendaItem> = emptyList(),
    hasCalendarPermission: Boolean = false,
    scratchpadNote: String = "",
    wellbeingState: WellbeingUiState = WellbeingUiState.PermissionRequired,
    appTimeLimits: Map<String, Int> = emptyMap(),
    widgetConfigs: List<WidgetPlacementConfig> = defaultWidgetConfigs(),
    resumeTrigger: Int = 0,
    homeResetTrigger: Int = 0,
    initialPage: Int = 1,
    onOpenSettings: () -> Unit,
    onLaunchApp: (LauncherApp) -> Unit,
    onAppLongPress: (LauncherApp) -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenClock: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenWeather: () -> Unit,
    onRefreshWeather: () -> Unit,
    onCycleAmbientCard: () -> Unit = {},
    onOpenAmbientTarget: (AmbientCardType) -> Unit = {},
    onOpenAgendaItem: (AgendaItem) -> Unit = {},
    onSelectMonth: (year: Int, monthZeroIndexed: Int) -> Unit = { _, _ -> },
    onRequestCalendarPermission: () -> Unit = {},
    onOpenGoogleSearch: () -> Unit = {},
    onResizeWidget: (FolioWidgetType, WidgetSize) -> Unit = { _, _ -> },
    onToggleWidgetEnabled: (FolioWidgetType) -> Unit = {},
    onMoveWidgetToIndex: (FolioWidgetType, Int) -> Unit = { _, _ -> },
    onResetWidgetLayout: () -> Unit = {},
    onScratchpadChange: (String) -> Unit = {},
    onEditScratchpad: () -> Unit = {},
    onOpenKeep: () -> Unit = {},
    onRequestUsageAccess: () -> Unit = {},
    onRefreshWellbeing: () -> Unit = {},
    onLaunchPackage: (String) -> Unit = {},
    onOpenAppLimit: (AppUsageEntry) -> Unit = {},
    onOpenMedia: () -> Unit,
    onToggleMediaPlayPause: () -> Unit,
    onSkipNextMedia: () -> Unit,
    onSkipPreviousMedia: () -> Unit,
    onOpenPhone: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenFiles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val reducedMotion = rememberReducedMotion()

    val canvasColor = palette.canvas

    // 1:1 live drag-up translation tied directly to spatial depth (with Home scrolling disabled)
    val swipeThresholdPx = remember(density) { with(density) { 64.dp.toPx() } }
    var rawPullUpPx by remember { mutableFloatStateOf(0f) }
    val smoothPullUpPx by animateFloatAsState(
        targetValue = rawPullUpPx,
        animationSpec = if (reducedMotion) snap() else FolioMotion.calmSpring(),
        label = "pull_recession",
    )

    val dateObj = remember(currentTimeMillis) { Date(currentTimeMillis) }
    val timePattern = if (settings.use24Hour) "HH:mm" else "h:mm"
    val timeString = remember(currentTimeMillis, settings.use24Hour) {
        SimpleDateFormat(timePattern, Locale.getDefault()).format(dateObj)
    }
    val fullDateString = remember(currentTimeMillis) {
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(dateObj)
    }

    val inertMod = if (isInert) Modifier.clearAndSetSemantics {} else Modifier

    val pullFraction = (smoothPullUpPx / swipeThresholdPx).coerceIn(0f, 1f)
    val depthAlpha = if (reducedMotion) {
        1f
    } else {
        (1f - pullFraction * 0.14f).coerceIn(0.84f, 1f)
    }
    val depthOffsetPx = if (reducedMotion) {
        0f
    } else {
        -(smoothPullUpPx * 0.35f)
    }

    // Subtle staggered entrance animation on return to home (masthead -> card -> dock)
    val slideOffsetPx = remember(density) { with(density) { 14.dp.toPx() } }
    val mastheadEnter = remember { Animatable(1f) }
    val pinnedEnter = remember { Animatable(1f) }
    val dockEnter = remember { Animatable(1f) }

    val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, 2), pageCount = { 3 })

    LaunchedEffect(homeResetTrigger) {
        if (homeResetTrigger > 0 && pagerState.currentPage != 1) {
            if (reducedMotion) {
                pagerState.scrollToPage(1)
            } else {
                pagerState.animateScrollToPage(1, animationSpec = FolioMotion.calmSpring())
            }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage == 2) {
            onRefreshWellbeing()
        }
    }

    LaunchedEffect(resumeTrigger, reducedMotion) {
        if (resumeTrigger > 0 && !reducedMotion) {
            mastheadEnter.snapTo(0f)
            pinnedEnter.snapTo(0f)
            dockEnter.snapTo(0f)
            val enterSpec = FolioMotion.subtleSpring<Float>()
            launch {
                mastheadEnter.animateTo(1f, enterSpec)
            }
            launch {
                delay(35L)
                pinnedEnter.animateTo(1f, enterSpec)
            }
            launch {
                delay(60L)
                dockEnter.animateTo(1f, enterSpec)
            }
        } else {
            mastheadEnter.snapTo(1f)
            pinnedEnter.snapTo(1f)
            dockEnter.snapTo(1f)
        }
    }

    val settingsLabel = stringResource(R.string.cd_quick_settings)
    val backgroundInteraction = remember { MutableInteractionSource() }

    val dockClearance = 112.dp
    // Transient pager indicator visibility: visible while dragging/animating or briefly after settling
    var showIndicatorBriefly by remember { mutableStateOf(false) }
    var lastSettledPage by remember { mutableStateOf(pagerState.currentPage) }
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != lastSettledPage) {
            lastSettledPage = pagerState.currentPage
            showIndicatorBriefly = true
            delay(1_100L)
            showIndicatorBriefly = false
        }
    }
    val indicatorVisible = pagerState.isScrollInProgress || showIndicatorBriefly
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (indicatorVisible) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else FolioMotion.fadeSpring(),
        label = "transient_pager_indicator_alpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvasColor)
            .then(inertMod),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .statusBarsPadding(),
        ) {
            // 3-pane HorizontalPager: 0 = Widgets, 1 = Home, 2 = Digital Wellbeing
            // Scrolls underneath the floating dock fade backdrop with shared dockClearance padding
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isInert,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_horizontal_pager"),
            ) { page ->
                when (page) {
                    0 -> WidgetsPane(
                        settings = settings,
                        currentTimeMillis = currentTimeMillis,
                        alarmSnapshot = alarmSnapshot,
                        displayedYearMonth = displayedYearMonth,
                        monthlyAgenda = monthlyAgenda,
                        hasCalendarPermission = hasCalendarPermission,
                        weatherState = weatherState,
                        scratchpadNote = scratchpadNote,
                        isPageActive = pagerState.currentPage == 0 && !isInert,
                        widgetConfigs = widgetConfigs,
                        bottomPadding = dockClearance,
                        onSelectMonth = onSelectMonth,
                        onOpenCalendar = onOpenCalendar,
                        onOpenAgendaItem = onOpenAgendaItem,
                        onRequestCalendarPermission = onRequestCalendarPermission,
                        onOpenClock = onOpenClock,
                        onOpenWeather = onOpenWeather,
                        onOpenGoogleSearch = onOpenGoogleSearch,
                        onResizeWidget = onResizeWidget,
                        onToggleWidgetEnabled = onToggleWidgetEnabled,
                        onMoveWidgetToIndex = onMoveWidgetToIndex,
                        onResetWidgetLayout = onResetWidgetLayout,
                        onEditScratchpad = onEditScratchpad,
                        onOpenKeep = onOpenKeep,
                    )
                    2 -> WellbeingPane(
                        wellbeingState = wellbeingState,
                        showAppIcons = showAppIcons,
                        dotMatrixIcons = dotMatrixIcons,
                        isPageActive = pagerState.currentPage == 2 && !isInert,
                        bottomPadding = dockClearance,
                        appTimeLimits = appTimeLimits,
                        onRequestUsageAccess = onRequestUsageAccess,
                        onLaunchApp = onLaunchApp,
                        onLaunchPackage = onLaunchPackage,
                        onOpenAppLimit = onOpenAppLimit,
                    )
                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(isInert, swipeThresholdPx) {
                                    if (isInert) return@pointerInput
                                    val velocityTracker = VelocityTracker()
                                    var hasTriggeredDrawer = false
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            hasTriggeredDrawer = false
                                            velocityTracker.resetTracking()
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                                            if (hasTriggeredDrawer) return@detectVerticalDragGestures
                                            if (dragAmount < 0f) {
                                                change.consume()
                                                val next = (rawPullUpPx + -dragAmount * 0.55f)
                                                    .coerceIn(0f, swipeThresholdPx * 1.25f)
                                                rawPullUpPx = next
                                                if (next >= swipeThresholdPx) {
                                                    hasTriggeredDrawer = true
                                                    rawPullUpPx = 0f
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onOpenAllApps()
                                                }
                                            } else if (dragAmount > 0f && rawPullUpPx > 0f) {
                                                change.consume()
                                                rawPullUpPx = (rawPullUpPx - dragAmount * 0.65f).coerceAtLeast(0f)
                                            }
                                        },
                                        onDragCancel = {
                                            rawPullUpPx = 0f
                                            hasTriggeredDrawer = false
                                        },
                                        onDragEnd = {
                                            val velocityY = velocityTracker.calculateVelocity().y
                                            if (!hasTriggeredDrawer && (
                                                    (rawPullUpPx >= swipeThresholdPx * 0.6f && velocityY < 200f) ||
                                                        (rawPullUpPx > swipeThresholdPx * 0.2f && velocityY < -650f)
                                                    )
                                            ) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenAllApps()
                                            }
                                            rawPullUpPx = 0f
                                            hasTriggeredDrawer = false
                                        },
                                    )
                                }
                                .testTag("home_background_surface")
                                .combinedClickable(
                                    interactionSource = backgroundInteraction,
                                    indication = null,
                                    enabled = !isInert,
                                    onLongClickLabel = settingsLabel,
                                    onClick = {},
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onOpenSettings()
                                    },
                                ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationY = depthOffsetPx
                                        alpha = depthAlpha
                                    }
                                    .padding(horizontal = 14.dp),
                            ) {

            // Weather Alert inside Masthead (Open-Meteo condition + time-of-day animated dot-matrix glyph)
            val hourOfDay = remember(currentTimeMillis) {
                Calendar.getInstance().apply { timeInMillis = currentTimeMillis }.get(Calendar.HOUR_OF_DAY)
            }
            val weatherSnapshot = when (weatherState) {
                is WeatherUiState.Ready -> weatherState.snapshot
                is WeatherUiState.Loading -> weatherState.cached
                is WeatherUiState.Error -> weatherState.cached
                WeatherUiState.Idle -> null
            }
            val isDaytime = remember(weatherSnapshot, currentTimeMillis, hourOfDay) {
                val snapshotDay = weatherSnapshot?.isDaytime
                if (snapshotDay != null && abs(currentTimeMillis - weatherSnapshot.updatedAtMillis) < 45 * 60_000L) {
                    snapshotDay
                } else {
                    hourOfDay in 6..18
                }
            }
            val weatherGlyph = resolveWeatherGlyph(
                condition = weatherSnapshot?.condition,
                iconCode = weatherSnapshot?.iconCode,
                isDaytime = isDaytime,
                isError = weatherState is WeatherUiState.Error && weatherState.cached == null,
                isIdle = weatherState is WeatherUiState.Idle,
            )
            val weatherStyle = rememberWeatherVisualStyle(
                glyph = weatherGlyph,
                hourOfDay = hourOfDay,
            )
            val weatherSummary = when (weatherState) {
                is WeatherUiState.Ready -> {
                    val s = weatherState.snapshot
                    "${s.temperatureC.roundToInt()}° · ${s.condition}"
                }
                is WeatherUiState.Loading -> {
                    val c = weatherState.cached
                    if (c != null) "${c.temperatureC.roundToInt()}° · ${c.condition}"
                    else stringResource(R.string.context_weather_loading)
                }
                is WeatherUiState.Error -> {
                    val c = weatherState.cached
                    if (c != null) "${c.temperatureC.roundToInt()}° · ${c.condition}"
                    else stringResource(R.string.context_weather_error)
                }
                WeatherUiState.Idle -> stringResource(R.string.context_weather_unavailable)
            }
            val weatherCityText = weatherSnapshot?.city?.takeIf { it.isNotBlank() }
            val weatherSummaryColor = if (weatherState is WeatherUiState.Idle) {
                palette.inkSecondary
            } else {
                palette.inkPrimary
            }
            val weatherDisplayText = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = weatherSummaryColor,
                        fontWeight = FontWeight.SemiBold,
                    )
                ) {
                    append(weatherSummary)
                }
                if (weatherCityText != null) {
                    withStyle(SpanStyle(color = palette.inkSecondary.copy(alpha = 0.5f))) {
                        append(" · ")
                    }
                    withStyle(
                        SpanStyle(
                            color = palette.inkSecondary,
                            fontWeight = FontWeight.Medium,
                        )
                    ) {
                        append(weatherCityText)
                    }
                }
            }

            val relevantSchedule = remember(hasCalendarPermission, todayAgenda, currentTimeMillis) {
                if (!hasCalendarPermission || todayAgenda.isEmpty()) {
                    emptyList()
                } else {
                    todayAgenda
                        .filter { it.endMillis >= currentTimeMillis - 5 * 60_000L }
                        .ifEmpty { todayAgenda }
                        .take(2)
                }
            }
            val mastheadGaps = remember(relevantSchedule.isNotEmpty()) {
                if (relevantSchedule.isNotEmpty()) {
                    listOf(8.dp, 6.dp, 10.dp, 4.dp, 10.dp)
                } else {
                    listOf(8.dp, 10.dp, 4.dp, 10.dp)
                }
            }

            // Editorial Serif Masthead — clean optical hierarchy:
            //   14dp below status bar -> Eyebrow (18dp)
            //   8dp -> Hero Playfair Greeting (35sp / 42sp leading)
            //   [optional concise schedule lines when upcoming events exist]
            //   10dp -> Time (34sp)
            //   4dp -> Date (14sp, tight temporal pair with Time)
            //   10dp -> Media row (15dp waveform + 12sp track)
            MastheadStack(
                gapsAfter = mastheadGaps,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = mastheadEnter.value
                        alpha = 0.25f + 0.75f * p
                        translationY = (1f - p) * slideOffsetPx
                    }
                    .testTag("home_masthead"),
            ) {
                // 1. Cycling eyebrow row: Weather, Alarm, and Agenda alerts (battery stays removed)
                val displayedCard = if (activeAmbientCard == AmbientCardType.BATTERY) {
                    AmbientCardType.WEATHER
                } else {
                    activeAmbientCard
                }
                val ambientInteraction = remember { MutableInteractionSource() }
                val ambientPressed by ambientInteraction.collectIsPressedAsState()
                val ambientScale by animateFloatAsState(
                    targetValue = if (ambientPressed && !reducedMotion) 0.97f else 1f,
                    animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                    label = "ambient_press_scale",
                )
                val ambientDesc = when (displayedCard) {
                    AmbientCardType.WEATHER -> if (weatherCityText != null) {
                        "Weather in $weatherCityText: $weatherSummary. Tap to switch to alarm, long press to open weather app."
                    } else {
                        "Weather: $weatherSummary. Tap to switch to alarm, long press to open weather app."
                    }
                    AmbientCardType.ALARM -> "Alarm: ${alarmSnapshot.formattedTime ?: "None"}. Tap to cycle alerts, long press for alarms."
                    AmbientCardType.AGENDA -> "Agenda. Tap to cycle alerts, long press for calendar."
                    AmbientCardType.BATTERY -> ""
                }
                MastheadSlot(
                    topBias = 14.dp,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = ambientScale
                            scaleY = ambientScale
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            interactionSource = ambientInteraction,
                            indication = null,
                            onLongClickLabel = if (displayedCard == AmbientCardType.WEATHER) {
                                "Open weather app"
                            } else {
                                "Open alert details"
                            },
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCycleAmbientCard()
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (displayedCard == AmbientCardType.WEATHER) {
                                    onOpenWeather()
                                } else {
                                    onOpenAmbientTarget(displayedCard)
                                }
                            },
                        )
                        .testTag("weather_context_row")
                        .semantics {
                            role = Role.Button
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = ambientDesc
                        },
                ) {
                    AnimatedContent(
                        targetState = displayedCard,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                fadeIn(FolioMotion.fadeSpring()) togetherWith
                                    fadeOut(FolioMotion.fadeSpring())
                            }
                        },
                        label = "ambient_card_transition",
                    ) { targetCard ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                when (targetCard) {
                                    AmbientCardType.WEATHER, AmbientCardType.BATTERY -> {
                                        WeatherDotIcon(
                                            style = weatherStyle,
                                            size = 18.dp,
                                            reducedMotion = reducedMotion,
                                        )
                                    }
                                    AmbientCardType.ALARM -> {
                                        Icon(
                                            imageVector = Icons.Rounded.Alarm,
                                            contentDescription = null,
                                            tint = if (alarmSnapshot.formattedTime != null) {
                                                palette.crimson
                                            } else {
                                                palette.inkSecondary
                                            },
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    AmbientCardType.AGENDA -> {
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarToday,
                                            contentDescription = null,
                                            tint = if (hasCalendarPermission && todayAgenda.isNotEmpty()) {
                                                palette.crimson
                                            } else {
                                                palette.inkSecondary
                                            },
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }
                            when (targetCard) {
                                AmbientCardType.WEATHER, AmbientCardType.BATTERY -> {
                                    Text(
                                        text = weatherDisplayText,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = GeometricSans,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            letterSpacing = 0.em,
                                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                AmbientCardType.ALARM -> {
                                    val alarmText = alarmSnapshot.formattedTime?.let {
                                        "$it · ${stringResource(R.string.ambient_alarm_label)}"
                                    } ?: stringResource(R.string.ambient_no_alarm)
                                    Text(
                                        text = alarmText,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = GeometricSans,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.em,
                                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                        ),
                                        color = if (alarmSnapshot.formattedTime != null) palette.inkPrimary else palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                AmbientCardType.AGENDA -> {
                                    val agendaText = when {
                                        !hasCalendarPermission -> stringResource(R.string.agenda_permission_prompt)
                                        todayAgenda.isEmpty() -> stringResource(R.string.agenda_empty_today)
                                        else -> {
                                            val next = todayAgenda.first()
                                            val timeStr = if (next.isAllDay) {
                                                "Today"
                                            } else {
                                                val pattern = if (settings.use24Hour) "HH:mm" else "h:mm a"
                                                SimpleDateFormat(pattern, Locale.getDefault()).format(Date(next.startMillis))
                                            }
                                            "$timeStr · ${next.title}"
                                        }
                                    }
                                    Text(
                                        text = agendaText,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = GeometricSans,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.em,
                                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                        ),
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Playful yet professional editorial greeting headline (Playfair Display)
                val hasUpcomingEvent = hasCalendarPermission && todayAgenda.isNotEmpty()
                val fallbackGreeting = remember(
                    currentTimeMillis,
                    hourOfDay,
                    weatherSnapshot?.condition,
                    weatherSnapshot?.temperatureC,
                    hasUpcomingEvent,
                ) {
                    buildContextualFallbackGreeting(
                        timeMillis = currentTimeMillis,
                        hourOfDay = hourOfDay,
                        weatherCondition = weatherSnapshot?.condition,
                        temperatureC = weatherSnapshot?.temperatureC,
                        hasUpcomingEvent = hasUpcomingEvent,
                    )
                }
                val resolvedGreeting = customGreeting?.takeIf { it.isNotBlank() } ?: fallbackGreeting
                val greetingLines = remember(resolvedGreeting) {
                    formatTwoLineGreetingLines(resolvedGreeting)
                }
                val dotSize = 7.dp
                val dotGap = 2.dp
                val dotWidthSp = with(density) { (dotSize + dotGap).toSp() }
                val dotHeightSp = with(density) { dotSize.toSp() }
                val inlineDotContent = remember(dotWidthSp, dotHeightSp) {
                    mapOf(
                        "red_period" to InlineTextContent(
                            Placeholder(
                                width = dotWidthSp,
                                height = dotHeightSp,
                                placeholderVerticalAlign = PlaceholderVerticalAlign.AboveBaseline,
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = dotGap),
                                contentAlignment = Alignment.BottomStart,
                            ) {
                                CrimsonPeriodDot(size = dotSize)
                            }
                        }
                    )
                }

                AnimatedContent(
                    targetState = greetingLines,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn(FolioMotion.fadeSpring()) togetherWith
                                fadeOut(FolioMotion.fadeSpring())
                        }
                    },
                    label = "masthead_greeting",
                ) { lines ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {}
                            .testTag("masthead_greeting_text"),
                    ) {
                        val line1Text = buildAnnotatedString {
                            append(lines.first)
                            if (lines.second.isEmpty()) {
                                appendInlineContent("red_period", ".")
                            }
                        }
                        Text(
                            text = line1Text,
                            inlineContent = inlineDotContent,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = EditorialSerif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 35.sp,
                                lineHeight = 42.sp,
                                letterSpacing = (-0.7).sp,
                            ),
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (lines.second.isNotEmpty()) {
                            val line2Text = buildAnnotatedString {
                                append(lines.second)
                                appendInlineContent("red_period", ".")
                            }
                            Text(
                                text = line2Text,
                                inlineContent = inlineDotContent,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = EditorialSerif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 35.sp,
                                    lineHeight = 42.sp,
                                    letterSpacing = (-0.7).sp,
                                ),
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // 2b. Optional concise upcoming schedule inside the hero greeting area (omitted when clear)
                if (relevantSchedule.isNotEmpty()) {
                    val scheduleInteraction = remember { MutableInteractionSource() }
                    val schedulePressed by scheduleInteraction.collectIsPressedAsState()
                    val scheduleScale by animateFloatAsState(
                        targetValue = if (schedulePressed && !reducedMotion) 0.98f else 1f,
                        animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                        label = "schedule_press_scale",
                    )
                    val timePattern = if (settings.use24Hour) "HH:mm" else "h:mm a"
                    MastheadSlot(
                        topBias = 4.dp,
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = scheduleScale
                                scaleY = scheduleScale
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                interactionSource = scheduleInteraction,
                                indication = null,
                                onLongClickLabel = "Open calendar",
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenAgendaItem(relevantSchedule.first())
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onOpenCalendar()
                                },
                            )
                            .testTag("masthead_upcoming_schedule"),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            relevantSchedule.forEachIndexed { index, item ->
                                val timeStr = if (item.isAllDay) {
                                    "All day"
                                } else {
                                    SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(item.startMillis))
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.testTag("agenda_event_row_$index"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(if (index == 0) palette.crimson else palette.inkTertiary),
                                    )
                                    Text(
                                        text = "$timeStr · ${item.title}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = GeometricSans,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                        ),
                                        color = if (index == 0) palette.inkPrimary.copy(alpha = 0.86f) else palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Time readout (grouped closely with Date below)
                val timeInteraction = remember { MutableInteractionSource() }
                val timePressed by timeInteraction.collectIsPressedAsState()
                val timeScale by animateFloatAsState(
                    targetValue = if (timePressed && !reducedMotion) 0.97f else 1f,
                    animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                    label = "time_press_scale",
                )
                MastheadSlot(
                    bottomBias = 2.dp,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = timeScale
                            scaleY = timeScale
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = timeInteraction,
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenClock()
                            },
                        )
                        .testTag("masthead_time_row")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Time $timeString. Tap to open clock."
                        },
                ) {
                    Text(
                        text = timeString,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = EditorialSerif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 34.sp,
                            lineHeight = 36.sp,
                            letterSpacing = (-0.6).sp,
                            fontFeatureSettings = TABULAR_NUMERALS,
                        ),
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // 4. Day & date readout
                val dateInteraction = remember { MutableInteractionSource() }
                val datePressed by dateInteraction.collectIsPressedAsState()
                val dateScale by animateFloatAsState(
                    targetValue = if (datePressed && !reducedMotion) 0.97f else 1f,
                    animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                    label = "date_press_scale",
                )
                MastheadSlot(
                    topBias = 2.dp,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = dateScale
                            scaleY = dateScale
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = dateInteraction,
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenCalendar()
                            },
                        )
                        .testTag("masthead_date_row")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Date $fullDateString. Tap to open calendar."
                        },
                ) {
                    Text(
                        text = fullDateString,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = GeometricSans,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                        ),
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("masthead_date_text"),
                    )
                }

                // 5. Media waveform + active track readout
                val mediaTextInteraction = remember { MutableInteractionSource() }
                val mediaTextPressed by mediaTextInteraction.collectIsPressedAsState()
                val waveformInteraction = remember { MutableInteractionSource() }
                val waveformPressed by waveformInteraction.collectIsPressedAsState()
                val mediaScale by animateFloatAsState(
                    targetValue = if ((mediaTextPressed || waveformPressed) && !reducedMotion) 0.97f else 1f,
                    animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                    label = "media_press_scale",
                )
                val waveformScale by animateFloatAsState(
                    targetValue = if (waveformPressed && !reducedMotion) 0.88f else 1f,
                    animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                    label = "waveform_press_scale",
                )
                val audioPlayingLabel = stringResource(R.string.media_audio_playing)
                val noMediaLabel = stringResource(R.string.media_none_playing)
                val togglePlayPauseDesc = stringResource(R.string.cd_media_toggle_play_pause)
                val hasMediaSession = mediaState !is MediaPlaybackUiState.Idle
                val isCurrentlyPlaying = when (mediaState) {
                    is MediaPlaybackUiState.Active -> mediaState.isPlaying
                    MediaPlaybackUiState.AudioActiveUnknown -> true
                    is MediaPlaybackUiState.Idle -> false
                }
                val mediaText = when (mediaState) {
                    is MediaPlaybackUiState.Active -> {
                        val secondary = mediaState.artist.ifBlank { mediaState.appLabel }
                        if (secondary.isNotBlank() && !secondary.equals(mediaState.title, ignoreCase = true)) {
                            "${mediaState.title} · $secondary"
                        } else {
                            mediaState.title
                        }
                    }
                    MediaPlaybackUiState.AudioActiveUnknown -> audioPlayingLabel
                    is MediaPlaybackUiState.Idle -> noMediaLabel
                }
                val mediaTextColor = when {
                    isCurrentlyPlaying -> palette.inkPrimary
                    mediaState is MediaPlaybackUiState.Active -> palette.inkSecondary
                    else -> palette.inkTertiary
                }

                val skipThresholdPx = remember(density) { with(density) { 48.dp.toPx() } }
                var rawMediaDragPx by remember { mutableFloatStateOf(0f) }
                var crossedSkipThreshold by remember { mutableStateOf(false) }
                val smoothMediaDragPx by animateFloatAsState(
                    targetValue = rawMediaDragPx,
                    animationSpec = if (reducedMotion) snap() else FolioMotion.calmSpring(),
                    label = "media_swipe_drag",
                )
                val swipeMorphProgress = (smoothMediaDragPx / skipThresholdPx).coerceIn(-1f, 1f)

                MastheadMediaRow(
                    topBias = 5.dp,
                    iconSize = 15.dp,
                    textStartOffset = 24.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(hasMediaSession, skipThresholdPx) {
                            if (!hasMediaSession) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                val touchSlop = viewConfiguration.touchSlop
                                var totalDx = 0f
                                var totalDy = 0f
                                var gestureLockedHorizontal = false
                                var gestureAbortedVertical = false
                                crossedSkipThreshold = false

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) {
                                        if (gestureLockedHorizontal) {
                                            val finalDrag = rawMediaDragPx
                                            rawMediaDragPx = 0f
                                            crossedSkipThreshold = false
                                            if (finalDrag <= -skipThresholdPx) {
                                                onSkipNextMedia()
                                            } else if (finalDrag >= skipThresholdPx) {
                                                onSkipPreviousMedia()
                                            }
                                        }
                                        break
                                    }
                                    val dx = change.position.x - change.previousPosition.x
                                    val dy = change.position.y - change.previousPosition.y
                                    if (!gestureLockedHorizontal && !gestureAbortedVertical) {
                                        totalDx += dx
                                        totalDy += dy
                                        if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                            if (abs(totalDx) >= abs(totalDy)) {
                                                gestureLockedHorizontal = true
                                            } else {
                                                gestureAbortedVertical = true
                                                rawMediaDragPx = 0f
                                                crossedSkipThreshold = false
                                            }
                                        }
                                    }
                                    if (gestureLockedHorizontal) {
                                        change.consume()
                                        val maxDrag = skipThresholdPx * 1.4f
                                        val next = (rawMediaDragPx + dx).coerceIn(-maxDrag, maxDrag)
                                        rawMediaDragPx = next
                                        val overThreshold = next <= -skipThresholdPx || next >= skipThresholdPx
                                        if (overThreshold && !crossedSkipThreshold) {
                                            crossedSkipThreshold = true
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else if (!overThreshold && crossedSkipThreshold) {
                                            crossedSkipThreshold = false
                                        }
                                    }
                                }
                                if (!gestureLockedHorizontal && rawMediaDragPx != 0f) {
                                    rawMediaDragPx = 0f
                                    crossedSkipThreshold = false
                                }
                            }
                        }
                        .graphicsLayer {
                            translationX = if (reducedMotion) 0f else smoothMediaDragPx * 0.28f
                            scaleX = mediaScale
                            scaleY = mediaScale
                        }
                        .testTag("masthead_media_row"),
                    waveformButton = {
                        val waveformTopPadding = remember(density) {
                            with(density) {
                                (5.dp.toPx() + (16.sp.toPx() * 0.565f) - (15.dp.toPx() / 2f))
                                    .toDp()
                                    .coerceAtLeast(0.dp)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(percent = 50))
                                .clickable(
                                    interactionSource = waveformInteraction,
                                    indication = null,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (hasMediaSession) {
                                            onToggleMediaPlayPause()
                                        } else {
                                            onOpenMedia()
                                        }
                                    },
                                )
                                .padding(top = waveformTopPadding)
                                .testTag("masthead_media_waveform_button")
                                .semantics {
                                    role = Role.Button
                                    contentDescription = if (hasMediaSession) togglePlayPauseDesc else "Open media player"
                                },
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            MediaWaveformIcon(
                                isPlaying = isCurrentlyPlaying,
                                hasMedia = hasMediaSession,
                                tint = if (isCurrentlyPlaying || abs(swipeMorphProgress) > 0.08f) {
                                    palette.inkPrimary
                                } else {
                                    palette.inkTertiary
                                },
                                reducedMotion = reducedMotion,
                                size = 15.dp,
                                swipeProgress = swipeMorphProgress,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = waveformScale
                                    scaleY = waveformScale
                                },
                            )
                        }
                    },
                    mediaTextButton = {
                        MastheadSlot(
                            topBias = 5.dp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = mediaTextInteraction,
                                    indication = null,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenMedia()
                                    },
                                )
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "$mediaText. Tap to open media player. Swipe left for next track, right for previous track."
                                },
                        ) {
                            Text(
                                text = mediaText,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    letterSpacing = 0.em,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = mediaTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("masthead_media_text"),
                            )
                        }
                    },
                )
            }

            Spacer(modifier = Modifier.weight(1f, fill = true))
            Spacer(modifier = Modifier.height(4.dp))

            // Primary Detached Hero Surface & Agenda (staggered entrance behind masthead)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = pinnedEnter.value
                        alpha = 0.25f + 0.75f * p
                        translationY = (1f - p) * slideOffsetPx
                    },
            ) {
            val heroShape = SquircleShape(FolioRadii.HeroCard)
            if (pinnedApps.isEmpty()) {
                // Intentional dashed void outline for empty state
                val emptyInteraction = remember { MutableInteractionSource() }
                val emptyPressed by emptyInteraction.collectIsPressedAsState()
                val emptyScale by animateFloatAsState(
                    targetValue = if (emptyPressed && !reducedMotion) 0.98f else 1f,
                    animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                    label = "empty_pinned_scale",
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = emptyScale
                            scaleY = emptyScale
                        }
                        .testTag("pinned_apps_card")
                        .clip(heroShape)
                        .dashedVoidOutline(heroShape, palette.inkTertiary.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = emptyInteraction,
                            indication = null,
                            onClick = onOpenAllApps,
                        )
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.pinned_empty_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                    )
                }
            } else {
                EditorialCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pinned_apps_card"),
                    shape = heroShape,
                    elevationLevel = ElevationLevel.L3_HERO,
                    containerColor = palette.surface,
                ) {
                    pinnedApps.forEachIndexed { index, app ->
                        val rowDesc = "Open ${app.displayLabel}, ${app.category.label}. Long press for options."
                        TactileRow(
                            onClick = { onLaunchApp(app) },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onAppLongPress(app)
                            },
                            minHeight = 64.dp,
                            modifier = Modifier
                                .testTag("pinned_app_row_$index")
                                .semantics { contentDescription = rowDesc },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 26.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (showAppIcons) {
                                    val iconBitmap = remember(dotMatrixIcons, app.packageName) {
                                        dotMatrixIcons[app.packageName]
                                    }
                                    val iconMod = Modifier.size(28.dp)
                                    if (iconBitmap != null) {
                                        Image(
                                            bitmap = iconBitmap,
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            filterQuality = FilterQuality.None,
                                            modifier = iconMod,
                                        )
                                    } else {
                                        Spacer(modifier = iconMod)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                }
                                Text(
                                    text = app.displayLabel,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = GeometricSans,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 16.sp,
                                        lineHeight = 20.sp,
                                        letterSpacing = (-0.15).sp,
                                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                    ),
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = app.category.label,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = GeometricSans,
                                        fontSize = 12.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                    ),
                                    color = palette.inkSecondary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(start = 12.dp),
                                )
                            }
                        }
                        if (index < pinnedApps.lastIndex) {
                            EditorialDivider(startPadding = 26.dp, endPadding = 26.dp)
                        }
                    }
                }
            }

            // Increased clearance lifts pinned apps box up slightly for coherent bottom breathing room
            Spacer(modifier = Modifier.height(dockClearance + 16.dp))
                            }
                        }
                    }
                }
            }
            }

            // Overlaid multi-stepped vertical fade backdrop with transient indicator & pinned 4-action dock
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.22f to canvasColor.copy(alpha = 0.24f),
                            0.48f to canvasColor.copy(alpha = 0.62f),
                            0.74f to canvasColor.copy(alpha = 0.90f),
                            1.00f to canvasColor,
                        )
                    )
                    .navigationBarsPadding()
                    .padding(top = 24.dp, bottom = 14.dp)
                    .testTag("home_dock_backdrop"),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Transient 3-capsule page indicator tucked directly above the 4-action dock
                    HomePageIndicator(
                        pagerState = pagerState,
                        reducedMotion = reducedMotion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .graphicsLayer { alpha = indicatorAlpha }
                            .testTag("home_page_indicator"),
                    )

                    // 4 Quick-Action Icon Pills (Phone, Messages, Camera, Files) pinned across all 3 panes
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .graphicsLayer {
                                val p = dockEnter.value
                                alpha = 0.25f + 0.75f * p
                                translationY = (1f - p) * slideOffsetPx
                            }
                            .testTag("home_quick_pills_row"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                ActionIconPillButton(
                    painter = painterResource(R.drawable.ic_dock_phone),
                    contentDescription = stringResource(R.string.quick_phone),
                    containerColor = palette.secondaryButton,
                    iconColor = palette.dockIconTint,
                    applyTopRim = palette.isDark,
                    iconSize = 25.dp,
                    height = 60.dp,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenPhone()
                    },
                    testTag = "home_quick_phone",
                    modifier = Modifier.weight(1f),
                )
                ActionIconPillButton(
                    painter = painterResource(R.drawable.ic_dock_messages),
                    contentDescription = stringResource(R.string.quick_messages),
                    containerColor = palette.secondaryButton,
                    iconColor = palette.dockIconTint,
                    applyTopRim = palette.isDark,
                    iconSize = 25.dp,
                    height = 60.dp,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenMessages()
                    },
                    testTag = "home_quick_messages",
                    modifier = Modifier.weight(1f),
                )
                ActionIconPillButton(
                    painter = painterResource(R.drawable.ic_dock_camera),
                    contentDescription = stringResource(R.string.quick_camera),
                    containerColor = palette.secondaryButton,
                    iconColor = palette.dockIconTint,
                    applyTopRim = palette.isDark,
                    iconSize = 25.dp,
                    height = 60.dp,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenCamera()
                    },
                    testTag = "home_quick_camera",
                    modifier = Modifier.weight(1f),
                )
                ActionIconPillButton(
                    painter = painterResource(R.drawable.ic_dock_files),
                    contentDescription = stringResource(R.string.quick_files),
                    containerColor = palette.secondaryButton,
                    iconColor = palette.dockIconTint,
                    applyTopRim = palette.isDark,
                    iconSize = 25.dp,
                    height = 60.dp,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenFiles()
                    },
                    testTag = "home_quick_files",
                    modifier = Modifier.weight(1f),
                )
            }
                }
            }
        }
    }
}

@Composable
private fun HomePageIndicator(
    pagerState: PagerState,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
    val descriptions = listOf(
        stringResource(R.string.pager_widgets_label),
        stringResource(R.string.pager_home_label),
        stringResource(R.string.pager_wellbeing_label),
    )

    Row(
        modifier = modifier
            .height(12.dp)
            .semantics {
                contentDescription = descriptions.getOrElse(pagerState.currentPage) { "" }
            },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until pagerState.pageCount) {
            val distance = abs(position - index).coerceIn(0f, 1f)
            val activeFraction = 1f - distance
            val widthDp by animateFloatAsState(
                targetValue = 5f + 13f * activeFraction,
                animationSpec = if (reducedMotion) snap() else FolioMotion.snappySpring(),
                label = "page_indicator_width_$index",
            )
            Box(
                modifier = Modifier
                    .width(widthDp.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(
                        palette.inkPrimary.copy(alpha = 0.20f + 0.60f * activeFraction)
                    )
                    .testTag("home_page_dot_$index"),
            )
        }
    }
}

private val MastheadVisualTopLine = HorizontalAlignmentLine(::min)
private val MastheadVisualBottomLine = HorizontalAlignmentLine(::max)

/**
 * Wraps a masthead element in a >=48.dp touch target while exposing the exact visual top and bottom
 * bounds via [MastheadVisualTopLine] and [MastheadVisualBottomLine] so [MastheadStack] can space
 * elements optically without hardcoded coordinates or font-scale collisions.
 */
@Composable
private fun MastheadSlot(
    modifier: Modifier = Modifier,
    minTouchSize: Dp = 48.dp,
    topBias: Dp? = null,
    bottomBias: Dp? = null,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier,
    ) { measurables, constraints ->
        val placeable = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val visualH = placeable.height
        val minPx = minTouchSize.roundToPx()
        val layoutH = maxOf(visualH, minPx)
        val layoutW = maxOf(placeable.width, minPx, constraints.minWidth)
        val topOffset = when {
            topBias != null -> topBias.roundToPx().coerceIn(0, (layoutH - visualH).coerceAtLeast(0))
            bottomBias != null -> (layoutH - visualH - bottomBias.roundToPx()).coerceIn(0, (layoutH - visualH).coerceAtLeast(0))
            else -> (layoutH - visualH) / 2
        }
        layout(
            width = layoutW,
            height = layoutH,
            alignmentLines = mapOf(
                MastheadVisualTopLine to topOffset,
                MastheadVisualBottomLine to (topOffset + visualH),
            ),
        ) {
            placeable.placeRelative(0, topOffset)
        }
    }
}

/**
 * Lays out the masthead's vertical sections using each child's visual bounds so optical gaps
 * remain crisp and consistent across font scales while preserving 48.dp interactive hit targets.
 */
@Composable
private fun MastheadStack(
    gapsAfter: List<Dp>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier,
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val yPositions = IntArray(placeables.size)
        var visualCursor = 0
        var maxBottom = 0

        placeables.forEachIndexed { index, placeable ->
            val rawTop = placeable[MastheadVisualTopLine]
            val vTop = if (rawTop != AlignmentLine.Unspecified) rawTop else 0
            val rawBottom = placeable[MastheadVisualBottomLine]
            val vBottom = if (rawBottom != AlignmentLine.Unspecified) rawBottom else placeable.height

            val y = if (index == 0) 0 else (visualCursor - vTop).coerceAtLeast(0)
            yPositions[index] = y
            visualCursor = y + vBottom
            gapsAfter.getOrNull(index)?.let { gap ->
                visualCursor += gap.roundToPx()
            }
            maxBottom = maxOf(maxBottom, y + placeable.height)
        }

        val width = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            placeables.maxOfOrNull { it.width } ?: 0
        }
        layout(width = width, height = maxBottom) {
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(0, yPositions[index])
            }
        }
    }
}

/**
 * Places the 48x48dp waveform button and clickable media label side-by-side on the same visual
 * baseline, keeping the waveform glyph flush at x=0 and vertically aligned with the media text.
 */
@Composable
private fun MastheadMediaRow(
    topBias: Dp,
    iconSize: Dp,
    textStartOffset: Dp,
    modifier: Modifier = Modifier,
    minTouchHeight: Dp = 48.dp,
    waveformButton: @Composable () -> Unit,
    mediaTextButton: @Composable () -> Unit,
) {
    Layout(
        contents = listOf(waveformButton, mediaTextButton),
        modifier = modifier,
    ) { (waveformMeasurables, textMeasurables), constraints ->
        val textStartPx = textStartOffset.roundToPx()
        val minTouchPx = minTouchHeight.roundToPx()
        val textMaxWidth = if (constraints.hasBoundedWidth) {
            (constraints.maxWidth - textStartPx).coerceAtLeast(minTouchPx)
        } else {
            constraints.maxWidth
        }
        val waveformPlaceable = waveformMeasurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val textPlaceable = textMeasurables.first().measure(
            constraints.copy(minWidth = 0, maxWidth = textMaxWidth, minHeight = 0)
        )

        val iconPx = iconSize.roundToPx()
        val waveformX = -((waveformPlaceable.width - iconPx) / 2)
        val rawTextTop = textPlaceable[MastheadVisualTopLine]
        val textTop = if (rawTextTop != AlignmentLine.Unspecified) rawTextTop else topBias.roundToPx()
        val rawTextBottom = textPlaceable[MastheadVisualBottomLine]
        val textBottom = if (rawTextBottom != AlignmentLine.Unspecified) rawTextBottom else textPlaceable.height
        val visualBottom = maxOf(textBottom, textTop + iconPx)
        val layoutH = maxOf(minTouchPx, waveformPlaceable.height, textPlaceable.height)
        val layoutW = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            textStartPx + textPlaceable.width
        }

        layout(
            width = layoutW,
            height = layoutH,
            alignmentLines = mapOf(
                MastheadVisualTopLine to textTop,
                MastheadVisualBottomLine to visualBottom,
            ),
        ) {
            waveformPlaceable.placeRelative(waveformX, 0)
            textPlaceable.placeRelative(textStartPx, 0)
        }
    }
}

