package com.example.teasteassement.feature.chat.domain.repository

import com.example.teasteassement.feature.chat.domain.model.GeoPoint

/**
 * The user's current position (Android: FusedLocationProviderClient, iOS: CoreLocation).
 * Never throws and never asks twice: returns null when permission is missing, location is off,
 * or no fix arrives in time.
 */
interface LocationProvider {
    suspend fun getCurrentLocation(): GeoPoint?
}
