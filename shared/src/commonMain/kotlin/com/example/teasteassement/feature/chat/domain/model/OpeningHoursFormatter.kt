package com.example.teasteassement.feature.chat.domain.model

import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Cantonese opening-status text from Google Places' currentOpeningHours. Pure & testable. */
object OpeningHoursFormatter {

    /**
     * - open, closes 22:30            → "營業中 · 22:30 打烊"
     * - closed, opens 11:30 today     → "休息中 · 11:30 開門"
     * - closed, opens another day     → "休息中 · 星期二 11:30 開門"
     * - no times known                → "營業中" / "休息中"
     */
    fun statusText(
        isOpenNow: Boolean,
        nextCloseTime: Instant?,
        nextOpenTime: Instant?,
        now: Instant,
        timeZone: TimeZone,
    ): String {
        val today = now.toLocalDateTime(timeZone).date
        return if (isOpenNow) {
            nextCloseTime?.let { "營業中 · ${hhmm(it, timeZone)} 打烊" } ?: "營業中"
        } else {
            nextOpenTime?.let { open ->
                val local = open.toLocalDateTime(timeZone)
                val day = if (local.date == today) "" else "${WEEKDAYS[local.date.dayOfWeek.isoDayNumber - 1]} "
                "休息中 · $day${hhmm(open, timeZone)} 開門"
            } ?: "休息中"
        }
    }

    /** Open/closed is only trustworthy for a while after it was fetched. */
    fun isFresh(checkedAtMillis: Long?, nowMillis: Long): Boolean =
        checkedAtMillis != null && nowMillis - checkedAtMillis in 0..FRESH_FOR_MILLIS

    private fun hhmm(instant: Instant, timeZone: TimeZone): String {
        val t = instant.toLocalDateTime(timeZone)
        return "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
    }

    const val FRESH_FOR_MILLIS = 60L * 60 * 1000 // 1 hour
    private val WEEKDAYS = listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")
}
