package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.AppState
import com.example.domain.EventType
import com.example.domain.FreeGap
import com.example.domain.PersianCalendar
import com.example.domain.ScheduleEngine
import com.example.domain.ScheduleEvent
import com.example.ui.UiControlState
import com.example.ui.components.SyncStatusStrip
import com.example.ui.components.WeekSegmentedSwitch
import com.example.ui.components.bookColorsFor
import com.example.ui.components.eventColorsFor
import com.example.ui.theme.LocalAutColors
import java.time.LocalDate
import kotlin.math.min

private sealed interface DayAgendaRow {
    val sortStart: Int
    data class EventRow(val event: ScheduleEvent) : DayAgendaRow {
        override val sortStart: Int get() = event.start
    }
    data class GapRow(val gap: FreeGap) : DayAgendaRow {
        override val sortStart: Int get() = gap.start
    }
}

@Composable
fun DayScreen(
    state: AppState,
    ui: UiControlState,
    onRelogin: () -> Unit,
    onSelectWeek: (Int) -> Unit,
    onSelectDay: (Int) -> Unit,
    onEventClick: (ScheduleEvent) -> Unit,
    onGapClick: (Int, Int) -> Unit,
    onBookClick: (String) -> Unit,
    onLmsClick: (String) -> Unit
) {
    val colors = LocalAutColors.current
    val today = LocalDate.now()
    val weekWin = PersianCalendar.weekInfo(state.week, today)
    val selDay = ui.selDay.coerceIn(0, 6)
    val allEvents = ScheduleEngine.collect(state, today)
    val dayEvents = allEvents.filter { it.day == selDay && ui.visibleTypes[it.type] != false }
        .sortedBy { it.start }
    val gaps = ScheduleEngine.freeGaps(dayEvents, 8 * 60, 22 * 60, 45)
    val rows = (dayEvents.map { DayAgendaRow.EventRow(it) } + gaps.map { DayAgendaRow.GapRow(it) })
        .sortedBy { it.sortStart }

    val dayDeadlines = if (ui.visibleTypes[EventType.BOOK] != false) {
        ScheduleEngine.deadlines(state, today)[selDay]
    } else emptyList()

    val dayWindows = if (ui.visibleTypes[EventType.QUIZ] != false || ui.visibleTypes[EventType.EXAM] != false) {
        ScheduleEngine.lmsWeek(state, today).allday[selDay].filter {
            ui.visibleTypes[ScheduleEngine.lmsType(it)] != false
        }
    } else emptyList()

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

        // 7-day strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (d in 0 until 7) {
                val selected = d == selDay
                val isToday = d == weekWin.todayIndex
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectDay(d) }
                        .testTag("day_strip_$d"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) colors.accent else colors.surface,
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.line)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = PersianCalendar.DAYS_SHORT[d],
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) colors.accentInk.copy(alpha = 0.85f) else colors.muted
                        )
                        Text(
                            text = PersianCalendar.pfDayNum(weekWin.days[d]),
                            style = MaterialTheme.typography.titleMedium,
                            color = when {
                                selected -> colors.accentInk
                                isToday -> colors.accent
                                else -> colors.ink
                            }
                        )
                    }
                }
            }
        }

        // All-day LMS windows
        dayWindows.forEach { it ->
            val type = ScheduleEngine.lmsType(it)
            val evColors = eventColorsFor(type)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = evColors.bg,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onLmsClick(it.id) }
                    .testTag("day_lms_window_${it.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.width(52.dp)) {
                        Text("بازه", style = MaterialTheme.typography.bodySmall, color = evColors.fg)
                        Text(type.label, style = MaterialTheme.typography.bodySmall, color = evColors.fg.copy(alpha = 0.8f))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(it.title, style = MaterialTheme.typography.titleMedium, color = evColors.fg)
                        if (it.course.isNotBlank()) {
                            Text(it.course, style = MaterialTheme.typography.bodySmall, color = evColors.fg.copy(alpha = 0.9f))
                        }
                    }
                }
            }
        }

        // Book deadlines
        dayDeadlines.forEach { entry ->
            val bColors = bookColorsFor(entry.info.kind)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bColors.bg,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onBookClick(entry.book.id) }
                    .testTag("day_book_${entry.book.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.width(52.dp)) {
                        Text("مهلت", style = MaterialTheme.typography.bodySmall, color = bColors.fg)
                        Text("کتاب", style = MaterialTheme.typography.bodySmall, color = bColors.fg.copy(alpha = 0.8f))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.book.title, style = MaterialTheme.typography.titleMedium, color = bColors.fg)
                        Text(
                            "${entry.book.loc} · ${entry.info.kind.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = bColors.fg.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        if (rows.isEmpty() && dayDeadlines.isEmpty() && dayWindows.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "برای ${PersianCalendar.DAYS[selDay]} چیزی ثبت نشده است.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            rows.forEach { row ->
                when (row) {
                    is DayAgendaRow.GapRow -> {
                        val gap = row.gap
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onGapClick(gap.start, min(gap.end, gap.start + 90)) }
                                .drawBehind {
                                    drawRoundRect(
                                        color = colors.line,
                                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                                        style = Stroke(
                                            width = 1.5.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                                        )
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("day_gap_${gap.start}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${PersianCalendar.fmtMin(gap.start)} تا ${PersianCalendar.fmtMin(gap.end)} · زمان خالی ${PersianCalendar.durText(gap.end - gap.start)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "افزودن +",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent
                                )
                            }
                        }
                    }
                    is DayAgendaRow.EventRow -> {
                        val ev = row.event
                        val evColors = eventColorsFor(ev.type)
                        val hasNote = ScheduleEngine.hasNote(ev, state, today)
                        val sub = buildString {
                            if (ev.sub.isNotBlank()) append("${ev.sub} · ")
                            append(ev.type.label)
                            if (ev.status.isNotBlank()) append(" · ${ev.status}")
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = evColors.bg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (ev.color == "orange") 0.55f else 1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onEventClick(ev) }
                                .testTag("day_event_${ev.start}_${ev.title}")
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                if (hasNote) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(evColors.fg)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.width(52.dp)) {
                                        Text(
                                            text = PersianCalendar.fmtMin(ev.start),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = evColors.fg
                                        )
                                        Text(
                                            text = PersianCalendar.fmtMin(ev.end),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = evColors.fg.copy(alpha = 0.8f)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ev.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = evColors.fg
                                        )
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = evColors.fg.copy(alpha = 0.9f)
                                        )
                                        if (ev.food.isNotBlank()) {
                                            Text(
                                                text = ev.food,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = evColors.fg.copy(alpha = 0.9f)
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
        Spacer(Modifier.height(72.dp))
    }
}
