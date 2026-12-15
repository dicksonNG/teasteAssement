package com.example.teasteassement.feature.chat.data.enrichment

import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.chat.data.geocoding.MetroVancouverBounds
import com.example.teasteassement.feature.chat.data.remote.places.GooglePlacesApi
import com.example.teasteassement.feature.chat.data.remote.places.PlaceDto
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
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
import kotlin.math.roundToInt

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
) : RestaurantEnricher {

    override suspend fun enrich(restaurant: RestaurantCardInfo): RestaurantCardInfo =
        withContext(ioDispatcher) {
            withTimeoutOrNull(ENRICH_TIMEOUT_MILLIS) {
                val viaPlaces = if (placesApi.isEnabled) {
                    suspendRunCatching { enrichWithPlaces(restaurant) }
                        .onFailure { println("RestaurantEnricher: Places lookup failed: ${it.message?.take(160)}") }
                        .getOrNull()
                } else {
                    null
                }
                viaPlaces ?: enrichWithGeocoder(restaurant)
            } ?: restaurant
        }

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
        )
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
        const val ENRICH_TIMEOUT_MILLIS = 10_000L
        const val MAX_PHOTOS = 5
        const val MAX_REVIEWS = 3
    }
}
