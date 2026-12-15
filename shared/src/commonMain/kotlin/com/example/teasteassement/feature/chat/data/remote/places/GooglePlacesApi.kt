package com.example.teasteassement.feature.chat.data.remote.places

import com.example.teasteassement.feature.chat.data.geocoding.MetroVancouverBounds
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody

/**
 * Optional Google Places API (New) client. Disabled when [apiKey] is blank.
 * The key is always sent as a header, never in a URL, so it can't leak into logs,
 * Room rows or Coil's image cache.
 */
class GooglePlacesApi(
    private val httpClient: HttpClient,
    private val apiKey: String,
) {
    val isEnabled: Boolean get() = apiKey.isNotBlank()

    suspend fun findPlace(textQuery: String): PlaceDto? =
        httpClient.post("$BASE_URL/places:searchText") {
            header(API_KEY_HEADER, apiKey)
            header(FIELD_MASK_HEADER, SEARCH_FIELD_MASK)
            setBody(
                SearchTextRequest(
                    textQuery = textQuery,
                    locationBias = LocationBiasDto(
                        CircleDto(
                            center = LatLngDto(MetroVancouverBounds.CENTER_LAT, MetroVancouverBounds.CENTER_LNG),
                            radius = MetroVancouverBounds.RADIUS_METERS,
                        ),
                    ),
                ),
            )
        }.body<SearchTextResponse>().places.firstOrNull()

    /**
     * Resolves a photo resource name to a short-lived public image URL
     * (`skipHttpRedirect=true` returns JSON instead of redirecting), so no key ends up in the URL.
     */
    suspend fun photoUri(photoName: String, maxWidthPx: Int = 800): String? =
        httpClient.get("$BASE_URL/$photoName/media") {
            header(API_KEY_HEADER, apiKey)
            parameter("maxWidthPx", maxWidthPx)
            parameter("skipHttpRedirect", true)
        }.body<PhotoMediaResponse>().photoUri

    private companion object {
        const val BASE_URL = "https://places.googleapis.com/v1"
        const val API_KEY_HEADER = "X-Goog-Api-Key"
        const val FIELD_MASK_HEADER = "X-Goog-FieldMask"
        const val SEARCH_FIELD_MASK =
            "places.id,places.displayName,places.formattedAddress,places.location," +
                "places.rating,places.userRatingCount,places.priceLevel,places.photos,places.reviews," +
                "places.websiteUri,places.nationalPhoneNumber,places.currentOpeningHours"
    }
}
