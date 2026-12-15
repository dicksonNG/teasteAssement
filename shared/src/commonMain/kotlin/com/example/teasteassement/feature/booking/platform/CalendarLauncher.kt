package com.example.teasteassement.feature.booking.platform

import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.repository.BookingCalendar

/**
 * Adds a booking to the phone's calendar.
 * - Android: system "new event" screen via `Intent.ACTION_INSERT` — no calendar permission needed,
 *   the user reviews and taps Save.
 * - iOS: EventKit saves the event directly (asks for write-only calendar access the first time),
 *   with a 30-minute reminder.
 */
expect class CalendarLauncher : BookingCalendar {
    override suspend fun addRestaurantBookingToCalendar(record: BookingRecord): Result<Unit>
}
