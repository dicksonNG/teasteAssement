package com.example.teasteassement.feature.booking.domain.usecase

import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.model.CalendarError
import com.example.teasteassement.feature.booking.domain.repository.BookingCalendar

class AddBookingToCalendarUseCase(private val calendar: BookingCalendar) {
    suspend operator fun invoke(record: BookingRecord): Result<Unit> =
        suspendRunCatching { calendar.addRestaurantBookingToCalendar(record).getOrThrow() }
            .recoverCatching { error ->
                throw error as? CalendarError ?: CalendarError("加入日曆失敗，請再試一次。", error)
            }
}
