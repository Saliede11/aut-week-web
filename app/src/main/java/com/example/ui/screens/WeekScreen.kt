package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.domain.AppState
import com.example.domain.BookKind
import com.example.domain.EventType
import com.example.domain.PersianCalendar
import com.example.domain.ScheduleEngine
import com.example.domain.ScheduleEvent
import com.example.ui.UiControlState
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.SyncStatusStrip
import com.example.ui.components.WeekSegmentedSwitch
import com.example.ui.components.bookColorsFor
import com.example.ui.components.eventColorsFor
import com.example.ui.theme.LocalAutColors
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

@Composable
fun WeekScreen(
    state: AppState,
    ui: UiControlState,
    onOpenConnectionGuide: () -> Unit,
    onRelogin: () -> Unit,
    onSelectWeek: (Int) -> Unit,
    onToggleType: (EventType) -> Unit,
    onGoToDay: (Int) -> Unit,
    onEventClick: (ScheduleEvent) -> Unit,
    onDayDeadlinesClick: (Int) -> Unit
) {
    val colors = LocalAutColors.current
    val today = LocalDate.now()
    val weekWin = PersianCalendar.weekInfo(state.week, today)
    val allEvents = ScheduleEngine.collect(state, today)
    val shownEvents = allEvents.filter { ui.visibleTypes[it.type] != false }
    val deadlines = ScheduleEngine.deadlines(state, today)
    val nBooks = deadlines.sumOf { it.size }
    val lmsWeek = ScheduleEngine.lmsWeek(state, today)

    val counts = EventType.entries.associateWith { type ->
        if (type == EventType.BOOK) nBooks else allEvents.count { it.type == type }
    }
    val chipsToShow = EventType.entries.filter { type ->
        (type != EventType.BOOK || state.lib.connected) &&
            (type !in listOf(EventType.ASG, EventType.QUIZ, EventType.EXAM) || state.lms.connected) &&
            (type != EventType.CLASS || (counts[EventType.CLASS] ?: 0) > 0)
    }

    var h0 = 7
    var h1 = 23
    allEvents.forEach { ev ->
        h0 = min(h0, floor(ev.start / 60.0).toInt())
        h1 = max(h1, ceil(ev.end / 60.0).toInt())
    }
    val hourHeight = 42.dp
    val totalHeight = hourHeight * (h1 - h0)
    val axisWidth = 34.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.connected) {
            SyncStatusStrip(
                lastSync = state.lastSync,
                busy = ui.foodBusy,
                needLogin = ui.foodNeedLogin,
                progressText = ui.foodProgress,
                noteText = ui.foodNote,
                onRelogin = onRelogin
            )
        }

        WeekSegmentedSwitch(selectedWeek = state.week, onSelectWeek = onSelectWeek)

        CategoryFilterRow(
            typesToShow = chipsToShow,
            counts = counts,
            visible = ui.visibleTypes,
            onToggle = onToggleType
        )

        if (!state.connected && !state.lms.connected && !state.lib.connected) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "هنوز به سامانه‌های دانشگاه متصل نشده‌اید",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink
                    )
                    Text(
                        text = "برای آوردن خودکار برنامه غذا، استخر، درس‌ها و کتابخانه، راهنمای گام‌به‌گام اتصال را باز کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                    Button(
                        onClick = onOpenConnectionGuide,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("week_open_guide_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentInk
                        )
                    ) {
                        Text("شروع اتصال گام‌به‌گام", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else if (state.imports.isEmpty() && state.connected) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "هنوز چیزی از سایت خوانده نشده است. دکمه به‌روزرسانی بالای صفحه را بزنید.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                // Header row
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.width(axisWidth))
                    for (d in 0 until 7) {
                        val isToday = d == weekWin.todayIndex
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onGoToDay(d) }
                                .padding(top = 6.dp, bottom = 5.dp)
                                .testTag("week_day_header_$d"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = PersianCalendar.DAYS_SHORT[d],
                                fontSize = 10.5.sp,
                                color = if (isToday) colors.accent else colors.muted,
                                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isToday) colors.accent else Color.Transparent)
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = PersianCalendar.pfDayNum(weekWin.days[d]),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isToday) colors.accentInk else colors.ink
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = colors.line)

                // Deadlines / All-day windows row
                val showBooksRow = (ui.visibleTypes[EventType.BOOK] != false) && nBooks > 0
                val filteredWins = lmsWeek.allday.map { dayItems ->
                    dayItems.filter { ui.visibleTypes[ScheduleEngine.lmsType(it)] != false }
                }
                if (showBooksRow || filteredWins.any { it.isNotEmpty() }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(axisWidth)
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("مهلت", fontSize = 9.sp, color = colors.muted)
                        }
                        for (d in 0 until 7) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .drawBehind {
                                        drawLine(
                                            color = colors.lineSoft,
                                            start = Offset(size.width, 0f),
                                            end = Offset(size.width, size.height),
                                            strokeWidth = 1.dp.toPx()
                                        )
                                    }
                                    .padding(2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val dayBooks = deadlines[d]
                                if (ui.visibleTypes[EventType.BOOK] != false && dayBooks.isNotEmpty()) {
                                    val worst = when {
                                        dayBooks.any { it.info.kind == BookKind.LATE } -> BookKind.LATE
                                        dayBooks.any { it.info.kind == BookKind.BOOK5 } -> BookKind.BOOK5
                                        else -> BookKind.BOOK
                                    }
                                    val bColors = bookColorsFor(worst)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(bColors.bg)
                                            .clickable { onDayDeadlinesClick(d) }
                                            .padding(vertical = 2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "کتاب" + if (dayBooks.size > 1) " ${PersianCalendar.faDigits(dayBooks.size)}" else "",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = bColors.fg,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                val dayWins = filteredWins[d]
                                if (dayWins.isNotEmpty()) {
                                    val worstType = if (dayWins.any { ScheduleEngine.lmsType(it) == EventType.EXAM }) {
                                        EventType.EXAM
                                    } else EventType.QUIZ
                                    val wColors = eventColorsFor(worstType)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(wColors.bg)
                                            .clickable { onDayDeadlinesClick(d) }
                                            .padding(vertical = 2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = worstType.label + if (dayWins.size > 1) " ${PersianCalendar.faDigits(dayWins.size)}" else "",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = wColors.fg,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = colors.line)
                }

                // Grid body
                Row(modifier = Modifier.fillMaxWidth()) {
                    // Time axis
                    Box(
                        modifier = Modifier
                            .width(axisWidth)
                            .height(totalHeight)
                    ) {
                        for (h in (h0 + 1) until h1) {
                            val topOffset = hourHeight * (h - h0) - 8.dp
                            Text(
                                text = PersianCalendar.faDigits(h),
                                fontSize = 9.5.sp,
                                color = colors.muted,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-4).dp, y = topOffset)
                            )
                        }
                    }

                    // 7 day columns
                    for (d in 0 until 7) {
                        val isToday = d == weekWin.todayIndex
                        val dayEvents = shownEvents.filter { it.day == d }
                        val lanes = ScheduleEngine.layoutLanes(dayEvents)
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .height(totalHeight)
                                .background(if (isToday) colors.today else Color.Transparent)
                                .drawBehind {
                                    val hhPx = hourHeight.toPx()
                                    for (h in 1 until (h1 - h0)) {
                                        val y = h * hhPx
                                        drawLine(
                                            color = colors.lineSoft,
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = 1.dp.toPx()
                                        )
                                    }
                                    drawLine(
                                        color = colors.lineSoft,
                                        start = Offset(size.width, 0f),
                                        end = Offset(size.width, size.height),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }
                        ) {
                            val colWidth = maxWidth
                            dayEvents.forEachIndexed { index, ev ->
                                val placement = lanes[index]
                                val topDp = hourHeight * ((ev.start - h0 * 60) / 60f)
                                val hDp: Dp = maxOf(18.dp, hourHeight * ((ev.end - ev.start) / 60f) - 2.dp)
                                val laneW = colWidth / placement.lanes
                                val startOffset = laneW * placement.lane
                                val evColors = eventColorsFor(ev.type)
                                val hasNote = ScheduleEngine.hasNote(ev, state, today)

                                Box(
                                    modifier = Modifier
                                        .offset(x = startOffset, y = topDp)
                                        .width(maxOf(10.dp, laneW - 2.dp))
                                        .height(hDp)
                                        .alpha(if (ev.color == "orange") 0.55f else 1f)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(evColors.bg)
                                        .clickable { onEventClick(ev) }
                                        .padding(horizontal = 3.dp, vertical = 2.dp)
                                        .testTag("week_event_${ev.day}_${ev.start}")
                                ) {
                                    Text(
                                        text = ev.title,
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = evColors.fg,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (hasNote) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(evColors.fg)
                                        )
                                    }
                                }
                            }

                            if (isToday) {
                                val now = LocalTime.now()
                                val nowMin = now.hour * 60 + now.minute
                                if (nowMin in (h0 * 60)..(h1 * 60)) {
                                    val nowTop = hourHeight * ((nowMin - h0 * 60) / 60f)
                                    Box(
                                        modifier = Modifier
                                            .offset(y = nowTop)
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .zIndex(3f)
                                            .background(colors.danger)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(72.dp))
    }
}
