package com.example.teasteassement.feature.booking

import com.example.teasteassement.fakes.FakeBookingCalendar
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.TestTime.millis
import com.example.teasteassement.feature.booking.domain.model.CalendarError
import com.example.teasteassement.feature.booking.domain.model.CalendarEventDetails
import com.example.teasteassement.feature.booking.domain.model.PlannedVisit
import com.example.teasteassement.feature.booking.domain.usecase.AddVisitToCalendarUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Teaching note: the platform calendar is replaced by [FakeBookingCalendar], which records what it was asked to add. */
class AddVisitToCalendarUseCaseTest {

    private val visit = PlannedVisit("Demo Sushi", "1 Main St", null, 2, millis(2026, 12, 14, 18, 0))

    @Test
    fun successHandsTheDomainBuiltEventToTheCalendar() = runTest {
        val calendar = FakeBookingCalendar()

        val result = AddVisitToCalendarUseCase(calendar, TestTime.vancouver)(visit, departure = null)

        assertTrue(result.isSuccess)
        assertEquals(CalendarEventDetails.forVisit(visit, null, TestTime.vancouver), calendar.added.single())
    }

    @Test
    fun calendarFailureBecomesACalendarErrorWithCantoneseMessage() = runTest {
        val calendar = FakeBookingCalendar(Result.failure(IllegalStateException("no calendar")))

        val error = AddVisitToCalendarUseCase(calendar, TestTime.vancouver)(visit, null).exceptionOrNull()

        val calendarError = assertIs<CalendarError>(error)
        assertTrue(calendarError.userMessage.isNotBlank())
    }

    @Test
    fun anExistingCalendarErrorIsKept() = runTest {
        val original = CalendarError("冇權限")
        val calendar = FakeBookingCalendar(Result.failure(original))

        assertSame(original, AddVisitToCalendarUseCase(calendar, TestTime.vancouver)(visit, null).exceptionOrNull())
    }
}
