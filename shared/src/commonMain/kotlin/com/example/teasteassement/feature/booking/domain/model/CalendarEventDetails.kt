package com.example.teasteassement.feature.booking.domain.model

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Platform-neutral calendar event content, shared by the Android and iOS calendar launchers. */
data class CalendarEventDetails(
    val title: String,
    val location: String?,
    val description: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    /** Minutes before the start for each reminder. */
    val alarmMinutesBefore: List<Int> = listOf(ALARM_MINUTES_BEFORE),
) {
    companion object {
        const val DEFAULT_DURATION_MILLIS = 90L * 60 * 1000 // 1.5 hours
        const val ALARM_MINUTES_BEFORE = 30

        private const val DEPARTURE_ALARM_LEAD_MINUTES = 5

        /**
         * Event for a planned visit. With a [departure] the first description line is the departure
         * text and a reminder fires shortly before leaving; without one: today's single 30-minute alarm.
         */
        fun forVisit(visit: PlannedVisit, departure: DeparturePlan?, timeZone: TimeZone): CalendarEventDetails {
            val start = visit.startEpochMillis
            val alarms = if (departure == null) {
                listOf(ALARM_MINUTES_BEFORE)
            } else {
                val untilLeave = ((start - departure.leaveAtEpochMillis) / 60_000L).toInt()
                listOf(untilLeave + DEPARTURE_ALARM_LEAD_MINUTES, ALARM_MINUTES_BEFORE).distinct()
            }
            val local = Instant.fromEpochMilliseconds(start).toLocalDateTime(timeZone)
            val timeText = "${local.monthNumber}月${local.dayOfMonth}日 ${local.hour}:${local.minute.toString().padStart(2, '0')}"
            return CalendarEventDetails(
                title = "餐廳用餐：${visit.restaurantName} (${visit.partySize}位)",
                location = visit.address?.takeIf { it.isNotBlank() },
                description = buildString {
                    departure?.let { appendLine(it.text) }
                    appendLine("用餐時間：$timeText")
                    append("人數：${visit.partySize}位")
                },
                startEpochMillis = start,
                endEpochMillis = start + DEFAULT_DURATION_MILLIS,
                alarmMinutesBefore = alarms,
            )
        }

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
