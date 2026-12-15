package com.example.teasteassement.feature.chat.domain.model

data class ChatMessage(
    val id: Long,
    val author: MessageAuthor,
    val text: String,
    /** Structured restaurant suggestions; empty for user messages or chit-chat replies. */
    val restaurants: List<RestaurantCardInfo> = emptyList(),
    val timestampMillis: Long,
)

enum class MessageAuthor {
    USER,
    ASSISTANT,
}

/**
 * A restaurant suggestion. AI-generated fields are enriched after the reply arrives:
 * coordinates come from the platform geocoder (or Google Places), and Places-only fields
 * ([photoUrls], [googleRating], [reviews]) stay empty when no Places key is configured.
 */
data class RestaurantCardInfo(
    val name: String,
    val cuisine: String,
    /** Metro Vancouver city / neighbourhood, e.g. "Richmond", "Burnaby (Metrotown)". */
    val district: String,
    /** Full street address (verified/normalised when Places resolves it). */
    val address: String? = null,
    /** Per-person CAD price hint, e.g. "$20–$35 CAD". */
    val priceRange: String? = null,
    /** AI-estimated rating out of 5. */
    val rating: Double? = null,
    val signatureDishes: List<String> = emptyList(),
    /** Short Cantonese summary of what diners love. */
    val reviewSummary: String? = null,
    /** Why this place suits the user's taste profile, in Cantonese. */
    val reason: String? = null,
    // ---- Enrichment ----
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isAddressVerified: Boolean = false,
    val photoUrls: List<String> = emptyList(),
    val googleRating: Double? = null,
    val googleRatingCount: Int? = null,
    /** Google price level 0 (free) – 4 (very expensive). */
    val googlePriceLevel: Int? = null,
    /** Official website from Google Places (never AI-generated). */
    val websiteUri: String? = null,
    /** Local-format phone number from Google Places (never AI-generated). */
    val phoneNumber: String? = null,
    val reviews: List<PlaceReview> = emptyList(),
    // ---- Opening hours (Google Places) & distance ----
    /** Null when unknown (no Places data). */
    val isOpenNow: Boolean? = null,
    /** e.g. "營業中 · 22:30 打烊", "休息中 · 11:30 開門". */
    val openingStatusText: String? = null,
    /** One line per weekday, as Places returns them. */
    val weeklyHours: List<String> = emptyList(),
    /** When [isOpenNow] was fetched; the UI hides stale open/closed badges. */
    val openingCheckedAtMillis: Long? = null,
    /** "2.4 km · 開車約 6 分鐘", measured from where the user was when they asked. */
    val distanceText: String? = null,
) {
    val hasCoordinates: Boolean get() = latitude != null && longitude != null

    /** Best location hint for an external maps search. */
    val mapsLocation: String
        get() = address ?: "$district, BC"
}

data class PlaceReview(
    val authorName: String,
    val rating: Int?,
    val text: String,
    val relativeTime: String?,
)

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
)

/**
 * A geocoder hit. [isStreetLevel] is false when only a city / area matched
 * (e.g. "Coquitlam" for an unknown restaurant), which must not count as verified.
 */
data class GeoMatch(
    val point: GeoPoint,
    val isStreetLevel: Boolean,
)
