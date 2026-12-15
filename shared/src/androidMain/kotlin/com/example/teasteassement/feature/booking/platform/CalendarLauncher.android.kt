package com.example.teasteassement.feature.booking.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.model.CalendarError
import com.example.teasteassement.feature.booking.domain.model.CalendarEventDetails
import com.example.teasteassement.feature.booking.domain.repository.BookingCalendar
import kotlinx.datetime.TimeZone
import kotlin.time.Clock

actual class CalendarLauncher(private val context: Context) : BookingCalendar {

    actual override suspend fun addRestaurantBookingToCalendar(record: BookingRecord): Result<Unit> {
        val details = CalendarEventDetails.from(record, Clock.System.now(), TimeZone.currentSystemDefault())
        val intent = Intent(Intent.ACTION_INSERT)
            .setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, details.title)
            .putExtra(CalendarContract.Events.DESCRIPTION, details.description)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, details.startEpochMillis)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, details.endEpochMillis)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        details.location?.let { intent.putExtra(CalendarContract.Events.EVENT_LOCATION, it) }

        return try {
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: ActivityNotFoundException) {
            Result.failure(CalendarError("呢部手機搵唔到日曆 App 😢", e))
        }
    }
}
