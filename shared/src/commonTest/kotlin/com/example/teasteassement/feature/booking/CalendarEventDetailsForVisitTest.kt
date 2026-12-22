package com.example.teasteassement.feature.booking

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.TestTime.millis
import com.example.teasteassement.fakes.TransitTestData
import com.example.teasteassement.feature.booking.domain.model.CalendarEventDetails
import com.example.teasteassement.feature.booking.domain.model.DeparturePlan
import com.example.teasteassement.feature.transit.domain.model.OriginKind
import com.example.teasteassement.feature.transit.domain.model.TransitOption
import com.example.teasteassement.feature.booking.domain.model.PlannedVisit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/**
 * Teaching note: this event content feeds both the Android intent and the iOS EventKit alarms, so it is built and
 * tested once in the domain. REGRESSION: an earlier version leaked an unresolved Kotlin template ("${'$'}{...}")
 * into the title and description; the "no template marker" test guards that.
 */
class CalendarEventDetailsForVisitTest {

    private val start = millis(2026, 12, 14, 18, 0)
    private val visit = PlannedVisit("Demo Sushi", "1 Main St, Burnaby", GeoPoint(49.2, -123.0), 4, start)

    private fun plan(leaveAt: Long, text: String = "17:15 出門搭 Expo Line（約 35 分鐘）") = DeparturePlan(
        leaveAtEpochMillis = leaveAt,
        text = text,
        option = TransitOption.Ride(TransitTestData.estimate()),
        origin = OriginKind.HOME_AREA,
        originLabel = "屋企",
    )

    private fun details(departure: DeparturePlan?) = CalendarEventDetails.forVisit(visit, departure, TestTime.vancouver)

    @Test
    fun departureLineIsTheFirstLineOfTheDescription() {
        val d = details(plan(millis(2026, 12, 14, 17, 15)))

        assertEquals("17:15 出門搭 Expo Line（約 35 分鐘）", d.description.lines().first())
    }

    @Test
    fun alarmsAreFiveMinutesBeforeLeavingAndThirtyBeforeStart() {
        val d = details(plan(millis(2026, 12, 14, 17, 15))) // leave 45 min before start

        assertEquals(listOf(50, 30), d.alarmMinutesBefore)
    }

    @Test
    fun duplicateAlarmsAreCollapsed() {
        val d = details(plan(millis(2026, 12, 14, 17, 35))) // leave 25 min before start -> 25 + 5 = 30

        assertEquals(listOf(30), d.alarmMinutesBefore)
    }

    @Test
    fun withoutAPlanThereIsOneThirtyMinuteAlarmAndNoDepartureLine() {
        val d = details(null)

        assertEquals(listOf(30), d.alarmMinutesBefore)
        assertFalse("出門" in d.description)
    }

    @Test
    fun titleLocationAndDurationAreFilledIn() {
        val d = details(null)

        assertEquals("餐廳用餐：Demo Sushi (4位)", d.title)
        assertEquals("1 Main St, Burnaby", d.location)
        assertEquals(start, d.startEpochMillis)
        assertEquals(90L * 60 * 1000, d.endEpochMillis - d.startEpochMillis)
    }

    @Test
    fun blankAddressBecomesNoLocation() {
        assertNull(CalendarEventDetails.forVisit(visit.copy(address = "  "), null, TestTime.vancouver).location)
    }

    @Test
    fun noUnresolvedTemplateMarkersInTitleOrDescription() {
        listOf(details(null), details(plan(millis(2026, 12, 14, 17, 15)))).forEach {
            assertFalse("\${" in it.title, "template marker in title: ${it.title}")
            assertFalse("\${" in it.description, "template marker in description: ${it.description}")
        }
    }
}
