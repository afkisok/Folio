package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AgendaItem
import com.example.data.FolioWidgetType
import com.example.data.LauncherSettings
import com.example.data.WidgetSize
import com.example.data.dayKeyForAgendaItem
import com.example.data.deduplicateAgendaItems
import com.example.ui.theme.EditorialSerif
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.INTER_OPENTYPE_TABULAR
import com.example.ui.theme.TABULAR_NUMERALS
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Adaptive monthly calendar widget backed by deduplicated CalendarContract.Instances events.
 * Supports 4x4, 4x3, 4x2, and 2x2 sizes on the 4-column Widgets grid.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MonthlyCalendarWidgetCard(
    settings: LauncherSettings,
    currentTimeMillis: Long,
    displayedYearMonth: Pair<Int, Int>,
    monthlyAgenda: List<AgendaItem>,
    hasCalendarPermission: Boolean,
    cardShape: Shape,
    widgetSize: WidgetSize = FolioWidgetType.CALENDAR.defaultSize,
    onSelectMonth: (year: Int, monthZeroIndexed: Int) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenAgendaItem: (AgendaItem) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()

    val (displayYear, displayMonth) = displayedYearMonth
    val todayCal = remember(currentTimeMillis) {
        Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
    }
    val todayYear = todayCal.get(Calendar.YEAR)
    val todayMonth = todayCal.get(Calendar.MONTH)
    val todayDayOfMonth = todayCal.get(Calendar.DAY_OF_MONTH)
    val isCurrentMonth = displayYear == todayYear && displayMonth == todayMonth

    val dedupedEvents = remember(monthlyAgenda) {
        deduplicateAgendaItems(monthlyAgenda)
    }

    val eventsByDay = remember(dedupedEvents, displayYear, displayMonth) {
        val map = mutableMapOf<Int, MutableList<AgendaItem>>()
        val helperCal = Calendar.getInstance()
        dedupedEvents.forEach { item ->
            val (itemYear, itemDayOfYear) = dayKeyForAgendaItem(item)
            helperCal.clear()
            helperCal.set(Calendar.YEAR, itemYear)
            helperCal.set(Calendar.DAY_OF_YEAR, itemDayOfYear)
            if (helperCal.get(Calendar.YEAR) == displayYear && helperCal.get(Calendar.MONTH) == displayMonth) {
                val dom = helperCal.get(Calendar.DAY_OF_MONTH)
                map.getOrPut(dom) { mutableListOf() }.add(item)
            }
        }
        map
    }

    val monthCal = remember(displayYear, displayMonth) {
        Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val daysInMonth = remember(monthCal) { monthCal.getActualMaximum(Calendar.DAY_OF_MONTH) }
    val firstDayOfWeek = remember(monthCal) { monthCal.firstDayOfWeek }
    val leadingBlanks = remember(monthCal, firstDayOfWeek) {
        val startDow = monthCal.get(Calendar.DAY_OF_WEEK)
        (startDow - firstDayOfWeek + 7) % 7
    }
    val weekDayLabels = remember(firstDayOfWeek) {
        val symbols = arrayOf("", "S", "M", "T", "W", "T", "F", "S")
        List(7) { offset ->
            val dow = ((firstDayOfWeek - 1 + offset) % 7) + 1
            symbols[dow]
        }
    }
    val monthTitle = remember(displayYear, displayMonth, widgetSize) {
        val pattern = when {
            widgetSize.cols <= 2 -> "MMM"
            widgetSize.cols == 3 -> "MMM yyyy"
            else -> "MMMM yyyy"
        }
        SimpleDateFormat(pattern, Locale.getDefault()).format(monthCal.time)
    }

    var selectedDay by remember(displayYear, displayMonth) {
        mutableIntStateOf(
            when {
                isCurrentMonth && !eventsByDay[todayDayOfMonth].isNullOrEmpty() -> todayDayOfMonth
                isCurrentMonth -> eventsByDay.keys.filter { it >= todayDayOfMonth }.minOrNull() ?: todayDayOfMonth
                else -> eventsByDay.keys.minOrNull() ?: 1
            }
        )
    }
    var userHasPickedDay by remember(displayYear, displayMonth) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    LaunchedEffect(eventsByDay, displayYear, displayMonth) {
        if (!userHasPickedDay) {
            selectedDay = when {
                isCurrentMonth && !eventsByDay[todayDayOfMonth].isNullOrEmpty() -> todayDayOfMonth
                isCurrentMonth -> eventsByDay.keys.filter { it >= todayDayOfMonth }.minOrNull() ?: todayDayOfMonth
                else -> eventsByDay.keys.minOrNull() ?: 1
            }
        } else if (selectedDay > daysInMonth) {
            selectedDay = daysInMonth
        }
    }

    val totalCells = leadingBlanks + daysInMonth
    val weekCount = ((totalCells + 6) / 7).coerceIn(4, 6)
    val timePattern = if (settings.use24Hour) "HH:mm" else "h:mm a"

    val longPressMod = if (onLongPress != null) {
        val interaction = remember { MutableInteractionSource() }
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (hasCalendarPermission) onOpenCalendar() else onRequestCalendarPermission()
            },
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
            .testTag("widget_calendar_card"),
        shape = cardShape,
        elevationLevel = ElevationLevel.L3_HERO,
        containerColor = palette.surface,
    ) {
        if (widgetSize.rows <= 2 && widgetSize.cols <= 2) {
            // 2x2 editorial Day Glance tile
            val todayName = remember(currentTimeMillis) {
                SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(currentTimeMillis))
            }
            val monthShort = remember(currentTimeMillis) {
                SimpleDateFormat("MMMM", Locale.getDefault()).format(Date(currentTimeMillis)).uppercase(Locale.getDefault())
            }
            val nextTodayEvent = eventsByDay[todayDayOfMonth]?.firstOrNull()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MicroLabel(text = monthShort)
                    if (!eventsByDay[todayDayOfMonth].isNullOrEmpty()) {
                        CrimsonPeriodDot(size = 5.dp)
                    }
                }

                Column {
                    Text(
                        text = todayDayOfMonth.toString(),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = EditorialSerif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            lineHeight = 38.sp,
                            fontFeatureSettings = TABULAR_NUMERALS,
                        ),
                        color = palette.inkPrimary,
                    )
                    Text(
                        text = todayName,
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

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EditorialDivider()
                    if (!hasCalendarPermission) {
                        Text(
                            text = stringResource(R.string.widgets_calendar_permission_action),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = GeometricSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                            ),
                            color = palette.crimson,
                            maxLines = 1,
                        )
                    } else if (nextTodayEvent != null) {
                        val timeStr = if (nextTodayEvent.isAllDay) {
                            "All day"
                        } else {
                            SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(nextTodayEvent.startMillis))
                        }
                        Text(
                            text = "$timeStr · ${nextTodayEvent.title}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = GeometricSans,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                            ),
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("widget_calendar_2x2_event"),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.widgets_calendar_day_empty),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = GeometricSans,
                                fontSize = 11.sp,
                            ),
                            color = palette.inkTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            return@EditorialCard
        }

        // 4x2 compact week strip + agenda
        if (widgetSize.rows <= 2 && widgetSize.cols >= 3) {
            val selectedSafe = selectedDay.coerceIn(1, daysInMonth)
            val activeWeek = ((leadingBlanks + selectedSafe - 1) / 7).coerceIn(0, weekCount - 1)
            val dayEvents = eventsByDay[selectedSafe].orEmpty()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = EditorialSerif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                        ),
                        color = palette.inkPrimary,
                        maxLines = 1,
                    )
                    if (dayEvents.isNotEmpty()) {
                        val first = dayEvents.first()
                        val timeStr = if (first.isAllDay) {
                            "All day"
                        } else {
                            SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(first.startMillis))
                        }
                        Text(
                            text = "$timeStr · ${first.title}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = GeometricSans,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                            ),
                            color = palette.crimson,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("widget_calendar_grid"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = activeWeek * 7 + col
                        val day = cellIndex - leadingBlanks + 1
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = weekDayLabels[col],
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = palette.inkTertiary,
                            )
                            if (day in 1..daysInMonth) {
                                val isToday = isCurrentMonth && day == todayDayOfMonth
                                val isSelected = day == selectedSafe
                                val hasEvents = !eventsByDay[day].isNullOrEmpty()
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isToday && isSelected -> palette.inkPrimary
                                                isToday -> palette.inkPrimary.copy(alpha = 0.14f)
                                                else -> androidx.compose.ui.graphics.Color.Transparent
                                            }
                                        )
                                        .then(
                                            if (isSelected && !isToday) {
                                                Modifier.border(1.dp, palette.inkPrimary.copy(alpha = 0.65f), CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .combinedClickable(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                userHasPickedDay = true
                                                selectedDay = day
                                            },
                                            onLongClick = onLongPress?.let { cb ->
                                                {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    cb()
                                                }
                                            },
                                        )
                                        .testTag("calendar_day_$day"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = day.toString(),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = GeometricSans,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                        ),
                                        color = if (isToday && isSelected) palette.canvas else palette.inkPrimary,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(3.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (hasEvents) palette.crimson else androidx.compose.ui.graphics.Color.Transparent
                                        ),
                                )
                            } else {
                                Spacer(modifier = Modifier.height(35.dp))
                            }
                        }
                    }
                }
            }
            return@EditorialCard
        }

        // 4x3 and 4x4 full monthly calendar layout
        val isNarrow = widgetSize.cols <= 2
        val horizontalGridPad = if (isNarrow) 8.dp else 12.dp
        val maxEventsToShow = if (isNarrow || widgetSize.cols == 3 || widgetSize.rows <= 3 || weekCount >= 6) 1 else 2

        Column(modifier = Modifier.fillMaxSize()) {
            // Header: serif month name + prev/next month controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (isNarrow) 12.dp else 20.dp, end = 4.dp, top = 6.dp, bottom = 0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .combinedClickable(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (hasCalendarPermission) onOpenCalendar() else onRequestCalendarPermission()
                            },
                            onLongClick = onLongPress?.let { cb ->
                                {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    cb()
                                }
                            },
                        )
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = EditorialSerif,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isNarrow) 16.sp else 19.sp,
                            lineHeight = if (isNarrow) 20.sp else 23.sp,
                            letterSpacing = (-0.3).sp,
                        ),
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val prevDesc = stringResource(R.string.widgets_calendar_prev_month)
                val nextDesc = stringResource(R.string.widgets_calendar_next_month)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val prevCal = Calendar.getInstance().apply {
                                clear()
                                set(Calendar.YEAR, displayYear)
                                set(Calendar.MONTH, displayMonth)
                                set(Calendar.DAY_OF_MONTH, 1)
                                add(Calendar.MONTH, -1)
                            }
                            onSelectMonth(prevCal.get(Calendar.YEAR), prevCal.get(Calendar.MONTH))
                        }
                        .testTag("widget_calendar_prev_month")
                        .semantics {
                            role = Role.Button
                            contentDescription = prevDesc
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val nextCal = Calendar.getInstance().apply {
                                clear()
                                set(Calendar.YEAR, displayYear)
                                set(Calendar.MONTH, displayMonth)
                                set(Calendar.DAY_OF_MONTH, 1)
                                add(Calendar.MONTH, 1)
                            }
                            onSelectMonth(nextCal.get(Calendar.YEAR), nextCal.get(Calendar.MONTH))
                        }
                        .testTag("widget_calendar_next_month")
                        .semantics {
                            role = Role.Button
                            contentDescription = nextDesc
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Weekday labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalGridPad, vertical = 1.dp),
            ) {
                weekDayLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = GeometricSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (isNarrow) 9.sp else 10.sp,
                            letterSpacing = if (isNarrow) 0.2.sp else 0.6.sp,
                        ),
                        color = palette.inkTertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Monthly grid (weighted vertically so 5- or 6-week months never clip the selected strip)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = horizontalGridPad)
                    .testTag("widget_calendar_grid"),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                for (week in 0 until weekCount) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (col in 0 until 7) {
                            val cellIndex = week * 7 + col
                            val day = cellIndex - leadingBlanks + 1
                            if (day in 1..daysInMonth) {
                                val isToday = isCurrentMonth && day == todayDayOfMonth
                                val isSelected = day == selectedDay
                                val dayEvents = eventsByDay[day].orEmpty()
                                val hasEvents = dayEvents.isNotEmpty()
                                val dotCount = dayEvents.size.coerceAtMost(if (isNarrow) 1 else 3)
                                val circleSize = if (isNarrow) 20.dp else 28.dp

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(8.dp))
                                        .combinedClickable(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                userHasPickedDay = true
                                                selectedDay = day
                                            },
                                            onLongClick = onLongPress?.let { cb ->
                                                {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    cb()
                                                }
                                            },
                                        )
                                        .testTag("calendar_day_$day")
                                        .semantics {
                                            role = Role.Button
                                            contentDescription = "$monthTitle $day" +
                                                if (hasEvents) ", ${dayEvents.size} event${if (dayEvents.size > 1) "s" else ""}" else ""
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val badgeMod = when {
                                        isToday -> Modifier
                                            .size(circleSize)
                                            .clip(CircleShape)
                                            .background(if (isSelected) palette.inkPrimary else palette.inkPrimary.copy(alpha = 0.14f))
                                        isSelected -> Modifier
                                            .size(circleSize)
                                            .clip(CircleShape)
                                            .border(1.dp, palette.inkPrimary.copy(alpha = 0.65f), CircleShape)
                                        else -> Modifier.size(circleSize)
                                    }
                                    Box(
                                        modifier = badgeMod,
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = day.toString(),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = GeometricSans,
                                                fontSize = if (isNarrow) 10.sp else 11.5.sp,
                                                fontWeight = when {
                                                    isToday || isSelected -> FontWeight.Bold
                                                    hasEvents -> FontWeight.SemiBold
                                                    else -> FontWeight.Normal
                                                },
                                                fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                            ),
                                            color = when {
                                                isToday && isSelected -> palette.canvas
                                                isToday -> palette.inkPrimary
                                                isSelected -> palette.inkPrimary
                                                hasEvents -> palette.inkPrimary
                                                else -> palette.inkSecondary
                                            },
                                        )
                                    }

                                    if (hasEvents) {
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 1.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            repeat(dotCount) { i ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(if (isNarrow) 2.5.dp else 3.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (i == 0) palette.crimson
                                                            else palette.inkSecondary.copy(alpha = 0.65f)
                                                        ),
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            EditorialDivider(
                startPadding = if (isNarrow) 12.dp else 18.dp,
                endPadding = if (isNarrow) 12.dp else 18.dp,
            )

            // Compact selected-day event strip
            if (!hasCalendarPermission) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isNarrow) 12.dp else 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.widgets_calendar_permission_title),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = GeometricSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                        ),
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    EditorialPillButton(
                        text = stringResource(R.string.widgets_calendar_permission_action),
                        filled = false,
                        testTag = "widget_calendar_allow_button",
                        onClick = onRequestCalendarPermission,
                    )
                }
            } else {
                val selectedCal = remember(displayYear, displayMonth, selectedDay) {
                    Calendar.getInstance().apply {
                        clear()
                        set(Calendar.YEAR, displayYear)
                        set(Calendar.MONTH, displayMonth)
                        set(Calendar.DAY_OF_MONTH, selectedDay.coerceIn(1, daysInMonth))
                    }
                }
                val selectedDateLabel = remember(selectedCal, isCurrentMonth, selectedDay, todayDayOfMonth) {
                    if (isCurrentMonth && selectedDay == todayDayOfMonth) {
                        "Today"
                    } else {
                        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(selectedCal.time)
                    }
                }
                val dayEvents = eventsByDay[selectedDay].orEmpty()

                AnimatedContent(
                    targetState = Triple(displayYear, displayMonth, selectedDay) to dayEvents,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn(FolioMotion.fadeSpring()) togetherWith fadeOut(FolioMotion.fadeSpring())
                        }
                    },
                    label = "calendar_day_strip",
                ) { (_, events) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isNarrow) 12.dp else 18.dp, vertical = 8.dp)
                            .testTag("widget_calendar_selected_strip"),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MicroLabel(text = selectedDateLabel.uppercase(Locale.getDefault()))
                            if (events.size > maxEventsToShow) {
                                Text(
                                    text = "+${events.size - maxEventsToShow} more",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = GeometricSans,
                                        fontSize = 10.sp,
                                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                    ),
                                    color = palette.inkTertiary,
                                )
                            }
                        }

                        if (events.isEmpty()) {
                            Text(
                                text = stringResource(R.string.widgets_calendar_day_empty),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 11.5.sp,
                                ),
                                color = palette.inkTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            events.take(maxEventsToShow).forEachIndexed { idx, item ->
                                val timeStr = if (item.isAllDay) {
                                    "All day"
                                } else {
                                    SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(item.startMillis))
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .combinedClickable(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenAgendaItem(item)
                                            },
                                            onLongClick = onLongPress?.let { cb ->
                                                {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    cb()
                                                }
                                            },
                                        )
                                        .padding(vertical = 2.dp)
                                        .testTag("widget_calendar_event_$idx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(palette.crimson),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    if (!isNarrow) {
                                        Text(
                                            text = timeStr,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = GeometricSans,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp,
                                                fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                            ),
                                            color = palette.inkSecondary,
                                            modifier = Modifier.width(56.dp),
                                            maxLines = 1,
                                        )
                                    }
                                    Text(
                                        text = if (isNarrow) "$timeStr · ${item.title}" else item.title,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = GeometricSans,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp,
                                        ),
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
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

