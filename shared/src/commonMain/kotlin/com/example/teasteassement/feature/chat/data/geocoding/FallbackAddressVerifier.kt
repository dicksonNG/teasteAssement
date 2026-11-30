package com.example.teasteassement.feature.chat.data.geocoding

import com.example.teasteassement.feature.chat.domain.model.GeoMatch
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier

/**
 * Tries the platform geocoder first; only if it yields nothing (e.g. an Android emulator
 * without Google Play Services) does it ask [fallback].
 */
class FallbackAddressVerifier(
    private val primary: AddressVerifier,
    private val fallback: AddressVerifier,
) : AddressVerifier {
    override suspend fun geocode(query: String): GeoMatch? =
        primary.geocode(query) ?: fallback.geocode(query)
}
