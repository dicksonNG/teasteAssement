package com.example.teasteassement.feature.chat.data.local

import kotlinx.serialization.Serializable

/**
 * Persistence shape of a restaurant card, stored as JSON inside [ChatMessageEntity].
 * New fields must have defaults so rows written by older app versions still decode
 * (the table schema itself is unchanged, so no Room migration is required).
 */
@Serializable
data class RestaurantCardJson(
    val name: String,
    val cuisine: String,
    val district: String,
    val address: String? = null,
    val priceRange: String? = null,
    val rating: Double? = null,
    val signatureDishes: List<String> = emptyList(),
    val reviewSummary: String? = null,
    val reason: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isAddressVerified: Boolean = false,
    val photoUrls: List<String> = emptyList(),
    val googleRating: Double? = null,
    val googleRatingCount: Int? = null,
    val googlePriceLevel: Int? = null,
    val websiteUri: String? = null,
    val phoneNumber: String? = null,
    val reviews: List<PlaceReviewJson> = emptyList(),
    val isOpenNow: Boolean? = null,
    val openingStatusText: String? = null,
    val weeklyHours: List<String> = emptyList(),
    val openingCheckedAtMillis: Long? = null,
    val distanceText: String? = null,
)

@Serializable
data class PlaceReviewJson(
    val authorName: String,
    val rating: Int? = null,
    val text: String,
    val relativeTime: String? = null,
)
