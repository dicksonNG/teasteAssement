package com.example.teasteassement.feature.transit.domain.model

import com.example.teasteassement.core.location.GeoPoint

enum class TransitLine(val displayName: String) {
    EXPO("Expo Line"),
    MILLENNIUM("Millennium Line"),
    CANADA("Canada Line"),
}

data class TransitStation(
    val id: String,
    val name: String,
    val lines: Set<TransitLine>,
    val point: GeoPoint,
)

enum class EstimateSource { OFFLINE_SKYTRAIN, LIVE_ROUTING }

data class TransitEstimate(
    val totalMinutes: Int,
    val walkToStationMinutes: Int,
    val rideMinutes: Int,
    val walkFromStationMinutes: Int,
    val transfers: Int,
    val boardStation: TransitStation?,
    val alightStation: TransitStation?,
    /** Riding order. */
    val lines: List<TransitLine>,
    /** LIVE routing only. */
    val summary: String?,
    val source: EstimateSource,
)

data class StationProximity(val station: TransitStation, val walkMinutes: Int)

data class TransitConstraints(
    val nearSkyTrain: Boolean = false,
    val noTransfer: Boolean = false,
    val maxMinutes: Int? = null,
) {
    val isEmpty: Boolean get() = !nearSkyTrain && !noTransfer && maxMinutes == null
}
