package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.AgendaItem
import com.example.data.AlarmSnapshot
import com.example.data.FolioWidgetType
import com.example.data.LauncherSettings
import com.example.data.PackedWidgetPlacement
import com.example.data.WeatherUiState
import com.example.data.WidgetPlacementConfig
import com.example.data.WidgetSize
import com.example.data.defaultWidgetConfigs
import com.example.data.packWidgetsIntoGrid
import com.example.ui.theme.EditorialSerif
import com.example.ui.theme.FolioRadii
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.INTER_OPENTYPE_TABULAR
import com.example.ui.theme.SquircleShape
import com.example.ui.theme.TABULAR_NUMERALS
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ResizeAxis {
    WIDTH,
    HEIGHT,
    BOTH,
}

/**
 * Page 0 (Left): Customizable 4-column editorial widgets pane with 1:1 row/col square units
 * (1x1 as perfect circles), hold-to-edit mode, grab-handle resizing, and drag repositioning.
 */
@Composable
fun WidgetsPane(
    settings: LauncherSettings,
    currentTimeMillis: Long,
    alarmSnapshot: AlarmSnapshot,
    displayedYearMonth: Pair<Int, Int>,
    monthlyAgenda: List<AgendaItem>,
    hasCalendarPermission: Boolean,
    weatherState: WeatherUiState,
    scratchpadNote: String,
    isPageActive: Boolean,
    widgetConfigs: List<WidgetPlacementConfig> = defaultWidgetConfigs(),
    bottomPadding: Dp = 112.dp,
    onSelectMonth: (year: Int, monthZeroIndexed: Int) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenAgendaItem: (AgendaItem) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenClock: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenGoogleSearch: () -> Unit = {},
    onResizeWidget: (FolioWidgetType, WidgetSize) -> Unit = { _, _ -> },
    onToggleWidgetEnabled: (FolioWidgetType) -> Unit = {},
    onMoveWidgetToIndex: (FolioWidgetType, Int) -> Unit = { _, _ -> },
    onResetWidgetLayout: () -> Unit = {},
    onEditScratchpad: () -> Unit,
    onOpenKeep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val reducedMotion = rememberReducedMotion()
    val heroShape = SquircleShape(FolioRadii.HeroCard)

    var isEditMode by remember { mutableStateOf(false) }
    var selectedWidgetType by remember { mutableStateOf<FolioWidgetType?>(null) }

    // Active drag-to-reposition state
    var draggingWidgetType by remember { mutableStateOf<FolioWidgetType?>(null) }
    var dragStartOriginPx by remember { mutableStateOf(Offset.Zero) }
    var dragOffsetPx by remember { mutableStateOf(Offset.Zero) }

    // Active grab-handle resize state
    var resizingWidgetType by remember { mutableStateOf<FolioWidgetType?>(null) }
    var resizeStartOriginPx by remember { mutableStateOf(Offset.Zero) }
    var resizeStartSizePx by remember { mutableStateOf(Size.Zero) }
    var resizeCurrentDeltaPx by remember { mutableStateOf(Offset.Zero) }
    var resizePreviewSize by remember { mutableStateOf<WidgetSize?>(null) }

    LaunchedEffect(isPageActive) {
        if (!isPageActive && isEditMode) {
            isEditMode = false
            selectedWidgetType = null
            draggingWidgetType = null
            resizingWidgetType = null
        }
    }

    BackHandler(enabled = isEditMode) {
        isEditMode = false
        selectedWidgetType = null
        draggingWidgetType = null
        resizingWidgetType = null
    }

    val packedGrid = remember(widgetConfigs) { packWidgetsIntoGrid(widgetConfigs, columns = 4) }
    val hiddenWidgets = remember(widgetConfigs) { widgetConfigs.filter { !it.enabled } }

    val latestConfigs by rememberUpdatedState(widgetConfigs)
    val latestPlacements by rememberUpdatedState(packedGrid.placements)

    fun enterEditMode(type: FolioWidgetType?) {
        val fallback = packedGrid.placements.firstOrNull()?.config?.type
        selectedWidgetType = type ?: fallback
        isEditMode = true
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("widgets_pane"),
        userScrollEnabled = draggingWidgetType == null && resizingWidgetType == null,
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 10.dp,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Editorial Pane Header
        item(key = "widgets_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    MicroLabel(
                        text = stringResource(
                            if (isEditMode) R.string.widgets_edit_eyebrow else R.string.widgets_eyebrow
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = stringResource(R.string.widgets_title),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = EditorialSerif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 30.sp,
                                lineHeight = 34.sp,
                                letterSpacing = (-0.6).sp,
                            ),
                            color = palette.inkPrimary,
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Box(modifier = Modifier.padding(bottom = 5.dp)) {
                            CrimsonPeriodDot(size = 6.dp)
                        }
                    }
                    if (isEditMode) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.widgets_edit_hint),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = GeometricSans,
                                fontSize = 11.sp,
                            ),
                            color = palette.inkSecondary,
                        )
                    }
                }

                if (isEditMode) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EditorialPillButton(
                            text = stringResource(R.string.widgets_menu_reset),
                            filled = false,
                            testTag = "widgets_edit_reset_button",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onResetWidgetLayout()
                                selectedWidgetType = defaultWidgetConfigs().firstOrNull()?.type
                            },
                        )
                        EditorialPillButton(
                            text = stringResource(R.string.widgets_edit_done),
                            filled = true,
                            testTag = "widgets_edit_done_button",
                            onClick = {
                                isEditMode = false
                                selectedWidgetType = null
                                draggingWidgetType = null
                                resizingWidgetType = null
                            },
                        )
                    }
                } else {
                    EditorialPillButton(
                        text = stringResource(R.string.widgets_customize_action),
                        filled = false,
                        testTag = "widgets_customize_button",
                        onClick = { enterEditMode(null) },
                    )
                }
            }
        }

        // Dynamic 4-column packed square-unit widget grid (rowUnit == colWidth)
        item(key = "widgets_packed_grid") {
            if (packedGrid.placements.isEmpty()) {
                EditorialCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("widgets_empty_state"),
                    shape = heroShape,
                    elevationLevel = ElevationLevel.L3_HERO,
                    containerColor = palette.surface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.widgets_menu_empty),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GeometricSans,
                                fontSize = 13.sp,
                            ),
                            color = palette.inkSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EditorialPillButton(
                                text = stringResource(R.string.widgets_menu_reset),
                                filled = true,
                                testTag = "widgets_empty_reset_button",
                                onClick = onResetWidgetLayout,
                            )
                            if (!isEditMode) {
                                EditorialPillButton(
                                    text = stringResource(R.string.widgets_customize_action),
                                    filled = false,
                                    testTag = "widgets_empty_customize_button",
                                    onClick = { enterEditMode(null) },
                                )
                            }
                        }
                    }
                }
            } else {
                val gridGap = 10.dp
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("widgets_grid_container"),
                ) {
                    val colWidth = ((maxWidth - gridGap * 3) / 4f).coerceAtLeast(56.dp)
                    // Strict 1:1 row/column ratio so every NxN widget is square and 1x1 is a perfect circle
                    val rowUnit = colWidth
                    val totalHeight = rowUnit * packedGrid.totalRows +
                        gridGap * (packedGrid.totalRows - 1).coerceAtLeast(0)

                    val colPx = with(density) { colWidth.toPx() }
                    val rowPx = with(density) { rowUnit.toPx() }
                    val gapPx = with(density) { gridGap.toPx() }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(totalHeight),
                    ) {
                        packedGrid.placements.forEach { placement ->
                            val type = placement.config.type
                            val size = placement.config.size
                            val isSelected = isEditMode && selectedWidgetType == type
                            val isDraggingThis = draggingWidgetType == type
                            val isSquare1x1 = size.rows == 1 && size.cols == 1
                            val isSearchPill = type == FolioWidgetType.GOOGLE_SEARCH && size.cols >= 2
                            val cardShape: Shape = when {
                                isSquare1x1 -> CircleShape
                                isSearchPill -> RoundedCornerShape(percent = 50)
                                else -> heroShape
                            }

                            key(type) {
                                val targetX = (colWidth + gridGap) * placement.col
                                val targetY = (rowUnit + gridGap) * placement.row
                                val targetW = colWidth * size.cols + gridGap * (size.cols - 1)
                                val targetH = rowUnit * size.rows + gridGap * (size.rows - 1)

                                val animX by animateDpAsState(
                                    targetValue = targetX,
                                    animationSpec = if (reducedMotion) snap() else FolioMotion.calmSpring(),
                                    label = "widget_x_${type.id}",
                                )
                                val animY by animateDpAsState(
                                    targetValue = targetY,
                                    animationSpec = if (reducedMotion) snap() else FolioMotion.calmSpring(),
                                    label = "widget_y_${type.id}",
                                )
                                val animW by animateDpAsState(
                                    targetValue = targetW,
                                    animationSpec = if (reducedMotion) snap() else FolioMotion.calmSpring(),
                                    label = "widget_w_${type.id}",
                                )
                                val animH by animateDpAsState(
                                    targetValue = targetH,
                                    animationSpec = if (reducedMotion) snap() else FolioMotion.calmSpring(),
                                    label = "widget_h_${type.id}",
                                )

                                val liftScale by animateFloatAsState(
                                    targetValue = if (isDraggingThis) 1.035f else 1f,
                                    animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                                    label = "widget_drag_lift_${type.id}",
                                )

                                Box(
                                    modifier = Modifier
                                        .zIndex(
                                            when {
                                                isDraggingThis -> 30f
                                                isSelected -> 10f
                                                else -> 0f
                                            }
                                        )
                                        .then(
                                            if (isDraggingThis) {
                                                Modifier.offset {
                                                    IntOffset(
                                                        (dragStartOriginPx.x + dragOffsetPx.x).roundToInt(),
                                                        (dragStartOriginPx.y + dragOffsetPx.y).roundToInt(),
                                                    )
                                                }
                                            } else {
                                                Modifier.offset(x = animX, y = animY)
                                            }
                                        )
                                        .size(width = animW, height = animH)
                                        .graphicsLayer {
                                            scaleX = liftScale
                                            scaleY = liftScale
                                        },
                                ) {
                                    // Actual widget content
                                    when (type) {
                                        FolioWidgetType.CALENDAR -> MonthlyCalendarWidgetCard(
                                            settings = settings,
                                            currentTimeMillis = currentTimeMillis,
                                            displayedYearMonth = displayedYearMonth,
                                            monthlyAgenda = monthlyAgenda,
                                            hasCalendarPermission = hasCalendarPermission,
                                            cardShape = cardShape,
                                            widgetSize = size,
                                            onSelectMonth = onSelectMonth,
                                            onOpenCalendar = onOpenCalendar,
                                            onOpenAgendaItem = onOpenAgendaItem,
                                            onRequestCalendarPermission = onRequestCalendarPermission,
                                            onLongPress = { enterEditMode(FolioWidgetType.CALENDAR) },
                                            modifier = Modifier.fillMaxSize(),
                                        )

                                        FolioWidgetType.CLOCK -> AnalogClockWidgetCard(
                                            settings = settings,
                                            currentTimeMillis = currentTimeMillis,
                                            alarmSnapshot = alarmSnapshot,
                                            cardShape = cardShape,
                                            widgetSize = size,
                                            onOpenClock = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenClock()
                                            },
                                            onLongPress = { enterEditMode(FolioWidgetType.CLOCK) },
                                            modifier = Modifier.fillMaxSize(),
                                        )

                                        FolioWidgetType.COMPASS -> DotMatrixCompassCard(
                                            isPageActive = isPageActive,
                                            cardShape = cardShape,
                                            widgetSize = size,
                                            onLongPress = { enterEditMode(FolioWidgetType.COMPASS) },
                                            modifier = Modifier.fillMaxSize(),
                                        )

                                        FolioWidgetType.GOOGLE_SEARCH -> GoogleSearchWidgetCard(
                                            cardShape = cardShape,
                                            widgetSize = size,
                                            onOpenGoogleSearch = onOpenGoogleSearch,
                                            onLongPress = { enterEditMode(FolioWidgetType.GOOGLE_SEARCH) },
                                            modifier = Modifier.fillMaxSize(),
                                        )

                                        FolioWidgetType.WEATHER -> WeatherHazeStripCard(
                                            weatherState = weatherState,
                                            currentTimeMillis = currentTimeMillis,
                                            cardShape = cardShape,
                                            widgetSize = size,
                                            onOpenWeather = onOpenWeather,
                                            onLongPress = { enterEditMode(FolioWidgetType.WEATHER) },
                                            modifier = Modifier.fillMaxSize(),
                                        )

                                        FolioWidgetType.TIMER -> FocusTimerWidgetCard(
                                            cardShape = cardShape,
                                            widgetSize = size,
                                            onLongPress = { enterEditMode(FolioWidgetType.TIMER) },
                                            modifier = Modifier.fillMaxSize(),
                                        )

                                        FolioWidgetType.NOTE -> CompactScratchpadWidgetCard(
                                            note = scratchpadNote,
                                            cardShape = cardShape,
                                            widgetSize = size,
                                            onEditNote = onEditScratchpad,
                                            onOpenKeep = onOpenKeep,
                                            onLongPress = { enterEditMode(FolioWidgetType.NOTE) },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }

                                    // Edit-mode interaction overlay: tap to select, drag to reposition
                                    if (isEditMode) {
                                        val widgetTitle = widgetLabelForType(type)
                                        val hideDesc = stringResource(R.string.widgets_edit_hide_cd, widgetTitle)
                                        val borderColor = if (isSelected) {
                                            palette.crimson
                                        } else {
                                            palette.inkTertiary.copy(alpha = 0.40f)
                                        }
                                        val borderWidth = if (isSelected) 1.8.dp else 1.dp

                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(cardShape)
                                                .border(borderWidth, borderColor, cardShape)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                ) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    selectedWidgetType = type
                                                }
                                                .pointerInput(type, colPx, rowPx, gapPx) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = {
                                                            val currentPlacement = latestPlacements.firstOrNull { it.config.type == type }
                                                                ?: return@detectDragGesturesAfterLongPress
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            selectedWidgetType = type
                                                            draggingWidgetType = type
                                                            dragStartOriginPx = Offset(
                                                                x = (colPx + gapPx) * currentPlacement.col,
                                                                y = (rowPx + gapPx) * currentPlacement.row,
                                                            )
                                                            dragOffsetPx = Offset.Zero
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            if (draggingWidgetType != type) return@detectDragGesturesAfterLongPress
                                                            dragOffsetPx += dragAmount
                                                            val liveSize = latestConfigs.firstOrNull { it.type == type }?.size ?: size
                                                            val wPx = colPx * liveSize.cols + gapPx * (liveSize.cols - 1)
                                                            val hPx = rowPx * liveSize.rows + gapPx * (liveSize.rows - 1)
                                                            val center = dragStartOriginPx + dragOffsetPx + Offset(wPx / 2f, hPx / 2f)

                                                            val targetConfigIndex = resolveDropConfigIndex(
                                                                draggedType = type,
                                                                dragCenterPx = center,
                                                                placements = latestPlacements,
                                                                configs = latestConfigs,
                                                                colPx = colPx,
                                                                rowPx = rowPx,
                                                                gapPx = gapPx,
                                                            )
                                                            val currentConfigIndex = latestConfigs.indexOfFirst { it.type == type }
                                                            if (targetConfigIndex != currentConfigIndex) {
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                onMoveWidgetToIndex(type, targetConfigIndex)
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            draggingWidgetType = null
                                                            dragOffsetPx = Offset.Zero
                                                        },
                                                        onDragCancel = {
                                                            draggingWidgetType = null
                                                            dragOffsetPx = Offset.Zero
                                                        },
                                                    )
                                                }
                                                .testTag("widget_edit_overlay_${type.id}"),
                                        ) {
                                            // Drag grip pill (top-left/top-center) + Hide button (top-right)
                                            if (!isSquare1x1) {
                                                Row(
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .padding(8.dp)
                                                        .clip(RoundedCornerShape(percent = 50))
                                                        .background(
                                                            if (isSelected) palette.crimson else palette.inkPrimary
                                                        )
                                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DragIndicator,
                                                        contentDescription = null,
                                                        tint = palette.canvas,
                                                        modifier = Modifier.size(11.dp),
                                                    )
                                                    Text(
                                                        text = size.label,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = GeometricSans,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 10.sp,
                                                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                                        ),
                                                        color = palette.canvas,
                                                    )
                                                }
                                            }

                                            // Hide / remove toggle with full 48dp touch target
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(48.dp)
                                                    .clickable {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onToggleWidgetEnabled(type)
                                                        if (selectedWidgetType == type) {
                                                            selectedWidgetType = latestPlacements
                                                                .firstOrNull { it.config.type != type }
                                                                ?.config
                                                                ?.type
                                                        }
                                                    }
                                                    .testTag("widget_edit_hide_${type.id}")
                                                    .semantics {
                                                        role = Role.Button
                                                        contentDescription = hideDesc
                                                    },
                                                contentAlignment = if (isSquare1x1) Alignment.Center else Alignment.TopEnd,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(if (isSquare1x1) 0.dp else 6.dp)
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(palette.inkPrimary)
                                                        .border(1.dp, palette.canvas, CircleShape),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = null,
                                                        tint = palette.canvas,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Grab handles & live snapped resize preview frame for the currently selected widget
                        val selectedPlacement = if (isEditMode && draggingWidgetType == null) {
                            packedGrid.placements.firstOrNull { it.config.type == selectedWidgetType }
                        } else {
                            null
                        }

                        if (selectedPlacement != null) {
                            val type = selectedPlacement.config.type
                            val size = selectedPlacement.config.size
                            val widgetTitle = widgetLabelForType(type)

                            val baseX = (colWidth + gridGap) * selectedPlacement.col
                            val baseY = (rowUnit + gridGap) * selectedPlacement.row
                            val baseW = colWidth * size.cols + gridGap * (size.cols - 1)
                            val baseH = rowUnit * size.rows + gridGap * (size.rows - 1)

                            val activePreview = if (resizingWidgetType == type) resizePreviewSize else null
                            if (activePreview != null) {
                                val previewW = colWidth * activePreview.cols + gridGap * (activePreview.cols - 1)
                                val previewH = rowUnit * activePreview.rows + gridGap * (activePreview.rows - 1)
                                val animPreviewW by animateDpAsState(
                                    targetValue = previewW,
                                    animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                                    label = "resize_preview_w",
                                )
                                val animPreviewH by animateDpAsState(
                                    targetValue = previewH,
                                    animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                                    label = "resize_preview_h",
                                )
                                val previewColor = palette.crimson
                                val previewShapeRadius = with(density) {
                                    if (activePreview.rows == 1 && activePreview.cols == 1) {
                                        (animPreviewW.toPx() / 2f)
                                    } else {
                                        FolioRadii.HeroCard.toPx()
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .zIndex(25f)
                                        .offset(x = baseX, y = baseY)
                                        .size(width = animPreviewW, height = animPreviewH),
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawRoundRect(
                                            color = previewColor.copy(alpha = 0.10f),
                                            cornerRadius = CornerRadius(previewShapeRadius, previewShapeRadius),
                                        )
                                        drawRoundRect(
                                            color = previewColor,
                                            cornerRadius = CornerRadius(previewShapeRadius, previewShapeRadius),
                                            style = Stroke(
                                                width = 2.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                                            ),
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 8.dp)
                                            .clip(RoundedCornerShape(percent = 50))
                                            .background(palette.crimson)
                                            .padding(horizontal = 10.dp, vertical = 3.dp)
                                            .testTag("widget_resize_preview_badge"),
                                    ) {
                                        Text(
                                            text = activePreview.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = GeometricSans,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                            ),
                                            color = androidx.compose.ui.graphics.Color.White,
                                        )
                                    }
                                }
                            }

                            val distinctCols = remember(type) { type.supportedSizes.map { it.cols }.distinct().size }
                            val distinctRows = remember(type) { type.supportedSizes.map { it.rows }.distinct().size }

                            val handleBaseX = if (resizingWidgetType == type) resizeStartOriginPx.x else with(density) { baseX.toPx() }
                            val handleBaseY = if (resizingWidgetType == type) resizeStartOriginPx.y else with(density) { baseY.toPx() }
                            val handleBaseW = if (resizingWidgetType == type) resizeStartSizePx.width else with(density) { baseW.toPx() }
                            val handleBaseH = if (resizingWidgetType == type) resizeStartSizePx.height else with(density) { baseH.toPx() }

                            val handleDeltaX = if (resizingWidgetType == type) resizeCurrentDeltaPx.x else 0f
                            val handleDeltaY = if (resizingWidgetType == type) resizeCurrentDeltaPx.y else 0f

                            // 1. Right-edge width grab handle (shown when widget has >1 width option)
                            if (distinctCols > 1) {
                                val widthDesc = stringResource(R.string.widgets_edit_handle_width_cd, widgetTitle)
                                GrabHandleNode(
                                    anchorXpx = handleBaseX + handleBaseW,
                                    anchorYpx = handleBaseY + handleBaseH / 2f,
                                    visualOffsetXpx = handleDeltaX,
                                    visualOffsetYpx = 0f,
                                    isCorner = false,
                                    isHorizontalBar = false,
                                    testTag = "widget_resize_width_handle_${type.id}",
                                    contentDescription = widthDesc,
                                    onDragStart = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        resizingWidgetType = type
                                        resizeStartOriginPx = Offset(with(density) { baseX.toPx() }, with(density) { baseY.toPx() })
                                        resizeStartSizePx = Size(with(density) { baseW.toPx() }, with(density) { baseH.toPx() })
                                        resizeCurrentDeltaPx = Offset.Zero
                                        resizePreviewSize = size
                                    },
                                    onDrag = { delta ->
                                        resizeCurrentDeltaPx = Offset(resizeCurrentDeltaPx.x + delta.x, 0f)
                                        val next = snapTargetWidgetSize(
                                            type = type,
                                            baseSize = size,
                                            baseWidthPx = resizeStartSizePx.width,
                                            baseHeightPx = resizeStartSizePx.height,
                                            deltaPx = resizeCurrentDeltaPx,
                                            colPx = colPx,
                                            rowPx = rowPx,
                                            gapPx = gapPx,
                                            axis = ResizeAxis.WIDTH,
                                        )
                                        if (next != resizePreviewSize) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            resizePreviewSize = next
                                        }
                                    },
                                    onDragEnd = {
                                        val finalSize = resizePreviewSize ?: size
                                        resizingWidgetType = null
                                        resizePreviewSize = null
                                        resizeCurrentDeltaPx = Offset.Zero
                                        if (finalSize != size) {
                                            onResizeWidget(type, finalSize)
                                        }
                                    },
                                )
                            }

                            // 2. Bottom-edge height grab handle (shown when widget has >1 height option)
                            if (distinctRows > 1) {
                                val heightDesc = stringResource(R.string.widgets_edit_handle_height_cd, widgetTitle)
                                GrabHandleNode(
                                    anchorXpx = handleBaseX + handleBaseW / 2f,
                                    anchorYpx = handleBaseY + handleBaseH,
                                    visualOffsetXpx = 0f,
                                    visualOffsetYpx = handleDeltaY,
                                    isCorner = false,
                                    isHorizontalBar = true,
                                    testTag = "widget_resize_height_handle_${type.id}",
                                    contentDescription = heightDesc,
                                    onDragStart = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        resizingWidgetType = type
                                        resizeStartOriginPx = Offset(with(density) { baseX.toPx() }, with(density) { baseY.toPx() })
                                        resizeStartSizePx = Size(with(density) { baseW.toPx() }, with(density) { baseH.toPx() })
                                        resizeCurrentDeltaPx = Offset.Zero
                                        resizePreviewSize = size
                                    },
                                    onDrag = { delta ->
                                        resizeCurrentDeltaPx = Offset(0f, resizeCurrentDeltaPx.y + delta.y)
                                        val next = snapTargetWidgetSize(
                                            type = type,
                                            baseSize = size,
                                            baseWidthPx = resizeStartSizePx.width,
                                            baseHeightPx = resizeStartSizePx.height,
                                            deltaPx = resizeCurrentDeltaPx,
                                            colPx = colPx,
                                            rowPx = rowPx,
                                            gapPx = gapPx,
                                            axis = ResizeAxis.HEIGHT,
                                        )
                                        if (next != resizePreviewSize) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            resizePreviewSize = next
                                        }
                                    },
                                    onDragEnd = {
                                        val finalSize = resizePreviewSize ?: size
                                        resizingWidgetType = null
                                        resizePreviewSize = null
                                        resizeCurrentDeltaPx = Offset.Zero
                                        if (finalSize != size) {
                                            onResizeWidget(type, finalSize)
                                        }
                                    },
                                )
                            }

                            // 3. Bottom-right corner circular grab handle (resizes across all rows x cols)
                            val cornerDesc = stringResource(R.string.widgets_edit_handle_corner_cd, widgetTitle)
                            GrabHandleNode(
                                anchorXpx = handleBaseX + handleBaseW,
                                anchorYpx = handleBaseY + handleBaseH,
                                visualOffsetXpx = handleDeltaX,
                                visualOffsetYpx = handleDeltaY,
                                isCorner = true,
                                isHorizontalBar = false,
                                testTag = "widget_resize_handle_${type.id}",
                                contentDescription = cornerDesc,
                                onDragStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    resizingWidgetType = type
                                    resizeStartOriginPx = Offset(with(density) { baseX.toPx() }, with(density) { baseY.toPx() })
                                    resizeStartSizePx = Size(with(density) { baseW.toPx() }, with(density) { baseH.toPx() })
                                    resizeCurrentDeltaPx = Offset.Zero
                                    resizePreviewSize = size
                                },
                                onDrag = { delta ->
                                    resizeCurrentDeltaPx += delta
                                    val next = snapTargetWidgetSize(
                                        type = type,
                                        baseSize = size,
                                        baseWidthPx = resizeStartSizePx.width,
                                        baseHeightPx = resizeStartSizePx.height,
                                        deltaPx = resizeCurrentDeltaPx,
                                        colPx = colPx,
                                        rowPx = rowPx,
                                        gapPx = gapPx,
                                        axis = ResizeAxis.BOTH,
                                    )
                                    if (next != resizePreviewSize) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        resizePreviewSize = next
                                    }
                                },
                                onDragEnd = {
                                    val finalSize = resizePreviewSize ?: size
                                    resizingWidgetType = null
                                    resizePreviewSize = null
                                    resizeCurrentDeltaPx = Offset.Zero
                                    if (finalSize != size) {
                                        onResizeWidget(type, finalSize)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // Hidden widgets restore strip shown only during Edit Mode when widgets are hidden
        if (isEditMode && hiddenWidgets.isNotEmpty()) {
            item(key = "widgets_hidden_tray") {
                AnimatedVisibility(
                    visible = hiddenWidgets.isNotEmpty(),
                    enter = fadeIn(if (reducedMotion) snap() else FolioMotion.fadeSpring()),
                    exit = fadeOut(if (reducedMotion) snap() else FolioMotion.fadeSpring()),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .testTag("widgets_hidden_tray"),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MicroLabel(text = stringResource(R.string.widgets_edit_hidden_label))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            hiddenWidgets.forEach { hidden ->
                                val title = widgetLabelForType(hidden.type)
                                val showDesc = stringResource(R.string.widgets_edit_show_cd, title)
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .widthIn(min = 48.dp)
                                        .clip(RoundedCornerShape(percent = 50))
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleWidgetEnabled(hidden.type)
                                            selectedWidgetType = hidden.type
                                        }
                                        .testTag("widget_edit_show_${hidden.type.id}")
                                        .semantics {
                                            role = Role.Button
                                            contentDescription = showDesc
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(percent = 50))
                                            .background(palette.surface)
                                            .border(1.dp, palette.seam, RoundedCornerShape(percent = 50))
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = palette.crimson,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = GeometricSans,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 12.sp,
                                            ),
                                            color = palette.inkPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GrabHandleNode(
    anchorXpx: Float,
    anchorYpx: Float,
    visualOffsetXpx: Float,
    visualOffsetYpx: Float,
    isCorner: Boolean,
    isHorizontalBar: Boolean,
    testTag: String,
    contentDescription: String,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val density = LocalDensity.current
    val hitSizePx = with(density) { 48.dp.toPx() }
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    // Keep pointerInput coordinates stationary at (anchorXpx, anchorYpx) during active drag so
    // drag deltas never oscillate, while offsetting the visual handle cleanly under the finger.
    Box(
        modifier = Modifier
            .zIndex(35f)
            .offset {
                IntOffset(
                    (anchorXpx - hitSizePx / 2f).roundToInt(),
                    (anchorYpx - hitSizePx / 2f).roundToInt(),
                )
            }
            .size(48.dp)
            .pointerInput(testTag) {
                detectDragGestures(
                    onDragStart = { latestOnDragStart() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        latestOnDrag(dragAmount)
                    },
                    onDragEnd = { latestOnDragEnd() },
                    onDragCancel = { latestOnDragEnd() },
                )
            }
            .testTag(testTag)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(visualOffsetXpx.roundToInt(), visualOffsetYpx.roundToInt()) }
                .then(
                    when {
                        isCorner -> Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(palette.crimson)
                            .border(2.dp, palette.canvas, CircleShape)
                        isHorizontalBar -> Modifier
                            .width(26.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(palette.inkPrimary)
                            .border(1.5.dp, palette.canvas, RoundedCornerShape(percent = 50))
                        else -> Modifier
                            .width(8.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(palette.inkPrimary)
                            .border(1.5.dp, palette.canvas, RoundedCornerShape(percent = 50))
                    }
                ),
        )
    }
}

private fun snapTargetWidgetSize(
    type: FolioWidgetType,
    baseSize: WidgetSize,
    baseWidthPx: Float,
    baseHeightPx: Float,
    deltaPx: Offset,
    colPx: Float,
    rowPx: Float,
    gapPx: Float,
    axis: ResizeAxis,
): WidgetSize {
    val desiredW = (baseWidthPx + deltaPx.x).coerceAtLeast(colPx * 0.5f)
    val desiredH = (baseHeightPx + deltaPx.y).coerceAtLeast(rowPx * 0.5f)

    val desiredCols = (((desiredW + gapPx) / (colPx + gapPx))).roundToInt().coerceIn(1, 4)
    val desiredRows = (((desiredH + gapPx) / (rowPx + gapPx))).roundToInt().coerceIn(1, 4)

    val candidates = when (axis) {
        ResizeAxis.WIDTH -> type.supportedSizes.filter { it.rows == baseSize.rows }
            .ifEmpty { type.supportedSizes }
        ResizeAxis.HEIGHT -> type.supportedSizes.filter { it.cols == baseSize.cols }
            .ifEmpty { type.supportedSizes }
        ResizeAxis.BOTH -> type.supportedSizes
    }

    return candidates.minByOrNull { candidate ->
        val candW = colPx * candidate.cols + gapPx * (candidate.cols - 1)
        val candH = rowPx * candidate.rows + gapPx * (candidate.rows - 1)
        when (axis) {
            ResizeAxis.WIDTH -> abs(candW - desiredW)
            ResizeAxis.HEIGHT -> abs(candH - desiredH)
            ResizeAxis.BOTH -> {
                val cellPenalty = abs(candidate.cols - desiredCols) * colPx + abs(candidate.rows - desiredRows) * rowPx
                val pxPenalty = abs(candW - desiredW) + abs(candH - desiredH)
                cellPenalty * 0.35f + pxPenalty
            }
        }
    } ?: baseSize
}

private fun resolveDropConfigIndex(
    draggedType: FolioWidgetType,
    dragCenterPx: Offset,
    placements: List<PackedWidgetPlacement>,
    configs: List<WidgetPlacementConfig>,
    colPx: Float,
    rowPx: Float,
    gapPx: Float,
): Int {
    val currentConfigIndex = configs.indexOfFirst { it.type == draggedType }
    if (currentConfigIndex == -1 || placements.size <= 1) return currentConfigIndex.coerceAtLeast(0)

    // 1. Check if the dragged center hovers directly inside another placement's footprint
    val hovered = placements.firstOrNull { p ->
        if (p.config.type == draggedType) return@firstOrNull false
        val left = (colPx + gapPx) * p.col
        val top = (rowPx + gapPx) * p.row
        val right = left + colPx * p.config.size.cols + gapPx * (p.config.size.cols - 1)
        val bottom = top + rowPx * p.config.size.rows + gapPx * (p.config.size.rows - 1)
        dragCenterPx.x in left..right && dragCenterPx.y in top..bottom
    }
    if (hovered != null) {
        return configs.indexOfFirst { it.type == hovered.config.type }.coerceAtLeast(0)
    }

    // 2. Otherwise pick the nearest placement by reading-order row/col center
    val nearest = placements
        .filter { it.config.type != draggedType }
        .minByOrNull { p ->
            val left = (colPx + gapPx) * p.col
            val top = (rowPx + gapPx) * p.row
            val w = colPx * p.config.size.cols + gapPx * (p.config.size.cols - 1)
            val h = rowPx * p.config.size.rows + gapPx * (p.config.size.rows - 1)
            val cx = left + w / 2f
            val cy = top + h / 2f
            val dx = dragCenterPx.x - cx
            val dy = dragCenterPx.y - cy
            dx * dx + dy * dy
        } ?: return currentConfigIndex

    return configs.indexOfFirst { it.type == nearest.config.type }.coerceAtLeast(0)
}

@Composable
private fun widgetLabelForType(type: FolioWidgetType): String = when (type) {
    FolioWidgetType.CALENDAR -> stringResource(R.string.widget_name_calendar)
    FolioWidgetType.CLOCK -> stringResource(R.string.widget_name_clock)
    FolioWidgetType.COMPASS -> stringResource(R.string.widget_name_compass)
    FolioWidgetType.GOOGLE_SEARCH -> stringResource(R.string.widget_name_google_search)
    FolioWidgetType.WEATHER -> stringResource(R.string.widget_name_weather)
    FolioWidgetType.TIMER -> stringResource(R.string.widget_name_timer)
    FolioWidgetType.NOTE -> stringResource(R.string.widget_name_note)
}

/**
 * Adaptive minimalist analog clock widget supporting 2x2, 1x2, 2x3, and 2x4 footprints.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnalogClockWidgetCard(
    settings: LauncherSettings,
    currentTimeMillis: Long,
    alarmSnapshot: AlarmSnapshot,
    cardShape: Shape,
    widgetSize: WidgetSize = FolioWidgetType.CLOCK.defaultSize,
    onOpenClock: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.975f else 1f,
        animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
        label = "analog_clock_press_scale",
    )

    val cal = remember(currentTimeMillis) {
        Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
    }
    val hour = cal.get(Calendar.HOUR)
    val minute = cal.get(Calendar.MINUTE)
    val alarmText = alarmSnapshot.formattedTime
    val digitalTime = remember(currentTimeMillis, settings.use24Hour) {
        val pattern = if (settings.use24Hour) "HH:mm" else "h:mm"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(currentTimeMillis))
    }
    val dateLine = remember(currentTimeMillis) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(currentTimeMillis))
    }

    val ringColor = palette.inkTertiary.copy(alpha = 0.28f)
    val tickColor = palette.inkSecondary.copy(alpha = 0.55f)
    val majorTickColor = palette.inkPrimary
    val handColor = palette.inkPrimary
    val accentColor = palette.crimson

    EditorialCard(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag("widget_clock_card")
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onOpenClock,
                onLongClick = onLongPress?.let { cb ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        cb()
                    }
                },
            )
            .semantics {
                role = Role.Button
                contentDescription = buildString {
                    append("Analog clock")
                    if (alarmText != null) append(", next alarm $alarmText")
                    append(". Tap to open clock app.")
                }
            },
        shape = cardShape,
        elevationLevel = ElevationLevel.L3_HERO,
        containerColor = palette.surface,
    ) {
        when {
            widgetSize.rows == 1 && widgetSize.cols <= 2 -> {
                // 1x2 compact horizontal clock strip with enlarged dial & no header
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    val dialSize = (maxHeight * 0.92f).coerceIn(52.dp, 86.dp)
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AnalogDialCanvas(
                            hour = hour,
                            minute = minute,
                            dialSize = dialSize,
                            ringColor = ringColor,
                            tickColor = tickColor,
                            majorTickColor = majorTickColor,
                            handColor = handColor,
                            accentColor = accentColor,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = digitalTime,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = EditorialSerif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    lineHeight = 24.sp,
                                    fontFeatureSettings = TABULAR_NUMERALS,
                                ),
                                color = palette.inkPrimary,
                                maxLines = 1,
                            )
                            if (alarmText != null) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = alarmText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = GeometricSans,
                                        fontSize = 10.5.sp,
                                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                    ),
                                    color = palette.crimson,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("widget_clock_alarm_label"),
                                )
                            }
                        }
                    }
                }
            }

            widgetSize.cols >= 3 -> {
                // 2x3 and 2x4 wide clock tile with enlarged dial & no header
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    val dialSize = (maxHeight * 0.90f).coerceIn(104.dp, 160.dp)
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        AnalogDialCanvas(
                            hour = hour,
                            minute = minute,
                            dialSize = dialSize,
                            ringColor = ringColor,
                            tickColor = tickColor,
                            majorTickColor = majorTickColor,
                            handColor = handColor,
                            accentColor = accentColor,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = digitalTime,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = EditorialSerif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 36.sp,
                                    lineHeight = 38.sp,
                                    fontFeatureSettings = TABULAR_NUMERALS,
                                ),
                                color = palette.inkPrimary,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = dateLine,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 13.sp,
                                ),
                                color = palette.inkSecondary,
                                maxLines = 1,
                            )
                            if (alarmText != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.testTag("widget_clock_alarm_label"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Alarm,
                                        contentDescription = null,
                                        tint = palette.crimson,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = alarmText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = GeometricSans,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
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
            }

            else -> {
                // 2x2 default square clock tile: large centered dial without header
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val reservedAlarmHeight = if (alarmText != null) 22.dp else 0.dp
                    val dialSize = (minOf(maxWidth, maxHeight - reservedAlarmHeight) * 0.94f)
                        .coerceAtLeast(88.dp)
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = if (alarmText != null) {
                            Arrangement.SpaceEvenly
                        } else {
                            Arrangement.Center
                        },
                    ) {
                        AnalogDialCanvas(
                            hour = hour,
                            minute = minute,
                            dialSize = dialSize,
                            ringColor = ringColor,
                            tickColor = tickColor,
                            majorTickColor = majorTickColor,
                            handColor = handColor,
                            accentColor = accentColor,
                        )
                        if (alarmText != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.testTag("widget_clock_alarm_label"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = palette.crimson,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = alarmText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = GeometricSans,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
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
        }
    }
}

@Composable
private fun AnalogDialCanvas(
    hour: Int,
    minute: Int,
    dialSize: Dp,
    ringColor: androidx.compose.ui.graphics.Color,
    tickColor: androidx.compose.ui.graphics.Color,
    majorTickColor: androidx.compose.ui.graphics.Color,
    handColor: androidx.compose.ui.graphics.Color,
    accentColor: androidx.compose.ui.graphics.Color,
) {
    Canvas(
        modifier = Modifier
            .size(dialSize)
            .testTag("widget_clock_dial_canvas")
            .semantics { contentDescription = "Analog clock face" },
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerRadius = size.minDimension * 0.47f

        drawCircle(
            color = ringColor,
            radius = outerRadius,
            center = Offset(cx, cy),
            style = Stroke(width = 1.2.dp.toPx()),
        )

        for (i in 0 until 12) {
            val angleRad = (i * 30.0) * (PI / 180.0) - (PI / 2.0)
            val isCardinal = i % 3 == 0
            val dotRadius = if (isCardinal) 2.1.dp.toPx() else 1.2.dp.toPx()
            val r = outerRadius - (outerRadius * 0.12f)
            drawCircle(
                color = if (isCardinal) majorTickColor else tickColor,
                radius = dotRadius,
                center = Offset(
                    x = cx + (r * cos(angleRad)).toFloat(),
                    y = cy + (r * sin(angleRad)).toFloat(),
                ),
            )
        }

        val hourAngle = (((hour + minute / 60.0) * 30.0) - 90.0) * (PI / 180.0)
        val hourLength = outerRadius * 0.50f
        drawLine(
            color = handColor,
            start = Offset(cx, cy),
            end = Offset(
                x = cx + (hourLength * cos(hourAngle)).toFloat(),
                y = cy + (hourLength * sin(hourAngle)).toFloat(),
            ),
            strokeWidth = 2.8.dp.toPx(),
            cap = StrokeCap.Round,
        )

        val minuteAngle = ((minute * 6.0) - 90.0) * (PI / 180.0)
        val minuteLength = outerRadius * 0.74f
        drawLine(
            color = handColor.copy(alpha = 0.88f),
            start = Offset(cx, cy),
            end = Offset(
                x = cx + (minuteLength * cos(minuteAngle)).toFloat(),
                y = cy + (minuteLength * sin(minuteAngle)).toFloat(),
            ),
            strokeWidth = 2.0.dp.toPx(),
            cap = StrokeCap.Round,
        )

        drawCircle(
            color = accentColor,
            radius = 2.8.dp.toPx(),
            center = Offset(cx, cy),
        )
    }
}

/**
 * Adaptive dot-matrix compass widget supporting 1x1 (circle), 1x2, 2x2, 2x3, and 2x4 footprints.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DotMatrixCompassCard(
    isPageActive: Boolean,
    cardShape: Shape,
    widgetSize: WidgetSize = FolioWidgetType.COMPASS.defaultSize,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()

    var rawAzimuthDeg by remember { mutableFloatStateOf(0f) }
    var continuousAzimuthDeg by remember { mutableFloatStateOf(0f) }
    var sensorAvailable by remember { mutableStateOf(true) }

    DisposableEffect(context, lifecycleOwner, isPageActive) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val rotationVector = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val hasSensor = rotationVector != null || (accelSensor != null && magnetSensor != null)
        sensorAvailable = hasSensor

        if (!hasSensor || sensorManager == null) {
            return@DisposableEffect onDispose {}
        }

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasMagnet = false
        var isRegistered = false

        fun updateFromRotationMatrix() {
            val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
            val (axisX, axisY) = when (rotation) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
            SensorManager.getOrientation(remappedMatrix, orientation)
            val degrees = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
            val prev = rawAzimuthDeg
            var delta = degrees - prev
            if (delta > 180f) delta -= 360f
            if (delta < -180f) delta += 360f
            rawAzimuthDeg = degrees
            continuousAzimuthDeg += delta
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        updateFromRotationMatrix()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, minOf(event.values.size, 3))
                        hasGravity = true
                        if (hasMagnet && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                            updateFromRotationMatrix()
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, minOf(event.values.size, 3))
                        hasMagnet = true
                        if (hasGravity && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                            updateFromRotationMatrix()
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (isRegistered || !isPageActive) return
            if (rotationVector != null) {
                sensorManager.registerListener(listener, rotationVector, SensorManager.SENSOR_DELAY_UI)
            } else {
                sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_UI)
            }
            isRegistered = true
        }

        fun unregister() {
            if (!isRegistered) return
            sensorManager.unregisterListener(listener)
            isRegistered = false
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> unregister()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        if (isPageActive && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }

        onDispose {
            unregister()
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    val animatedAzimuth by animateFloatAsState(
        targetValue = continuousAzimuthDeg,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.85f, stiffness = 120f),
        label = "compass_azimuth_spring",
    )

    val headingDegrees = ((rawAzimuthDeg.roundToInt() % 360) + 360) % 360
    val cardinalIndex = ((headingDegrees + 22) / 45) % 8
    val cardinal = remember(cardinalIndex) {
        arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[cardinalIndex]
    }
    val cardinalFullName = remember(cardinalIndex) {
        arrayOf("North", "Northeast", "East", "Southeast", "South", "Southwest", "West", "Northwest")[cardinalIndex]
    }

    val dotColor = palette.inkSecondary.copy(alpha = 0.42f)
    val cardinalDotColor = palette.inkPrimary
    val northColor = palette.crimson
    val centerRingColor = palette.inkTertiary.copy(alpha = 0.30f)

    val readoutSize = when {
        widgetSize.rows == 1 && widgetSize.cols == 1 -> 10.5.sp
        widgetSize.rows == 1 -> 16.sp
        widgetSize.cols >= 3 -> 28.sp
        else -> 18.sp
    }

    val interaction = remember { MutableInteractionSource() }
    val longPressMod = if (onLongPress != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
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
            .then(longPressMod)
            .testTag("widget_compass_card"),
        shape = cardShape,
        elevationLevel = ElevationLevel.L3_HERO,
        containerColor = palette.surface,
    ) {
        when {
            widgetSize.rows == 1 && widgetSize.cols == 1 -> {
                // 1x1 circular compass badge (height == width, CircleShape)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        DotMatrixCompassDialCanvas(
                            dialSize = 36.dp,
                            animatedAzimuth = animatedAzimuth,
                            sensorAvailable = sensorAvailable,
                            headingDegrees = headingDegrees,
                            cardinal = cardinal,
                            dotColor = dotColor,
                            cardinalDotColor = cardinalDotColor,
                            northColor = northColor,
                            centerRingColor = centerRingColor,
                        )
                        CompassReadoutText(
                            sensorAvailable = sensorAvailable,
                            headingDegrees = headingDegrees,
                            cardinal = cardinal,
                            fontSize = readoutSize,
                        )
                    }
                }
            }

            widgetSize.rows == 1 && widgetSize.cols <= 2 -> {
                // 1x2 compact horizontal compass strip
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DotMatrixCompassDialCanvas(
                        dialSize = 46.dp,
                        animatedAzimuth = animatedAzimuth,
                        sensorAvailable = sensorAvailable,
                        headingDegrees = headingDegrees,
                        cardinal = cardinal,
                        dotColor = dotColor,
                        cardinalDotColor = cardinalDotColor,
                        northColor = northColor,
                        centerRingColor = centerRingColor,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        MicroLabel(text = "CMP")
                        CompassReadoutText(
                            sensorAvailable = sensorAvailable,
                            headingDegrees = headingDegrees,
                            cardinal = cardinal,
                            fontSize = readoutSize,
                        )
                    }
                }
            }

            widgetSize.cols >= 3 -> {
                // 2x3 and 2x4 wide compass tile
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    DotMatrixCompassDialCanvas(
                        dialSize = 94.dp,
                        animatedAzimuth = animatedAzimuth,
                        sensorAvailable = sensorAvailable,
                        headingDegrees = headingDegrees,
                        cardinal = cardinal,
                        dotColor = dotColor,
                        cardinalDotColor = cardinalDotColor,
                        northColor = northColor,
                        centerRingColor = centerRingColor,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MicroLabel(text = stringResource(R.string.widgets_compass_label))
                        CompassReadoutText(
                            sensorAvailable = sensorAvailable,
                            headingDegrees = headingDegrees,
                            cardinal = cardinal,
                            fontSize = readoutSize,
                        )
                        if (sensorAvailable) {
                            Text(
                                text = cardinalFullName,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 12.5.sp,
                                ),
                                color = palette.inkSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            else -> {
                // 2x2 default square compass tile
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    MicroLabel(text = stringResource(R.string.widgets_compass_label))
                    DotMatrixCompassDialCanvas(
                        dialSize = 74.dp,
                        animatedAzimuth = animatedAzimuth,
                        sensorAvailable = sensorAvailable,
                        headingDegrees = headingDegrees,
                        cardinal = cardinal,
                        dotColor = dotColor,
                        cardinalDotColor = cardinalDotColor,
                        northColor = northColor,
                        centerRingColor = centerRingColor,
                    )
                    CompassReadoutText(
                        sensorAvailable = sensorAvailable,
                        headingDegrees = headingDegrees,
                        cardinal = cardinal,
                        fontSize = readoutSize,
                    )
                }
            }
        }
    }
}

@Composable
private fun DotMatrixCompassDialCanvas(
    dialSize: Dp,
    animatedAzimuth: Float,
    sensorAvailable: Boolean,
    headingDegrees: Int,
    cardinal: String,
    dotColor: androidx.compose.ui.graphics.Color,
    cardinalDotColor: androidx.compose.ui.graphics.Color,
    northColor: androidx.compose.ui.graphics.Color,
    centerRingColor: androidx.compose.ui.graphics.Color,
) {
    Canvas(
        modifier = Modifier
            .size(dialSize)
            .semantics {
                contentDescription = if (sensorAvailable) {
                    "Compass heading $headingDegrees degrees $cardinal"
                } else {
                    "Compass sensor unavailable"
                }
            },
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerRadius = size.minDimension * 0.42f
        val innerRadius = size.minDimension * 0.27f
        val rotationRad = -animatedAzimuth * (PI / 180.0)
        val scaleFactor = (size.minDimension / 86.dp.toPx()).coerceIn(0.45f, 1.25f)

        for (i in 0 until 24) {
            val angleRad = (i * 15.0) * (PI / 180.0) - (PI / 2.0) + rotationRad
            val isNorth = i == 0
            val isCardinal = i % 6 == 0
            drawCircle(
                color = when {
                    isNorth -> northColor
                    isCardinal -> cardinalDotColor
                    else -> dotColor
                },
                radius = when {
                    isNorth -> (3.2f * scaleFactor).dp.toPx()
                    isCardinal -> (2.0f * scaleFactor).dp.toPx()
                    else -> (1.2f * scaleFactor).dp.toPx()
                },
                center = Offset(
                    x = cx + (outerRadius * cos(angleRad)).toFloat(),
                    y = cy + (outerRadius * sin(angleRad)).toFloat(),
                ),
            )
        }

        for (i in 0 until 12) {
            val angleRad = (i * 30.0) * (PI / 180.0) - (PI / 2.0)
            drawCircle(
                color = centerRingColor,
                radius = (0.95f * scaleFactor).dp.toPx(),
                center = Offset(
                    x = cx + (innerRadius * cos(angleRad)).toFloat(),
                    y = cy + (innerRadius * sin(angleRad)).toFloat(),
                ),
            )
        }

        drawLine(
            color = cardinalDotColor.copy(alpha = 0.72f),
            start = Offset(cx, cy - outerRadius - (4.5f * scaleFactor).dp.toPx()),
            end = Offset(cx, cy - outerRadius - (1.0f * scaleFactor).dp.toPx()),
            strokeWidth = (1.4f * scaleFactor).dp.toPx(),
            cap = StrokeCap.Round,
        )

        val northAngle = -(PI / 2.0) + rotationRad
        val nx = cx + ((innerRadius * 0.92f) * cos(northAngle)).toFloat()
        val ny = cy + ((innerRadius * 0.92f) * sin(northAngle)).toFloat()
        val sx = cx - ((innerRadius * 0.48f) * cos(northAngle)).toFloat()
        val sy = cy - ((innerRadius * 0.48f) * sin(northAngle)).toFloat()

        drawLine(
            color = centerRingColor,
            start = Offset(cx, cy),
            end = Offset(sx, sy),
            strokeWidth = (1.4f * scaleFactor).dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = northColor,
            start = Offset(cx, cy),
            end = Offset(nx, ny),
            strokeWidth = (1.9f * scaleFactor).dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = cardinalDotColor,
            radius = (2.1f * scaleFactor).dp.toPx(),
            center = Offset(cx, cy),
        )
    }
}

@Composable
private fun CompassReadoutText(
    sensorAvailable: Boolean,
    headingDegrees: Int,
    cardinal: String,
    fontSize: androidx.compose.ui.unit.TextUnit,
) {
    val palette = FolioThemeTokens.palette
    if (sensorAvailable) {
        val readout = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    fontFamily = EditorialSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = fontSize,
                    color = palette.inkPrimary,
                    fontFeatureSettings = TABULAR_NUMERALS,
                )
            ) {
                append(headingDegrees.toString())
            }
            withStyle(
                SpanStyle(
                    fontFamily = EditorialSerif,
                    fontWeight = FontWeight.Normal,
                    fontSize = fontSize * 0.78f,
                    color = palette.inkSecondary,
                    baselineShift = BaselineShift(0.10f),
                )
            ) {
                append("°")
            }
            withStyle(
                SpanStyle(
                    fontFamily = EditorialSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = fontSize * 0.84f,
                    color = palette.crimson,
                )
            ) {
                append(" $cardinal")
            }
        }
        Text(
            text = readout,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("widget_compass_readout"),
        )
    } else {
        Text(
            text = stringResource(R.string.widgets_compass_unavailable),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = GeometricSans,
                fontSize = 11.sp,
            ),
            color = palette.inkTertiary,
            maxLines = 1,
        )
    }
}
