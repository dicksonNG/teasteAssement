package com.example.teasteassement.feature.transit.domain.repository

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.domain.model.StationProximity
import com.example.teasteassement.feature.transit.domain.model.TransitEstimate
import kotlin.time.Instant

interface TransitPlanner {
    /** Never throws. null = no sensible transit option (caller shows the distance pill). */
    suspend fun estimate(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant? = null): TransitEstimate?

    /** Nearest SkyTrain station within walking range, or null. Offline, never throws. */
    fun nearestStation(point: GeoPoint): StationProximity?
}
