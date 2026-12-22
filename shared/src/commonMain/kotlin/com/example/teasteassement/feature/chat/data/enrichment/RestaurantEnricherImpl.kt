package com.example.teasteassement.feature.chat.data.enrichment

import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.core.location.MetroVancouverBounds
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.HintMode
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.model.TransitHint
import com.example.teasteassement.feature.chat.domain.model.calculateDistanceKm
import com.example.teasteassement.feature.chat.domain.model.formatDistanceAndDriveTime
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier
import com.example.teasteassement.feature.chat.domain.repository.RestaurantEnricher
import com.example.teasteassement.feature.transit.domain.TransitTextFormatter
import com.example.teasteassement.feature.transit.domain.model.EstimateSource
import com.example.teasteassement.feature.transit.domain.model.ResolvedOrigin
import com.example.teasteassement.feature.transit.domain.model.TransitOption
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

    override suspend fun enrich(restaurant: RestaurantCardInfo, origin: ResolvedOrigin?): RestaurantCardInfo =
        withContext(ioDispatcher) {
            val enriched = withTimeoutOrNull(GEOCODER_TIMEOUT_MILLIS) { enrichWithGeocoder(restaurant) }
                ?: restaurant
            enriched.withDistanceFrom(origin)
        }

    /** Distance and transit are both measured from the same [origin]. */
    private suspend fun RestaurantCardInfo.withDistanceFrom(origin: ResolvedOrigin?): RestaurantCardInfo {
        val lat = latitude ?: return this
        val lng = longitude ?: return this
        val point = GeoPoint(lat, lng)
        val withDistance = if (origin == null) {
            this
        } else {
            copy(distanceText = formatDistanceAndDriveTime(calculateDistanceKm(origin.point, point)))
        }
        return withDistance.copy(transit = transitHint(origin, point))
    }

    /**
     * RIDE: SkyTrain estimate. WALK: walking beats riding (text = walkText). STATION_ONLY: no usable trip
     * but the restaurant is near a station (text = "近 X 站 · 行 N 分鐘", totalMinutes = the walk to that
     * station, NOT a trip time). Null when nothing applies (UI shows the distance pill).
     */
    private suspend fun transitHint(origin: ResolvedOrigin?, restaurant: GeoPoint): TransitHint? =
        suspendRunCatching {
            val proximity = offlinePlanner.nearestStation(restaurant)
            val stationText = proximity?.let(TransitTextFormatter::stationText)
            val label = origin?.label
            val option = origin?.let { offlinePlanner.plan(it.point, restaurant) }
            when {
                option is TransitOption.Ride -> TransitHint(
                    text = TransitTextFormatter.cardText(option.estimate),
                    stationText = stationText,
                    totalMinutes = option.estimate.totalMinutes,
                    transfers = option.estimate.transfers,
                    lines = option.estimate.lines,
                    source = option.estimate.source,
                    mode = HintMode.RIDE,
                    originLabel = label,
                )
                option is TransitOption.WalkOnly -> TransitHint(
                    text = TransitTextFormatter.walkText(option),
                    stationText = stationText,
                    totalMinutes = option.walkMinutes,
                    transfers = 0,
                    lines = emptyList(),
                    source = EstimateSource.OFFLINE_SKYTRAIN,
                    mode = HintMode.WALK,
                    originLabel = label,
                )
                proximity != null -> TransitHint(
                    text = stationText.orEmpty(),
                    stationText = stationText,
                    totalMinutes = proximity.walkMinutes,
                    transfers = 0,
                    lines = proximity.station.lines.toList(),
                    source = EstimateSource.OFFLINE_SKYTRAIN,
                    mode = HintMode.STATION_ONLY,
                    originLabel = label,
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
