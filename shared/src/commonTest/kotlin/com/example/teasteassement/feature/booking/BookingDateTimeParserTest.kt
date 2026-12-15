package com.example.teasteassement.feature.booking

import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.TestTime.millis
import com.example.teasteassement.feature.booking.domain.model.BookingDateTimeParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * 📘 LESSON 9 — Testing time-dependent code with a frozen clock
 *
 * "今晚" means a different date every day, so the parser takes `now` and the time zone as
 * parameters. Tests pass a fixed moment — Monday 14 Dec 2026, 10:00 Vancouver — and the
 * table below documents exactly how each phrase is understood.
 */
class BookingDateTimeParserTest {

    private fun parse(text: String) = BookingDateTimeParser.parse(text, TestTime.now, TestTime.vancouver)

    @Test
    fun quickChipsAndCommonPhrases() {
        val cases = mapOf(
            "今晚 7:00" to millis(2026, 12, 14, 19, 0),
            "今晚 8:00" to millis(2026, 12, 14, 20, 0),
            "聽晚 7:30" to millis(2026, 12, 15, 19, 30),
            "明晚7點半" to millis(2026, 12, 15, 19, 30),
            "後日 6點" to millis(2026, 12, 16, 18, 0),
            "星期六 12:30" to millis(2026, 12, 19, 12, 30), // noon stays noon
            "12月20號 晏晝 1:00" to millis(2026, 12, 20, 13, 0),
            "2026-12-24 18:45" to millis(2026, 12, 24, 18, 45),
        )
        cases.forEach { (text, expected) -> assertEquals(expected, parse(text), text) }
    }

    @Test
    fun weekdayLaterTodayMeansToday_butPassedMeansNextWeek() {
        assertEquals(millis(2026, 12, 14, 13, 0), parse("星期一 晏晝 1:00"), "13:00 is still ahead")
        assertEquals(millis(2026, 12, 21, 9, 0), parse("禮拜一 朝早 9:00"), "9:00 has passed → next Monday")
    }

    @Test
    fun aDateEarlierThisYearRollsOverToNextYear() {
        assertEquals(millis(2027, 1, 3, 19, 30), parse("1月3號 7點半"))
    }

    @Test
    fun timeOnlyMeansTodayIfAheadOtherwiseTomorrow() {
        assertEquals(millis(2026, 12, 14, 20, 0), parse("8:00"), "no marker → assume dinner, 8 pm")
        assertEquals(millis(2026, 12, 15, 9, 30), parse("朝早 9:30"), "9:30 am already passed → tomorrow")
    }

    @Test
    fun unparseableTextReturnsNull() {
        assertNull(parse(""))
        assertNull(parse("今晚"), "no time of day")
        assertNull(parse("隨便啦"))
        assertNull(parse("2026-02-30 19:00"), "invalid date")
    }

    @Test
    fun nextEveningIsTodayAt7pmWhenStillAhead() {
        assertEquals(millis(2026, 12, 14, 19, 0), BookingDateTimeParser.nextEvening(TestTime.now, TestTime.vancouver))
    }
}
