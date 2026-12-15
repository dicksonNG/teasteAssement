package com.example.teasteassement.feature.booking.domain.model

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Turns what the user typed or picked ("今晚 7:00", "聽晚 7:30", "星期六 12:30",
 * "12月20號 晏晝 1:00", "2026-12-20 19:30") into an epoch timestamp in [TimeZone].
 *
 * Pure and deterministic: `now` and `timeZone` are parameters, so it's fully unit-testable.
 * Returns null when no time of day can be found, so callers can fall back gracefully.
 */
object BookingDateTimeParser {

    fun parse(text: String, now: Instant, timeZone: TimeZone): Long? {
        val input = text.trim()
        if (input.isEmpty()) return null

        ISO.find(input)?.let { m ->
            val (y, mo, d, h, mi) = m.destructured
            return runCatching {
                LocalDateTime(y.toInt(), mo.toInt(), d.toInt(), h.toInt(), mi.toInt()).toInstant(timeZone).toEpochMilliseconds()
            }.getOrNull()
        }

        val nowLocal = now.toLocalDateTime(timeZone)
        val time = parseTime(input) ?: return null
        val date = parseDate(input, nowLocal, time) ?: return null
        return LocalDateTime(date, time).toInstant(timeZone).toEpochMilliseconds()
    }

    /** Next 7 pm (today if still ahead, otherwise tomorrow): a sensible dinner default. */
    fun nextEvening(now: Instant, timeZone: TimeZone): Long {
        val nowLocal = now.toLocalDateTime(timeZone)
        val sevenPm = LocalTime(19, 0)
        val date = if (nowLocal.time < sevenPm) nowLocal.date else nowLocal.date.plus(DatePeriod(days = 1))
        return LocalDateTime(date, sevenPm).toInstant(timeZone).toEpochMilliseconds()
    }

    private fun parseTime(input: String): LocalTime? {
        val match = CLOCK.find(input) ?: return null
        var hour = match.groupValues[1].toInt()
        val minute = when {
            match.groupValues[2].isNotEmpty() -> match.groupValues[2].toInt()
            match.groupValues[3] == "半" -> 30
            match.groupValues[4].isNotEmpty() -> match.groupValues[4].toInt()
            else -> 0
        }
        if (hour !in 0..23 || minute !in 0..59) return null

        val lower = input.lowercase()
        val isPm = PM_WORDS.any { it in lower }
        val isAm = AM_WORDS.any { it in lower }
        hour = when {
            isPm && hour in 1..11 -> hour + 12
            isAm && hour == 12 -> 0
            !isPm && !isAm && hour in 1..9 -> hour + 12 // no marker: assume a meal time, "7:00" = 7 pm
            else -> hour
        }
        return LocalTime(hour, minute)
    }

    private fun parseDate(input: String, now: LocalDateTime, time: LocalTime): LocalDate? {
        val today = now.date

        ISO_DATE.find(input)?.let { m ->
            val (y, mo, d) = m.destructured
            return runCatching { LocalDate(y.toInt(), mo.toInt(), d.toInt()) }.getOrNull()
        }
        MONTH_DAY.find(input)?.let { m ->
            val month = m.groupValues[1].toInt()
            val day = m.groupValues[2].toInt()
            val thisYear = runCatching { LocalDate(today.year, month, day) }.getOrNull() ?: return null
            return if (thisYear < today) runCatching { LocalDate(today.year + 1, month, day) }.getOrNull() else thisYear
        }
        RELATIVE_DAYS.entries.firstOrNull { (word, _) -> word in input }?.let { (_, offset) ->
            return today.plus(DatePeriod(days = offset))
        }
        WEEKDAY.find(input)?.let { m ->
            val target = WEEKDAY_CHARS.getValue(m.groupValues[2][0])
            var diff = (target.isoDayNumber - today.dayOfWeek.isoDayNumber + 7) % 7
            if (diff == 0 && time <= now.time) diff = 7 // that time already passed today → next week
            return today.plus(DatePeriod(days = diff))
        }
        // Only a time: today if it's still ahead, otherwise tomorrow.
        return if (time > now.time) today else today.plus(DatePeriod(days = 1))
    }

    private val ISO = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})[ T](\d{1,2}):(\d{2})""")
    private val ISO_DATE = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""")
    private val MONTH_DAY = Regex("""(\d{1,2})\s*月\s*(\d{1,2})\s*[號号日]""")
    private val WEEKDAY = Regex("""(星期|禮拜|礼拜|週|周)([一二三四五六日天])""")

    /** "7:30", "7：30", "7點", "7點半", "7點15分". */
    private val CLOCK = Regex("""(\d{1,2})\s*(?:[:：]\s*(\d{2})|點\s*(?:(半)|(\d{1,2})\s*分?)?)""")

    // Longest words first so "聽晚" isn't matched by a shorter key.
    private val RELATIVE_DAYS = linkedMapOf(
        "大後日" to 3, "後日" to 2, "後天" to 2,
        "聽晚" to 1, "聽日" to 1, "明晚" to 1, "明天" to 1, "明日" to 1,
        "今晚" to 0, "今日" to 0, "今天" to 0, "今夜" to 0,
    )
    private val WEEKDAY_CHARS = mapOf(
        '一' to DayOfWeek.MONDAY, '二' to DayOfWeek.TUESDAY, '三' to DayOfWeek.WEDNESDAY,
        '四' to DayOfWeek.THURSDAY, '五' to DayOfWeek.FRIDAY, '六' to DayOfWeek.SATURDAY,
        '日' to DayOfWeek.SUNDAY, '天' to DayOfWeek.SUNDAY,
    )
    private val PM_WORDS = listOf("晚", "夜", "下午", "下晝", "晏晝", "pm", "p.m.")
    private val AM_WORDS = listOf("朝", "早上", "上午", "am", "a.m.")
}
