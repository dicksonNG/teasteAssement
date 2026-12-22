package com.example.teasteassement.feature.chat.data.enrichment

import com.example.teasteassement.core.common.AppLog
import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.chat.data.geocoding.MetroVancouverBounds
import com.example.teasteassement.feature.chat.data.remote.places.GooglePlacesApi
import com.example.teasteassement.feature.chat.data.remote.places.OpeningHoursDto
import com.example.teasteassement.feature.chat.data.remote.places.PlaceDto
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.OpeningHoursFormatter
import com.example.teasteassement.feature.chat.domain.model.PlaceReview
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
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
 * The single Google Places lookup per restaurant, run when the detail screen opens:
 * photos (max 3), rating, reviews, opening hours, website, phone, price level.
 */
class PlaceDetailEnricher(
    private val placesApi: GooglePlacesApi,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock = Clock.System,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) {
    val isEnabled: Boolean get() = placesApi.isEnabled

    /** Returns the merged card, or null when Places is disabled, times out, finds nothing or fails. */
    suspend fun fetch(restaurant: RestaurantCardInfo): RestaurantCardInfo? = withContext(ioDispatcher) {
        if (!placesApi.isEnabled) return@withContext null
        withTimeoutOrNull(PLACES_TIMEOUT_MILLIS) {
            suspendRunCatching { enrichWithPlaces(restaurant) }
                .onFailure { AppLog.d("PlaceDetailEnricher: Places lookup failed: ${it.message?.take(160)}") }
                .getOrNull()
        }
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
        const val MAX_PHOTOS = 3
        const val MAX_REVIEWS = 3
    }
}
