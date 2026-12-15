package com.example.teasteassement.feature.booking.domain.repository

import com.example.teasteassement.feature.booking.domain.model.BookingRecord

/** Adds a booking to the phone's calendar (implemented per platform by CalendarLauncher). */
interface BookingCalendar {
    /** Failures are [com.example.teasteassement.feature.booking.domain.model.CalendarError]. */
    suspend fun addRestaurantBookingToCalendar(record: BookingRecord): Result<Unit>
}
