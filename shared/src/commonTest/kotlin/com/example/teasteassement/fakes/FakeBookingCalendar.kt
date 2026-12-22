package com.example.teasteassement.fakes

import com.example.teasteassement.feature.booking.domain.model.CalendarEventDetails
import com.example.teasteassement.feature.booking.domain.repository.BookingCalendar

class FakeBookingCalendar(var result: Result<Unit> = Result.success(Unit)) : BookingCalendar {
    val added = mutableListOf<CalendarEventDetails>()

    override suspend fun addEvent(details: CalendarEventDetails): Result<Unit> {
        added += details
        return result
    }
}
