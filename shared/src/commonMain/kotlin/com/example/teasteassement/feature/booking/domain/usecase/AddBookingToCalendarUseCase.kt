package com.example.teasteassement.feature.booking.domain.usecase

import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.model.CalendarError
import com.example.teasteassement.feature.booking.domain.model.CalendarEventDetails
import com.example.teasteassement.feature.booking.domain.repository.BookingCalendar
import kotlinx.datetime.TimeZone
import kotlin.time.Clock

class AddBookingToCalendarUseCase(
    private val calendar: BookingCalendar,
    private val clock: Clock = Clock.System,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) {
    suspend operator fun invoke(record: BookingRecord): Result<Unit> =
        suspendRunCatching {
            calendar.addEvent(CalendarEventDetails.from(record, clock.now(), timeZone)).getOrThrow()
        }.recoverCatching { error ->
            throw error as? CalendarError ?: CalendarError("加入日曆失敗，請再試一次。", error)
        }
}
