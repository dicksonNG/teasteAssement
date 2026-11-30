package com.example.teasteassement.feature.chat.data.geocoding

import com.example.teasteassement.feature.chat.domain.model.GeoMatch
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier

/** Platform geocoder: Android `android.location.Geocoder`, iOS `CLGeocoder`. */
expect class PlatformAddressVerifier : AddressVerifier {
    override suspend fun geocode(query: String): GeoMatch?
}

/** Rough Metro Vancouver bounding box used to bias lookups and reject far-away matches. */
internal object MetroVancouverBounds {
    const val SOUTH = 48.95
    const val WEST = -123.35
    const val NORTH = 49.50
    const val EAST = -122.20
    const val CENTER_LAT = 49.25
    const val CENTER_LNG = -122.95
    const val RADIUS_METERS = 45_000.0

    fun contains(point: GeoPoint): Boolean =
        point.latitude in SOUTH..NORTH && point.longitude in WEST..EAST
}
