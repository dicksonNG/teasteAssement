package com.example.teasteassement.feature.chat.data.geocoding

import com.example.teasteassement.feature.chat.domain.model.GeoMatch
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier

/** Platform geocoder: Android `android.location.Geocoder`, iOS `CLGeocoder`. */
expect class PlatformAddressVerifier : AddressVerifier {
    override suspend fun geocode(query: String): GeoMatch?
}
