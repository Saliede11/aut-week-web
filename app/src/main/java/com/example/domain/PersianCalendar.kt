package com.example.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class JalaliDate(val year: Int, val month: Int, val day: Int)

data class WeekWindow(
    val days: List<LocalDate>,
    val todayIndex: Int
)

object PersianCalendar {
    val DAYS = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")
    val DAYS_SHORT = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
    private val MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )
    private val FA_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun faDigits(input: Any?): String {
        val s = input?.toString() ?: ""
        val sb = StringBuilder(s.length)
        for (ch in s) {
            if (ch in '0'..'9') sb.append(FA_DIGITS[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    fun enDigits(input: String?): String {
        val s = input ?: ""
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toMin(timeStr: String): Int {
        val parts = enDigits(timeStr).trim().split(":")
        if (parts.size < 2) return 0
        val h = parts[0].toIntOrNull() ?: 0
        val m = parts[1].toIntOrNull() ?: 0
        return h * 60 + m
    }

    fun fmtMin(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 24 * 60)
        val h = clamped / 60
        val m = clamped % 60
        return faDigits("%02d:%02d".format(h, m))
    }

    fun fmtMinAscii(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 24 * 60)
        return "%02d:%02d".format(clamped / 60, clamped % 60)
    }

    fun durText(minutes: Int): String {
        val h = minutes / 60
        val r = minutes % 60
        val hPart = if (h > 0) "${faDigits(h)} ساعت" else ""
        val sep = if (h > 0 && r > 0) " و " else ""
        val rPart = if (r > 0) "${faDigits(r)} دقیقه" else ""
        return hPart + sep + rPart
    }

    fun dayIndex(date: LocalDate): Int = (date.dayOfWeek.value + 1) % 7

    fun todayIdx(now: LocalDate = LocalDate.now()): Int = dayIndex(now)

    fun weekInfo(weekOffset: Int, now: LocalDate = LocalDate.now()): WeekWindow {
        val real = dayIndex(now)
        val startOfWeek = now.minusDays(real.toLong()).plusWeeks(weekOffset.toLong())
        val days = (0 until 7).map { startOfWeek.plusDays(it.toLong()) }
        return WeekWindow(days = days, todayIndex = if (weekOffset == 0) real else -1)
    }

    private val JALALI_REGEX = Regex("(1[34]\\d\\d)/(\\d\\d)/(\\d\\d)")

    fun jalToGreg(str: String?): LocalDate? {
        val m = JALALI_REGEX.find(enDigits(str)) ?: return null
        val jy = m.groupValues[1].toIntOrNull() ?: return null
        val jm = m.groupValues[2].toIntOrNull() ?: return null
        val jd = m.groupValues[3].toIntOrNull() ?: return null
        return jalaliToGregorian(jy, jm, jd)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): LocalDate? {
        if (jm !in 1..12 || jd !in 1..31) return null
        val breaks = intArrayOf(
            -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
            1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
        )
        val gy = jy + 621
        var leapJ = -14
        var jp = breaks[0]
        var jump = 0
        for (i in 1 until breaks.size) {
            val jmBreak = breaks[i]
            jump = jmBreak - jp
            if (jy < jmBreak) break
            leapJ += (jump / 33) * 8 + ((jump % 33) / 4)
            jp = jmBreak
        }
        val n = jy - jp
        leapJ += (n / 33) * 8 + ((n % 33 + 3) / 4)
        if (jump % 33 == 4 && jump - n == 4) leapJ++
        val leapG = gy / 4 - ((gy / 100 + 1) * 3) / 4 - 150
        val march = 20 + leapJ - leapG

        fun g2d(y: Int, mo: Int, d: Int): Int {
            val x = ((y + (mo - 8) / 6 + 100100) * 1461) / 4 +
                (153 * ((mo + 9) % 12) + 2) / 5 + d - 34840408
            return x - (((y + 100100 + (mo - 8) / 6) / 100) * 3) / 4 + 752
        }

        val jdn = g2d(gy, 3, march) + (jm - 1) * 31 - (jm / 7) * (jm - 7) + jd - 1
        var j = 4 * jdn + 139361631
        j += (((4 * jdn + 183187720) / 146097) * 3 / 4) * 4 - 3908
        val k = ((j % 1461) / 4) * 5 + 308
        val gd = (k % 153) / 5 + 1
        val gm = ((k / 153) % 12) + 1
        val outY = j / 1461 - 100100 + (8 - gm) / 6
        return runCatching { LocalDate.of(outY, gm, gd) }.getOrNull()
    }

    fun gregorianToJalali(date: LocalDate): JalaliDate {
        val gYear = date.year
        val gMonth = date.monthValue
        val gDay = date.dayOfMonth
        val gDaysInMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gMonth > 2) gYear + 1 else gYear
        var days = 355666 + 365 * gYear + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 +
            gDay + gDaysInMonth[gMonth - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + days / 31
            jd = 1 + (days % 31)
        } else {
            jm = 7 + (days - 186) / 30
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd)
    }

    fun pfDayNum(date: LocalDate): String = faDigits(gregorianToJalali(date).day)

    fun pfDayMonth(date: LocalDate): String {
        val j = gregorianToJalali(date)
        return "${faDigits(j.day)} ${MONTHS.getOrElse(j.month - 1) { "" }}"
    }

    fun pfWeekdayDayMonth(date: LocalDate): String {
        val wd = DAYS[dayIndex(date)]
        return "$wd ${pfDayMonth(date)}"
    }

    fun pfFullDate(date: LocalDate): String {
        val j = gregorianToJalali(date)
        val wd = DAYS[dayIndex(date)]
        return "$wd ${faDigits(j.day)} ${MONTHS.getOrElse(j.month - 1) { "" }} ${faDigits(j.year)}"
    }

    fun pfTime(ms: Long): String {
        val dt = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        val d = dt.toLocalDate()
        val time = faDigits("%02d:%02d".format(dt.hour, dt.minute))
        return "${pfWeekdayDayMonth(d)}، $time"
    }

    fun pfShortSync(ms: Long): String {
        if (ms <= 0L) return "—"
        val dt = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        val j = gregorianToJalali(dt.toLocalDate())
        return "${faDigits(j.month)}/${faDigits(j.day)} ${faDigits("%02d:%02d".format(dt.hour, dt.minute))}"
    }

    fun pfClockTime(ms: Long): String {
        val dt = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        return faDigits("%02d:%02d".format(dt.hour, dt.minute))
    }

    fun daysBetween(from: LocalDate, to: LocalDate): Long = ChronoUnit.DAYS.between(from, to)
}
