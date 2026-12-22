package com.example.teasteassement.feature.booking.domain.model

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.domain.model.OriginKind
import com.example.teasteassement.feature.transit.domain.model.TransitOption

data class PlannedVisit(
    val restaurantName: String,
    val address: String?,
    val destination: GeoPoint?,
    val partySize: Int,
    val startEpochMillis: Long,
)

data class DeparturePlan(
    val leaveAtEpochMillis: Long,
    val text: String,
    /** Ride or WalkOnly (never Unavailable). */
    val option: TransitOption,
    val origin: OriginKind,
    val originLabel: String,
)
