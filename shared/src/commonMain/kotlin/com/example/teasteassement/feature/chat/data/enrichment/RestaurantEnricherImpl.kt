package com.example.teasteassement.feature.chat.data.enrichment

import com.example.teasteassement.core.common.AppLog
import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.chat.data.geocoding.MetroVancouverBounds
import com.example.teasteassement.feature.chat.data.remote.places.GooglePlacesApi
import com.example.teasteassement.feature.chat.data.remote.places.OpeningHoursDto
import com.example.teasteassement.feature.chat.data.remote.places.PlaceDto
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.OpeningHoursFormatter
import com.example.teasteassement.feature.chat.domain.model.calculateDistanceKm
import com.example.teasteassement.feature.chat.domain.model.formatDistanceAndDriveTime
import com.example.teasteassement.feature.chat.domain.model.PlaceReview
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier
import com.example.teasteassement.feature.chat.domain.repository.RestaurantEnricher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.TimeZone
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * 1. Google Places (if a key is configured): real coordinates, formatted address,
 *    photos, Google rating and top reviews.
 * 2. Otherwise / on failure: platform geocoder on the AI address, then on name + district.
 * A match only counts as verified when it falls inside Metro Vancouver.
 */
class RestaurantEnricherImpl(
    private val addressVerifier: AddressVerifier,
    private val placesApi: GooglePlacesApi,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock = Clock.System,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) : RestaurantEnricher {

    override suspend fun enrich(restaurant: RestaurantCardInfo, userLocation: GeoPoint?): RestaurantCardInfo =
        withContext(ioDispatcher) {
            // Separate budgets: a hanging Places call must not starve the geocoder fallback.
            val viaPlaces = if (placesApi.isEnabled) {
                withTimeoutOrNull(PLACES_TIMEOUT_MILLIS) {
                    suspendRunCatching { enrichWithPlaces(restaurant) }
                        .onFailure { AppLog.d("RestaurantEnricher: Places lookup failed: ${it.message?.take(160)}") }
                        .getOrNull()
                } ?: null.also { AppLog.d("RestaurantEnricher: Places unavailable for ${restaurant.name}; using geocoder") }
            } else {
                null
            }
            val enriched = viaPlaces
                ?: withTimeoutOrNull(GEOCODER_TIMEOUT_MILLIS) { enrichWithGeocoder(restaurant) }
                ?: restaurant
            enriched.withDistanceFrom(userLocation)
        }

    private fun RestaurantCardInfo.withDistanceFrom(user: GeoPoint?): RestaurantCardInfo {
        val lat = latitude ?: return this
        val lng = longitude ?: return this
        if (user == null) return this
        return copy(distanceText = formatDistanceAndDriveTime(calculateDistanceKm(user, GeoPoint(lat, lng))))
    }

    private fun RestaurantCardInfo.withOpeningHours(hours: OpeningHoursDto?): RestaurantCardInfo {
        val openNow = hours?.openNow ?: return copy(weeklyHours = hours?.weekdayDescriptions.orEmpty())
        val now = clock.now()
        return copy(
            isOpenNow = openNow,
            openingStatusText = OpeningHoursFormatter.statusText(
                isOpenNow = openNow,
                nextCloseTime = hours.nextCloseTime?.toInstantOrNull(),
                nextOpenTime = hours.nextOpenTime?.toInstantOrNull(),
                now = now,
                timeZone = timeZone,
            ),
            weeklyHours = hours.weekdayDescriptions,
            openingCheckedAtMillis = now.toEpochMilliseconds(),
        )
    }

    private fun String.toInstantOrNull(): Instant? = runCatching { Instant.parse(this) }.getOrNull()

    private suspend fun enrichWithPlaces(restaurant: RestaurantCardInfo): RestaurantCardInfo? {
        val query = "${restaurant.name}, ${restaurant.address ?: restaurant.district}, BC"
        val place = placesApi.findPlace(query) ?: return null
        val point = place.location
            ?.let { GeoPoint(it.latitude, it.longitude) }
            ?.takeIf(MetroVancouverBounds::contains)
            ?: return null

        return restaurant.copy(
            address = place.formattedAddress ?: restaurant.address,
            latitude = point.latitude,
            longitude = point.longitude,
            isAddressVerified = true,
            photoUrls = resolvePhotos(place),
            googleRating = place.rating,
            googleRatingCount = place.userRatingCount,
            googlePriceLevel = place.priceLevel?.toPriceLevel(),
            websiteUri = place.websiteUri?.takeIf { it.isNotBlank() },
            phoneNumber = place.nationalPhoneNumber?.takeIf { it.isNotBlank() },
            reviews = place.reviews.take(MAX_REVIEWS).mapNotNull { review ->
                val text = (review.text ?: review.originalText)?.text?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                PlaceReview(
                    authorName = review.authorAttribution?.displayName ?: "Google 用戶",
                    rating = review.rating?.roundToInt(),
                    text = text,
                    relativeTime = review.relativePublishTimeDescription,
                )
            },
        ).withOpeningHours(place.currentOpeningHours)
    }

    private suspend fun resolvePhotos(place: PlaceDto): List<String> = coroutineScope {
        place.photos.take(MAX_PHOTOS)
            .map { photo -> async { suspendRunCatching { placesApi.photoUri(photo.name) }.getOrNull() } }
            .awaitAll()
            .filterNotNull()
    }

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

    private fun String.toPriceLevel(): Int? = when (this) {
        "PRICE_LEVEL_FREE" -> 0
        "PRICE_LEVEL_INEXPENSIVE" -> 1
        "PRICE_LEVEL_MODERATE" -> 2
        "PRICE_LEVEL_EXPENSIVE" -> 3
        "PRICE_LEVEL_VERY_EXPENSIVE" -> 4
        else -> null
    }

    private companion object {
        const val PLACES_TIMEOUT_MILLIS = 6_000L
        const val GEOCODER_TIMEOUT_MILLIS = 5_000L
        const val MAX_PHOTOS = 5
        const val MAX_REVIEWS = 3
    }
}
