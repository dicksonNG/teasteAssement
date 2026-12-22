package com.example.teasteassement.feature.booking.domain.usecase

import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.booking.domain.model.CalendarError
import com.example.teasteassement.feature.booking.domain.model.CalendarEventDetails
import com.example.teasteassement.feature.booking.domain.model.DeparturePlan
import com.example.teasteassement.feature.booking.domain.model.PlannedVisit
import com.example.teasteassement.feature.booking.domain.repository.BookingCalendar
import kotlinx.datetime.TimeZone

/** Adds a planned restaurant visit (with an optional departure line) to the phone calendar. */
class AddVisitToCalendarUseCase(
    private val calendar: BookingCalendar,
    private val timeZone: TimeZone,
) {
    suspend operator fun invoke(visit: PlannedVisit, departure: DeparturePlan?): Result<Unit> =
        suspendRunCatching {
            calendar.addEvent(CalendarEventDetails.forVisit(visit, departure, timeZone)).getOrThrow()
        }.recoverCatching { error ->
            throw error as? CalendarError ?: CalendarError("加入日曆失敗，請再試一次。", error)
        }
}
