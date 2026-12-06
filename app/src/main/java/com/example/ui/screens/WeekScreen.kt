package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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
import com.example.ui.components.SegmentedBlockBar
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
    onGoSettings: () -> Unit,
    onGoLms: () -> Unit,
    onGoBooks: () -> Unit,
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

    val connectedCount = listOf(state.connected, state.lms.connected, state.lib.connected).count { it }
    val todayIdx = weekWin.todayIndex.coerceIn(0, 6)
    val todayEventsCount = allEvents.count { it.day == todayIdx }
    val foodSportWeekCount = allEvents.count {
        it.type == EventType.FOOD || it.type == EventType.POOL || it.type == EventType.GYM
    }
    val nowMs = System.currentTimeMillis()
    val upcomingLmsCount = state.lms.items.count { (if (it.point) it.start else it.end) >= nowMs }
    val activeBooksCount = state.lib.books.size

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
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Ticket Overview Card (matching top card in template)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.week == 0) "هفته جاری · ${PersianCalendar.DAYS[todayIdx]}" else "هفته بعد",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.muted
                        )
                        Text(
                            text = PersianCalendar.pfDayMonth(weekWin.days[todayIdx]),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )
                    }
                    Text(
                        text = if (todayEventsCount > 0) {
                            "${PersianCalendar.faDigits(todayEventsCount)} برنامه برای امروز"
                        } else {
                            "امروز برنامه‌ای ثبت نشده"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.ink
                    )
                    SegmentedBlockBar(
                        filledSteps = connectedCount,
                        totalSteps = 3,
                        totalBlocks = 14
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (connectedCount == 0) onGoSettings() else onGoToDay(todayIdx)
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.accentInk
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("week_hero_cta")
                        ) {
                            Text(
                                text = if (connectedCount == 0) "اتصال در تنظیمات" else "نمای امروز",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .drawBehind {
                            drawLine(
                                color = colors.line,
                                start = Offset(0f, 12f),
                                end = Offset(0f, size.height - 12f),
                                strokeWidth = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            )
                        }
                )
                Box(
                    modifier = Modifier
                        .width(86.dp)
                        .fillMaxHeight()
                        .background(colors.lavenderSoft)
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${PersianCalendar.faDigits(connectedCount)}/۳",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.lavenderInk
                        )
                        Text(
                            text = "سامانه فعال",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.lavenderInk.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        if (state.connected && (ui.foodBusy || ui.foodNeedLogin || ui.foodNote.isNotBlank())) {
            SyncStatusStrip(
                lastSync = state.lastSync,
                busy = ui.foodBusy,
                needLogin = ui.foodNeedLogin,
                progressText = ui.foodProgress,
                noteText = ui.foodNote,
                onRelogin = onRelogin
            )
        }

        // 2. Week Switcher & Filter Pills (matching template filter bar)
        WeekSegmentedSwitch(selectedWeek = state.week, onSelectWeek = onSelectWeek)

        CategoryFilterRow(
            typesToShow = chipsToShow,
            counts = counts,
            visible = ui.visibleTypes,
            onToggle = onToggleType
        )

        // 3. Emerald Overview Card + 3 Bento Metric Tiles (matching Performance section in template)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.ok)
            )
            Text(
                text = "خلاصه هفته و وضعیت",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.ink
            )
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, colors.okBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(colors.okBg, colors.okBgEnd)))
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (connectedCount > 0) "کل برنامه‌های هفته جاری" else "آماده اتصال به سامانه‌های دانشگاه",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted
                )
                Text(
                    text = if (connectedCount > 0) {
                        "${PersianCalendar.faDigits(allEvents.size + nBooks)} رویداد"
                    } else {
                        "اتصال از بخش تنظیمات"
                    },
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.ok,
                    textAlign = TextAlign.Center
                )
                val syncSub = when {
                    ui.foodBusy || ui.lmsBusy || ui.libBusy -> "در حال همگام‌سازی خودکار…"
                    state.lastSync > 0L -> "آخرین همگام‌سازی: ${PersianCalendar.pfShortSync(state.lastSync)}"
                    else -> "برای دریافت رزرو غذا، درس‌ها و کتاب‌ها به تنظیمات بروید"
                }
                Text(
                    text = syncSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.ink.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BentoStatTile(
                label = "غذا و ورزش",
                value = PersianCalendar.faDigits(foodSportWeekCount),
                caption = "رزرو هفته",
                onClick = { onGoToDay(todayIdx) },
                modifier = Modifier.weight(1f),
                tag = "bento_food"
            )
            BentoStatTile(
                label = "درس و آزمون",
                value = PersianCalendar.faDigits(upcomingLmsCount),
                caption = if (state.lms.connected) "در پیش‌رو" else "متصل نیست",
                onClick = onGoLms,
                modifier = Modifier.weight(1f),
                tag = "bento_lms"
            )
            BentoStatTile(
                label = "کتابخانه",
                value = PersianCalendar.faDigits(activeBooksCount),
                caption = if (state.lib.connected) "امانت فعال" else "متصل نیست",
                onClick = onGoBooks,
                modifier = Modifier.weight(1f),
                tag = "bento_books"
            )
        }

        // 4. Settings shortcut card + Lavender pill CTA when not yet connected
        if (connectedCount < 3) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onGoSettings)
                    .testTag("week_open_settings_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "اتصال و مدیریت سامانه‌ها در تنظیمات",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink
                        )
                        Text(
                            text = "سلف، کورسز و کتابخانه را مرحله به مرحله با راهنما متصل کنید",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "رفتن به تنظیمات",
                        tint = colors.accent
                    )
                }
            }

            if (connectedCount == 0) {
                Surface(
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onGoSettings)
                        .testTag("week_open_guide_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(colors.lavenderSoft, colors.accent)
                                )
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "تنظیم اتصال سامانه‌ها",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.lavenderInk
                        )
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            shape = CircleShape,
                            color = colors.bg.copy(alpha = 0.88f)
                        ) {
                            Text(
                                text = "۰ از ۳",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5. Weekly Timetable Grid
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.width(axisWidth))
                    for (d in 0 until 7) {
                        val isToday = d == weekWin.todayIndex
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onGoToDay(d) }
                                .padding(top = 8.dp, bottom = 6.dp)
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
                                            .clip(RoundedCornerShape(6.dp))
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
                                            .clip(RoundedCornerShape(6.dp))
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

                Row(modifier = Modifier.fillMaxWidth()) {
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
                                        .clip(RoundedCornerShape(6.dp))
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

@Composable
private fun BentoStatTile(
    label: String,
    value: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    val colors = LocalAutColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = colors.ink,
                maxLines = 1
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
