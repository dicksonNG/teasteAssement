package com.example.teasteassement.feature.transit.domain.model

import com.example.teasteassement.core.location.GeoPoint

enum class TransitLine(val displayName: String) {
    EXPO("Expo Line"),
    MILLENNIUM("Millennium Line"),
    CANADA("Canada Line"),
}

/** The two Expo Line branches beyond Columbia; the Waterfront-Columbia trunk belongs to both. */
enum class ExpoBranch { KING_GEORGE, PRODUCTION_WAY }

/** Which way the Expo train is heading, for copy like 「往 Production Way–University」. */
enum class ExpoDirection(val terminus: String) {
    WATERFRONT("Waterfront"),
    KING_GEORGE("King George"),
    PRODUCTION_WAY("Production Way–University"),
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
    /** Direction of the first Expo leg; null when the trip has no Expo leg or the source cannot tell. */
    val expoDirection: ExpoDirection? = null,
)

data class StationProximity(val station: TransitStation, val walkMinutes: Int)

data class TransitConstraints(
    val nearSkyTrain: Boolean = false,
    val noTransfer: Boolean = false,
    val maxMinutes: Int? = null,
) {
    val isEmpty: Boolean get() = !nearSkyTrain && !noTransfer && maxMinutes == null
}

/** Outcome of planning a trip. Never an exception: callers always get one of these. */
sealed interface TransitOption {
    data class Ride(val estimate: TransitEstimate) : TransitOption
    data class WalkOnly(val walkMinutes: Int, val distanceMeters: Int) : TransitOption
    data class Unavailable(val reason: Reason) : TransitOption {
        enum class Reason { NO_STATION_NEAR_ORIGIN, NO_STATION_NEAR_DESTINATION, NO_ROUTE }
    }
}

enum class OriginKind { CURRENT_LOCATION, HOME_AREA }

enum class OriginChoice { AUTO, CURRENT_LOCATION, HOME_AREA }

/** [label] is "目前位置" or the home area name. */
data class ResolvedOrigin(val point: GeoPoint, val kind: OriginKind, val label: String)
