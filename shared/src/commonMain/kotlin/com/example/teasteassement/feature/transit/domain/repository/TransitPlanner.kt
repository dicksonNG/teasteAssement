package com.example.teasteassement.feature.transit.domain.repository

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.domain.model.StationProximity
import com.example.teasteassement.feature.transit.domain.model.TransitOption
import kotlin.time.Instant

interface TransitPlanner {
    /** Never throws. [TransitOption.Unavailable] when there is no sensible way to get there. */
    suspend fun plan(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant? = null): TransitOption

    /** Nearest SkyTrain station within walking range, or null. Offline, never throws. */
    fun nearestStation(point: GeoPoint): StationProximity?
}
