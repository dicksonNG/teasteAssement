package com.example.teasteassement.feature.chat.domain.repository

import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.transit.domain.model.ResolvedOrigin

/**
 * Verifies AI-suggested restaurants against real place data (coordinates, and optionally
 * photos / ratings / reviews). Never throws: on failure the input is returned unverified.
 */
interface RestaurantEnricher {
    /** @param origin when known, the result's distanceText and transit hint are computed from it. */
    suspend fun enrich(restaurant: RestaurantCardInfo, origin: ResolvedOrigin? = null): RestaurantCardInfo
}
