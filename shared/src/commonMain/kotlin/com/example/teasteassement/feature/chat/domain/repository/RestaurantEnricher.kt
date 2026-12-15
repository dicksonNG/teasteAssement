package com.example.teasteassement.feature.chat.domain.repository

import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo

/**
 * Verifies AI-suggested restaurants against real place data (coordinates, and optionally
 * photos / ratings / reviews). Never throws: on failure the input is returned unverified.
 */
interface RestaurantEnricher {
    /** @param userLocation when known, the result's distanceText is filled in. */
    suspend fun enrich(restaurant: RestaurantCardInfo, userLocation: GeoPoint? = null): RestaurantCardInfo
}
