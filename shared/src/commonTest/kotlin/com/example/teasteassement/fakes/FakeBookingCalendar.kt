package com.example.teasteassement.fakes

import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.repository.BookingCalendar

class FakeBookingCalendar(var result: Result<Unit> = Result.success(Unit)) : BookingCalendar {
    val added = mutableListOf<BookingRecord>()

    override suspend fun addRestaurantBookingToCalendar(record: BookingRecord): Result<Unit> {
        added += record
        return result
    }
}
