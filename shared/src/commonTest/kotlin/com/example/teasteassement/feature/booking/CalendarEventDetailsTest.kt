package com.example.teasteassement.feature.booking

import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.TestTime.millis
import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.model.CalendarEventDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The same event content is used by the Android Intent and iOS EventKit — test it once here. */
class CalendarEventDetailsTest {

    private val record = BookingRecord(
        restaurantName = "Demo Sushi",
        address = "2929 Barnet Hwy, Coquitlam, BC",
        phoneNumber = "+16045550123",
        partySize = 4,
        dateTimeText = "聽晚 7:30",
        scheduledEpochMillis = millis(2026, 12, 15, 19, 30),
        customerName = "陳生",
        specialNotes = "要BB凳",
        callSummary = "Booked for 4 at 7:30 pm.",
        transcript = null,
        createdAtMillis = 0,
    )

    private fun details(r: BookingRecord) = CalendarEventDetails.from(r, TestTime.now, TestTime.vancouver)

    @Test
    fun eventHasTheRequestedTitleLocationAnd90Minutes() {
        val d = details(record)

        assertEquals("餐廳訂位：Demo Sushi (4位)", d.title)
        assertEquals("2929 Barnet Hwy, Coquitlam, BC", d.location)
        assertEquals(millis(2026, 12, 15, 19, 30), d.startEpochMillis)
        assertEquals(90L * 60 * 1000, d.endEpochMillis - d.startEpochMillis)
        assertTrue("要BB凳" in d.description && "Booked for 4" in d.description && "陳生" in d.description)
    }

    @Test
    fun missingScheduleIsParsedFromTheText() {
        assertEquals(millis(2026, 12, 15, 19, 30), details(record.copy(scheduledEpochMillis = null)).startEpochMillis)
    }

    @Test
    fun unparseableTextFallsBackToTonightAt7() {
        val d = details(record.copy(scheduledEpochMillis = null, dateTimeText = "隨便"))
        assertEquals(millis(2026, 12, 14, 19, 0), d.startEpochMillis)
    }

    @Test
    fun blankAddressIsOmitted() {
        assertNull(details(record.copy(address = " ")).location)
    }
}
