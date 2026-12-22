package com.example.teasteassement.feature.transit.domain

import com.example.teasteassement.feature.transit.domain.model.StationProximity
import com.example.teasteassement.feature.transit.domain.model.TransitEstimate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

object TransitTextFormatter {
    /** "SkyTrain 約 25 分鐘，唔使轉車" / "SkyTrain 約 32 分鐘，轉 1 次車". */
    fun cardText(estimate: TransitEstimate): String {
        val transfer = if (estimate.transfers <= 0) "唔使轉車" else "轉 ${estimate.transfers} 次車"
        return "SkyTrain 約 ${estimate.totalMinutes} 分鐘，$transfer"
    }

    /** "近 Metrotown 站 · 行 6 分鐘". */
    fun stationText(proximity: StationProximity): String =
        "近 ${proximity.station.name} 站 · 行 ${proximity.walkMinutes} 分鐘"

    /** "6:25 出門搭 Expo Line（約 35 分鐘）". */
    fun departureText(leaveAt: Instant, estimate: TransitEstimate, timeZone: TimeZone): String {
        val time = leaveAt.toLocalDateTime(timeZone)
        val clock = "${time.hour}:${time.minute.toString().padStart(2, '0')}"
        val lines = estimate.lines.distinct().joinToString(" 轉 ") { it.displayName }.ifEmpty { "SkyTrain" }
        return "$clock 出門搭 $lines（約 ${estimate.totalMinutes} 分鐘）"
    }
}
