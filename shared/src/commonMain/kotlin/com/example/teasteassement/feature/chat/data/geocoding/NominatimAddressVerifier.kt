package com.example.teasteassement.feature.chat.data.geocoding

import com.example.teasteassement.core.common.AppLog
import com.example.teasteassement.core.location.MetroVancouverBounds
import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.chat.domain.model.GeoMatch
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlin.time.Clock

/**
 * DEBUG-ONLY geocoder backed by OpenStreetMap Nominatim, used when the platform geocoder
 * is unavailable (Android emulators without Play Services).
 *
 * Follows the public usage policy (https://operations.osmfoundation.org/policies/nominatim/):
 * at most 1 request/second (serialised via [mutex]) and an identifying, non-personal User-Agent.
 * Not suitable for production traffic.
 */
class NominatimAddressVerifier(
    private val httpClient: HttpClient,
    private val clock: Clock,
) : AddressVerifier {

    private val mutex = Mutex()
    private var lastRequestMillis = 0L

    override suspend fun geocode(query: String): GeoMatch? = mutex.withLock {
        val wait = MIN_INTERVAL_MILLIS - (clock.now().toEpochMilliseconds() - lastRequestMillis)
        if (wait > 0) delay(wait)
        lastRequestMillis = clock.now().toEpochMilliseconds()

        suspendRunCatching {
            httpClient.get("https://nominatim.openstreetmap.org/search") {
                header("User-Agent", "TasteAssistant-dev/1.0 (KMP debug build)")
                parameter("q", query)
                parameter("format", "jsonv2")
                parameter("limit", 1)
                parameter("countrycodes", "ca")
                // viewbox = left,top,right,bottom; bounded=1 restricts results to it.
                parameter(
                    "viewbox",
                    "${MetroVancouverBounds.WEST},${MetroVancouverBounds.NORTH},${MetroVancouverBounds.EAST},${MetroVancouverBounds.SOUTH}",
                )
                parameter("bounded", 1)
            }.body<List<NominatimResult>>()
        }.onFailure { AppLog.d("NominatimAddressVerifier: lookup failed: ${it.message?.take(120)}") }
            .getOrNull()
            ?.firstOrNull()
            ?.let { result ->
                val lat = result.lat.toDoubleOrNull()
                val lon = result.lon.toDoubleOrNull()
                if (lat != null && lon != null) {
                    GeoMatch(GeoPoint(lat, lon), isStreetLevel = result.addresstype !in AREA_TYPES)
                } else {
                    null
                }
            }
            .also { AppLog.d("NominatimAddressVerifier: '$query' -> ${it ?: "no match"}") }
    }

    @Serializable
    private data class NominatimResult(val lat: String, val lon: String, val addresstype: String? = null)

    private companion object {
        const val MIN_INTERVAL_MILLIS = 1_100L
        val AREA_TYPES = setOf(
            "country", "state", "region", "province", "county", "municipality", "city", "town",
            "village", "hamlet", "suburb", "city_district", "district", "quarter", "neighbourhood", "postcode",
        )
    }
}
