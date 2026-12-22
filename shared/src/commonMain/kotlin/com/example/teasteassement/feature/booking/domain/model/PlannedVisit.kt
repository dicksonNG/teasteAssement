package com.example.teasteassement.feature.booking.domain.model

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.domain.model.TransitEstimate

data class PlannedVisit(
    val restaurantName: String,
    val address: String?,
    val destination: GeoPoint?,
    val partySize: Int,
    val startEpochMillis: Long,
)

enum class DepartureOrigin { HOME_AREA, CURRENT_LOCATION }

data class DeparturePlan(
    val leaveAtEpochMillis: Long,
    val text: String,
    val estimate: TransitEstimate,
    val origin: DepartureOrigin,
    val originLabel: String,
)
