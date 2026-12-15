package com.example.teasteassement.feature.chat.data.remote.places

import kotlinx.serialization.Serializable

// Google Places API (New) — https://developers.google.com/maps/documentation/places/web-service/text-search

@Serializable
data class SearchTextRequest(
    val textQuery: String,
    val maxResultCount: Int = 1,
    val languageCode: String = "zh-HK",
    val regionCode: String = "CA",
    val locationBias: LocationBiasDto,
)

@Serializable
data class LocationBiasDto(val circle: CircleDto)

@Serializable
data class CircleDto(val center: LatLngDto, val radius: Double)

@Serializable
data class LatLngDto(val latitude: Double, val longitude: Double)

@Serializable
data class SearchTextResponse(val places: List<PlaceDto> = emptyList())

@Serializable
data class PlaceDto(
    val id: String? = null,
    val displayName: LocalizedTextDto? = null,
    val formattedAddress: String? = null,
    val location: LatLngDto? = null,
    val rating: Double? = null,
    val userRatingCount: Int? = null,
    /** e.g. "PRICE_LEVEL_MODERATE". */
    val priceLevel: String? = null,
    val websiteUri: String? = null,
    /** e.g. "(604) 555-0123". */
    val nationalPhoneNumber: String? = null,
    val currentOpeningHours: OpeningHoursDto? = null,
    val photos: List<PlacePhotoDto> = emptyList(),
    val reviews: List<PlaceReviewDto> = emptyList(),
)

@Serializable
data class LocalizedTextDto(val text: String? = null, val languageCode: String? = null)

@Serializable
data class PlacePhotoDto(val name: String)

@Serializable
data class PlaceReviewDto(
    val rating: Double? = null,
    val text: LocalizedTextDto? = null,
    val originalText: LocalizedTextDto? = null,
    val relativePublishTimeDescription: String? = null,
    val authorAttribution: AuthorAttributionDto? = null,
)

@Serializable
data class AuthorAttributionDto(val displayName: String? = null)

@Serializable
data class OpeningHoursDto(
    val openNow: Boolean? = null,
    /** e.g. "星期一: 11:30–22:00" (localised by languageCode). */
    val weekdayDescriptions: List<String> = emptyList(),
    /** RFC 3339 UTC, e.g. "2026-12-15T06:30:00Z". */
    val nextCloseTime: String? = null,
    val nextOpenTime: String? = null,
)

@Serializable
data class PhotoMediaResponse(val photoUri: String? = null)
