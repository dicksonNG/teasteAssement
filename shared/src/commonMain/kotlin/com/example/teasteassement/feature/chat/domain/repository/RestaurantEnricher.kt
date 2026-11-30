package com.example.teasteassement.feature.chat.domain.repository

import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo

/**
 * Verifies AI-suggested restaurants against real place data (coordinates, and optionally
 * photos / ratings / reviews). Never throws: on failure the input is returned unverified.
 */
interface RestaurantEnricher {
    suspend fun enrich(restaurant: RestaurantCardInfo): RestaurantCardInfo
}
