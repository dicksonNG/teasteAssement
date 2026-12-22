package com.example.teasteassement.feature.booking.domain.repository

import com.example.teasteassement.feature.booking.domain.model.CalendarEventDetails

/** Adds a ready-made event to the phone's calendar (implemented per platform by CalendarLauncher). */
interface BookingCalendar {
    /** Failures are [com.example.teasteassement.feature.booking.domain.model.CalendarError]. */
    suspend fun addEvent(details: CalendarEventDetails): Result<Unit>
}
