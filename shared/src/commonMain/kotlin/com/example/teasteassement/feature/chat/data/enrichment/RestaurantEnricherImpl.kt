package com.example.teasteassement.feature.chat.data.enrichment

import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.chat.data.geocoding.MetroVancouverBounds
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.model.TransitHint
import com.example.teasteassement.feature.chat.domain.model.calculateDistanceKm
import com.example.teasteassement.feature.chat.domain.model.formatDistanceAndDriveTime
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier
import com.example.teasteassement.feature.chat.domain.repository.RestaurantEnricher
import com.example.teasteassement.feature.transit.domain.TransitTextFormatter
import com.example.teasteassement.feature.transit.domain.model.EstimateSource
import com.example.teasteassement.feature.transit.domain.repository.TransitPlanner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Chat-card enrichment. Cards NEVER call Google Places (cost): Places runs once when the
 * detail screen opens ([PlaceDetailEnricher]).
 *
 * 1. Device/OSM geocoder on the AI address, then on name + district -> coordinates + verification.
 *    A match only counts as verified when it falls inside Metro Vancouver.
 * 2. With coordinates: distance text (needs the user's location) and an offline SkyTrain
 *    [TransitHint]. Without a user location only the "near X station" text is set.
 */
class RestaurantEnricherImpl(
    private val addressVerifier: AddressVerifier,
    private val offlinePlanner: TransitPlanner,
    private val ioDispatcher: CoroutineDispatcher,
) : RestaurantEnricher {

    override suspend fun enrich(restaurant: RestaurantCardInfo, userLocation: GeoPoint?): RestaurantCardInfo =
        withContext(ioDispatcher) {
            val enriched = withTimeoutOrNull(GEOCODER_TIMEOUT_MILLIS) { enrichWithGeocoder(restaurant) }
                ?: restaurant
            enriched.withDistanceFrom(userLocation)
        }

    private suspend fun RestaurantCardInfo.withDistanceFrom(user: GeoPoint?): RestaurantCardInfo {
        val lat = latitude ?: return this
        val lng = longitude ?: return this
        val point = GeoPoint(lat, lng)
        val withDistance = if (user == null) {
            this
        } else {
            copy(distanceText = formatDistanceAndDriveTime(calculateDistanceKm(user, point)))
        }
        return withDistance.copy(transit = transitHint(user, point))
    }

    /**
     * Full hint (ride estimate + station text) when a route exists; station-only hint
     * (text = "近 X 站 · 行 N 分鐘", totalMinutes = walk minutes, 0 transfers) when we only
     * know the restaurant is near a station; null when neither applies (UI shows the distance pill).
     */
    private suspend fun transitHint(user: GeoPoint?, restaurant: GeoPoint): TransitHint? =
        suspendRunCatching {
            val proximity = offlinePlanner.nearestStation(restaurant)
            val stationText = proximity?.let(TransitTextFormatter::stationText)
            val estimate = user?.let { offlinePlanner.estimate(it, restaurant) }
            when {
                estimate != null -> TransitHint(
                    text = TransitTextFormatter.cardText(estimate),
                    stationText = stationText,
                    totalMinutes = estimate.totalMinutes,
                    transfers = estimate.transfers,
                    lines = estimate.lines,
                    source = estimate.source,
                )
                proximity != null -> TransitHint(
                    text = stationText.orEmpty(),
                    stationText = stationText,
                    totalMinutes = proximity.walkMinutes,
                    transfers = 0,
                    lines = proximity.station.lines.toList(),
                    source = EstimateSource.OFFLINE_SKYTRAIN,
                )
                else -> null
            }
        }.getOrNull()

    private suspend fun enrichWithGeocoder(restaurant: RestaurantCardInfo): RestaurantCardInfo {
        val queries = listOfNotNull(
            restaurant.address?.takeIf { it.isNotBlank() },
            "${restaurant.name}, ${restaurant.district}, BC, Canada",
        )
        for (query in queries) {
            // A city-level hit (e.g. just "Coquitlam") doesn't prove the restaurant exists.
            val point = suspendRunCatching { addressVerifier.geocode(query) }.getOrNull()
                ?.takeIf { it.isStreetLevel }
                ?.point
                ?.takeIf(MetroVancouverBounds::contains)
                ?: continue
            return restaurant.copy(
                latitude = point.latitude,
                longitude = point.longitude,
                isAddressVerified = true,
            )
        }
        return restaurant
    }

    private companion object {
        const val GEOCODER_TIMEOUT_MILLIS = 5_000L
    }
}
