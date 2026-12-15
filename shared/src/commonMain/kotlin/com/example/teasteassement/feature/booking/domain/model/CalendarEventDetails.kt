package com.example.teasteassement.feature.booking.domain.model

import kotlinx.datetime.TimeZone
import kotlin.time.Instant

/** Platform-neutral calendar event content, shared by the Android and iOS calendar launchers. */
data class CalendarEventDetails(
    val title: String,
    val location: String?,
    val description: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
) {
    companion object {
        const val DEFAULT_DURATION_MILLIS = 90L * 60 * 1000 // 1.5 hours
        const val ALARM_MINUTES_BEFORE = 30

        fun from(record: BookingRecord, now: Instant, timeZone: TimeZone): CalendarEventDetails {
            val start = record.scheduledEpochMillis
                ?: BookingDateTimeParser.parse(record.dateTimeText, now, timeZone)
                ?: BookingDateTimeParser.nextEvening(now, timeZone)
            return CalendarEventDetails(
                title = "餐廳訂位：${record.restaurantName} (${record.partySize}位)",
                location = record.address?.takeIf { it.isNotBlank() },
                description = buildString {
                    appendLine("訂位時間：${record.dateTimeText}")
                    appendLine("訂位名稱：${record.customerName}")
                    if (record.phoneNumber.isNotBlank()) appendLine("餐廳電話：${record.phoneNumber}")
                    record.specialNotes?.let { appendLine("備註：$it") }
                    appendLine()
                    append(record.callSummary)
                }.trim(),
                startEpochMillis = start,
                endEpochMillis = start + DEFAULT_DURATION_MILLIS,
            )
        }
    }
}
