package com.example.teasteassement.feature.chat.data.geocoding

import com.example.teasteassement.core.location.MetroVancouverBounds
import com.example.teasteassement.feature.chat.domain.model.GeoMatch
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.CoreLocation.CLCircularRegion
import platform.CoreLocation.CLGeocoder
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.CoreLocation.CLPlacemark
import kotlin.coroutines.resume

actual class PlatformAddressVerifier : AddressVerifier {

    @OptIn(ExperimentalForeignApi::class)
    actual override suspend fun geocode(query: String): GeoMatch? = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val geocoder = CLGeocoder()
            val region = CLCircularRegion(
                center = CLLocationCoordinate2DMake(MetroVancouverBounds.CENTER_LAT, MetroVancouverBounds.CENTER_LNG),
                radius = MetroVancouverBounds.RADIUS_METERS,
                identifier = "metro-vancouver",
            )
            geocoder.geocodeAddressString(query, inRegion = region) { placemarks, _ ->
                val placemark = placemarks?.firstOrNull() as? CLPlacemark
                val match = placemark?.location?.coordinate?.useContents {
                    // thoroughfare (street name) is null for city/area-level matches.
                    GeoMatch(GeoPoint(latitude, longitude), isStreetLevel = !placemark.thoroughfare.isNullOrBlank())
                }
                if (cont.isActive) cont.resume(match)
            }
            cont.invokeOnCancellation { geocoder.cancelGeocode() }
        }
    }
}
