package com.example.teasteassement.feature.transit.domain

import com.example.teasteassement.feature.transit.domain.model.OriginKind
import com.example.teasteassement.feature.transit.domain.model.ResolvedOrigin
import com.example.teasteassement.feature.transit.domain.model.StationProximity
import com.example.teasteassement.feature.transit.domain.model.TransitEstimate
import com.example.teasteassement.feature.transit.domain.model.TransitLine
import com.example.teasteassement.feature.transit.domain.model.TransitOption
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

object TransitTextFormatter {
    /** "SkyTrain 約 25 分鐘，唔使轉車" / "SkyTrain 約 32 分鐘，轉 1 次車". */
    fun cardText(estimate: TransitEstimate): String {
        val transfer = if (estimate.transfers <= 0) "唔使轉車" else "轉 ${estimate.transfers} 次車"
        val towards = estimate.expoDirection?.let { "，往 ${it.terminus}" }.orEmpty()
        return "SkyTrain 約 ${estimate.totalMinutes} 分鐘，$transfer$towards"
    }

    /** "Expo Line（往 Production Way–University）" / "Expo Line 轉 Canada Line"; the direction tags the first Expo leg. */
    fun linesText(estimate: TransitEstimate): String {
        val direction = estimate.expoDirection
        return estimate.lines.distinct().joinToString(" 轉 ") {
            if (it == TransitLine.EXPO && direction != null) "${it.displayName}（往 ${direction.terminus}）" else it.displayName
        }.ifEmpty { "SkyTrain" }
    }

    /** "近 Metrotown 站 · 行 6 分鐘". */
    fun stationText(proximity: StationProximity): String =
        "近 ${proximity.station.name} 站 · 行 ${proximity.walkMinutes} 分鐘"

    /** "行路約 8 分鐘，唔使搭車". */
    fun walkText(option: TransitOption.WalkOnly): String = "行路約 ${option.walkMinutes} 分鐘，唔使搭車"

    /** Ride: "6:25 出門搭 Expo Line（約 35 分鐘）"; walk: "6:15 出門行路去（約 8 分鐘）". */
    fun departureText(leaveAt: Instant, option: TransitOption, timeZone: TimeZone): String {
        val time = leaveAt.toLocalDateTime(timeZone)
        val clock = "${time.hour}:${time.minute.toString().padStart(2, '0')}"
        return when (option) {
            is TransitOption.Ride -> {
                "$clock 出門搭 ${linesText(option.estimate)}（約 ${option.estimate.totalMinutes} 分鐘）"
            }
            is TransitOption.WalkOnly -> "$clock 出門行路去（約 ${option.walkMinutes} 分鐘）"
            is TransitOption.Unavailable -> ""
        }
    }

    /** "由目前位置計" / "由屋企（Coquitlam Central）計". */
    fun originText(origin: ResolvedOrigin): String = when (origin.kind) {
        OriginKind.CURRENT_LOCATION -> "由目前位置計"
        OriginKind.HOME_AREA -> "由屋企（${origin.label}）計"
    }
}
