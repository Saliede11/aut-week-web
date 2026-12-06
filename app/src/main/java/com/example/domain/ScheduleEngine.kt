package com.example.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

object ScheduleEngine {
    private val STATUS_BY_COLOR = mapOf(
        "blue" to "رزرو شده",
        "orange" to "مصرف شده",
        "green" to "مصرف نشده"
    )
    private val TIME_REGEX = Regex("\\d{1,2}:\\d{2}")
    private val COLOR_CLASS_REGEX = Regex("background-([a-z]+)", RegexOption.IGNORE_CASE)

    fun mealBase(name: String): String? = when {
        name.contains("صبحانه") -> "صبحانه"
        name.contains("ناهار") -> "ناهار"
        name.contains("شام") -> "شام"
        name.contains("افطار") -> "افطاری"
        name.contains("سحر") -> "سحری"
        else -> null
    }

    fun convertRawItem(day: Int, label: String, tip: String, cls: String, food: String, date: String): ImportedItem? {
        if (day !in 0..6) return null
        val s = PersianCalendar.enDigits(label).replace(Regex("\\s+"), " ").trim()
        val times = TIME_REGEX.findAll(s).map { it.value }.toList()
        val color = COLOR_CLASS_REGEX.find(cls)?.groupValues?.getOrNull(1)?.lowercase() ?: ""
        val status = STATUS_BY_COLOR[color] ?: tip.ifBlank { "رزرو" }

        return if (times.size >= 2) {
            val a = PersianCalendar.toMin(times[0])
            val b = PersianCalendar.toMin(times[1])
            ImportedItem(
                day = day,
                status = status,
                color = color,
                tip = tip,
                food = food,
                date = date,
                start = min(a, b),
                end = max(a, b)
            )
        } else {
            ImportedItem(
                day = day,
                status = status,
                color = color,
                tip = tip,
                food = food,
                date = date,
                meal = s
            )
        }
    }

    fun layoutLanes(list: List<ScheduleEvent>): List<LanePlacement> {
        if (list.isEmpty()) return emptyList()
        val items = list.mapIndexed { i, e -> i to e }
            .sortedWith(compareBy<Pair<Int, ScheduleEvent>> { it.second.start }.thenByDescending { it.second.end })
        val out = MutableList(list.size) { LanePlacement(0, 1) }
        val cluster = mutableListOf<Pair<Int, Int>>()
        var clusterEnd = -1
        val laneEnds = mutableListOf<Int>()

        fun flush() {
            val n = (cluster.maxOfOrNull { it.second } ?: 0) + 1
            cluster.forEach { (idx, lane) ->
                out[idx] = LanePlacement(lane = lane, lanes = n)
            }
            cluster.clear()
        }

        for ((idx, ev) in items) {
            if (cluster.isNotEmpty() && ev.start >= clusterEnd) {
                flush()
                laneEnds.clear()
                clusterEnd = -1
            }
            var lane = laneEnds.indexOfFirst { it <= ev.start }
            if (lane < 0) {
                lane = laneEnds.size
                laneEnds.add(0)
            }
            laneEnds[lane] = ev.end
            cluster.add(idx to lane)
            clusterEnd = max(clusterEnd, ev.end)
        }
        if (cluster.isNotEmpty()) flush()
        return out
    }

    fun freeGaps(list: List<ScheduleEvent>, fromMin: Int = 8 * 60, toMin: Int = 22 * 60, minLen: Int = 45): List<FreeGap> {
        val sorted = list.sortedBy { it.start }
        val gaps = mutableListOf<FreeGap>()
        var cur = fromMin
        for (e in sorted) {
            if (e.start - cur >= minLen) {
                gaps.add(FreeGap(start = cur, end = min(e.start, toMin)))
            }
            cur = max(cur, e.end)
        }
        if (toMin - cur >= minLen) {
            gaps.add(FreeGap(start = cur, end = toMin))
        }
        return gaps
    }

    fun renewCount(book: BookItem, renewMap: Map<String, RenewCount>): Int {
        return book.rc ?: (renewMap[book.id]?.n ?: 0)
    }

    fun bookInfo(book: BookItem, state: LibraryState, today: LocalDate = LocalDate.now()): BookInfo {
        val g = PersianCalendar.jalToGreg(book.due)
        val left = g?.let { PersianCalendar.daysBetween(today, it) }
        val n = renewCount(book, state.renew)
        val kind = when {
            left != null && left < 0 -> BookKind.LATE
            n >= ONLINE_MAX_RENEW -> BookKind.BOOK5
            else -> BookKind.BOOK
        }
        return BookInfo(gregorianDue = g, daysLeft = left, renewCount = n, kind = kind)
    }

    fun leftText(left: Long?): String = when {
        left == null -> ""
        left == 0L -> "امروز"
        left == 1L -> "فردا"
        left > 0L -> "${PersianCalendar.faDigits(left)} روز دیگر"
        else -> "${PersianCalendar.faDigits(-left)} روز دیرکرد"
    }

    fun deadlines(state: AppState, today: LocalDate = LocalDate.now()): List<List<BookDeadlineEntry>> {
        val out = List(7) { mutableListOf<BookDeadlineEntry>() }
        if (!state.lib.connected) return out
        val win = PersianCalendar.weekInfo(state.week, today)
        for (b in state.lib.books) {
            val inf = bookInfo(b, state.lib, today)
            val g = inf.gregorianDue ?: continue
            var d = win.days.indexOfFirst { it == g }
            if (d < 0 && (inf.daysLeft ?: 0L) < 0L && state.week == 0) {
                d = win.todayIndex
            }
            if (d in 0..6) {
                out[d].add(BookDeadlineEntry(book = b, info = inf))
            }
        }
        return out
    }

    fun lmsType(item: LmsItem): EventType = when (item.kind) {
        "quiz" -> EventType.QUIZ
        "exam" -> EventType.EXAM
        else -> EventType.ASG
    }

    fun lmsLeft(ms: Long, nowMs: Long = System.currentTimeMillis()): String {
        val d = ms - nowMs
        if (d < 0L) return "گذشته"
        val m = d / 60_000L
        val days = m / 1440L
        val h = (m % 1440L) / 60L
        if (days >= 1L) {
            return "${PersianCalendar.faDigits(days)} روز" +
                (if (h > 0L) " و ${PersianCalendar.faDigits(h)} ساعت" else "") + " دیگر"
        }
        if (h >= 1L) {
            return "${PersianCalendar.faDigits(h)} ساعت" +
                (if (m % 60L > 0L) " و ${PersianCalendar.faDigits(m % 60L)} دقیقه" else "") + " دیگر"
        }
        return "${PersianCalendar.faDigits(max(1L, m))} دقیقه دیگر"
    }

    fun lmsWhen(item: LmsItem): String {
        return if (item.point) {
            val prefix = when (item.only) {
                "open" -> "شروع: "
                "close" -> "پایان: "
                else -> ""
            }
            prefix + PersianCalendar.pfTime(item.start)
        } else {
            "از ${PersianCalendar.pfTime(item.start)} تا ${PersianCalendar.pfTime(item.end)}"
        }
    }

    private fun pointSeg(ms: Long, days: List<LocalDate>): Triple<Int, Int, Int>? {
        val zone = ZoneId.systemDefault()
        val dt = Instant.ofEpochMilli(ms).atZone(zone)
        val mod = dt.hour * 60 + dt.minute
        var day = dt.toLocalDate()
        val s: Int
        val e: Int
        if (mod == 0) {
            day = day.minusDays(1)
            s = 23 * 60 + 30
            e = 24 * 60
        } else {
            e = mod
            s = max(0, mod - 30)
        }
        val d = days.indexOfFirst { it == day }
        return if (d < 0) null else Triple(d, s, e)
    }

    fun lmsWeek(state: AppState, today: LocalDate = LocalDate.now()): LmsWeekResult {
        val timed = mutableListOf<ScheduleEvent>()
        val allday = List(7) { mutableListOf<LmsItem>() }
        if (!state.lms.connected) return LmsWeekResult(timed, allday)
        val zone = ZoneId.systemDefault()
        val days = PersianCalendar.weekInfo(state.week, today).days
        val dayMs = 86_400_000L

        for (it in state.lms.items) {
            val type = lmsType(it)
            fun addPoint(ms: Long, note: String) {
                val sg = pointSeg(ms, days) ?: return
                timed.add(
                    ScheduleEvent(
                        day = sg.first,
                        start = sg.second,
                        end = sg.third,
                        type = type,
                        title = it.title,
                        sub = if (it.course.isNotBlank()) "$note · ${it.course}" else note,
                        lmsItem = it
                    )
                )
            }
            if (it.point) {
                val note = when (it.only) {
                    "open" -> "شروع"
                    "close" -> "پایان"
                    else -> "مهلت"
                }
                addPoint(it.start, note)
                continue
            }
            if (it.end - it.start >= 6L * 3_600_000L) {
                days.forEachIndexed { d, dd ->
                    val a = dd.atStartOfDay(zone).toInstant().toEpochMilli()
                    val b = a + dayMs
                    if (it.start < b && it.end > a) {
                        allday[d].add(it)
                    }
                }
                addPoint(it.end, "پایان")
                continue
            }
            days.forEachIndexed { d, dd ->
                val a = dd.atStartOfDay(zone).toInstant().toEpochMilli()
                val b = a + dayMs
                if (it.start >= b || it.end <= a) return@forEachIndexed
                val s = max(it.start, a)
                val e = min(it.end, b)
                val sMin = ((s - a) / 60_000L).toInt()
                val eMin = max(sMin + 30, ((e - a) / 60_000L).toInt())
                timed.add(
                    ScheduleEvent(
                        day = d,
                        start = sMin,
                        end = eMin,
                        type = type,
                        title = it.title,
                        sub = if (it.course.isNotBlank()) "بازه · ${it.course}" else "بازه",
                        lmsItem = it
                    )
                )
            }
        }
        return LmsWeekResult(timed, allday)
    }

    fun collect(state: AppState, today: LocalDate = LocalDate.now()): List<ScheduleEvent> {
        val evs = mutableListOf<ScheduleEvent>()
        val on = state.places.toSet()
        for (imp in state.imports) {
            if (!on.contains(imp.id)) continue
            val type = EventType.fromKey(imp.type)
            val weekItems = imp.weeks[state.week].orEmpty()
            for (it in weekItems) {
                if (it.meal != null) {
                    val base = mealBase(it.meal) ?: continue
                    val t = state.meals[base] ?: continue
                    if (t.size < 2) continue
                    evs.add(
                        ScheduleEvent(
                            day = it.day,
                            start = PersianCalendar.toMin(t[0]),
                            end = PersianCalendar.toMin(t[1]),
                            type = type,
                            title = imp.name,
                            sub = it.meal,
                            food = it.food,
                            status = it.status,
                            color = it.color,
                            tip = it.tip
                        )
                    )
                } else if (it.start != null && it.end != null) {
                    evs.add(
                        ScheduleEvent(
                            day = it.day,
                            start = it.start,
                            end = it.end,
                            type = type,
                            title = imp.name,
                            status = it.status,
                            color = it.color,
                            tip = it.tip
                        )
                    )
                }
            }
        }
        evs.addAll(lmsWeek(state, today).timed)
        for (p in state.personal) {
            evs.add(
                ScheduleEvent(
                    day = p.day,
                    start = p.start,
                    end = p.end,
                    type = if (p.kind == "class") EventType.CLASS else EventType.ME,
                    title = p.title,
                    personalId = p.id
                )
            )
        }
        return evs
    }

    fun eventKey(e: ScheduleEvent, weekOffset: Int, today: LocalDate = LocalDate.now()): String {
        if (e.lmsItem != null) return "lms|${e.lmsItem.id}"
        val d = PersianCalendar.weekInfo(weekOffset, today).days[e.day]
        return listOf(e.type.key, e.title, "${d.year}-${d.monthValue}-${d.dayOfMonth}", e.start.toString()).joinToString("|")
    }

    fun eventStartMs(e: ScheduleEvent, weekOffset: Int, today: LocalDate = LocalDate.now()): Long {
        if (e.lmsItem != null) return e.lmsItem.start
        val d = PersianCalendar.weekInfo(weekOffset, today).days[e.day]
        return d.atStartOfDay(ZoneId.systemDefault()).plusMinutes(e.start.toLong()).toInstant().toEpochMilli()
    }

    fun hasNote(e: ScheduleEvent, state: AppState, today: LocalDate = LocalDate.now()): Boolean {
        if (e.type == EventType.FOOD) return false
        val n = state.notes[eventKey(e, state.week, today)] ?: return false
        return !n.text.isNullOrBlank() || n.remind != null
    }

    fun courseNames(state: AppState): List<String> {
        val seen = LinkedHashSet<String>()
        for (c in state.lms.courses) {
            val n = c.name.split(" - ").firstOrNull()?.trim().orEmpty()
            if (n.isNotEmpty()) seen.add(n)
        }
        return seen.toList()
    }
}
