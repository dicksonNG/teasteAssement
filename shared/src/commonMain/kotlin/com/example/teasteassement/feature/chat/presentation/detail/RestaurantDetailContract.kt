package com.example.teasteassement.feature.chat.presentation.detail

import androidx.compose.runtime.Immutable

@Immutable
sealed interface RestaurantDetailUiState {
    data object Loading : RestaurantDetailUiState
    data object NotFound : RestaurantDetailUiState
    data class Content(
        val restaurant: RestaurantDetailUi,
        val isHoursExpanded: Boolean = false,
        /** Places data (hours, reviews, photos) is being fetched: show an inline loading state. */
        val isPlaceLoading: Boolean = false,
    ) : RestaurantDetailUiState
}

@Immutable
data class RestaurantDetailUi(
    val name: String,
    val cuisine: String,
    val district: String,
    val address: String?,
    val isAddressVerified: Boolean,
    val latitude: Double?,
    val longitude: Double?,
    val priceRange: String?,
    /** Google price level as "$" – "$$$$", or "免費". */
    val googlePriceLabel: String?,
    val ratingLabel: String?,
    /** e.g. "Google 評分（1,234 則）" or "AI 估計". */
    val ratingSource: String?,
    val signatureDishes: List<String>,
    val reviewSummary: String?,
    val reason: String?,
    val photoUrls: List<String>,
    val reviews: List<ReviewUi>,
    val mapsLocation: String,
    val hasGoogleData: Boolean,
    val booking: BookingUi,
    val openStatus: com.example.teasteassement.feature.chat.presentation.OpenStatusUi? = null,
    val distanceText: String? = null,
    val weeklyHours: List<String> = emptyList(),
    val transit: TransitDetailUi? = null,
) {
    val hasCoordinates: Boolean get() = latitude != null && longitude != null
}

@Immutable
data class TransitDetailUi(
    /** e.g. "SkyTrain 約 25 分鐘，唔使轉車". */
    val estimateText: String,
    /** e.g. "近 Metrotown 站 · 行 6 分鐘". */
    val stationText: String?,
    /** The alerts button is hidden while there is no URL to open. */
    val showAlertsButton: Boolean,
)

@Immutable
data class BookingUi(
    /** e.g. "前往官網訂座" or "喺 OpenTable 搜尋訂位". */
    val primaryLabel: String,
    /** Short explanation under the button. */
    val hint: String,
    /** Phone number as shown to the user, e.g. "(604) 555-0123"; null hides the call button. */
    val phoneDisplay: String?,
)

@Immutable
data class ReviewUi(
    val author: String,
    /** 0–5 from Google; drawn as star icons. */
    val starCount: Int?,
    val text: String,
    val relativeTime: String?,
)

sealed interface RestaurantDetailUiEvent {
    data object BackClicked : RestaurantDetailUiEvent
    data object OpenInMapsClicked : RestaurantDetailUiEvent
    data object NavigateClicked : RestaurantDetailUiEvent
    data object BookTableClicked : RestaurantDetailUiEvent
    data object CallToBookClicked : RestaurantDetailUiEvent
    data object OpeningHoursToggled : RestaurantDetailUiEvent
    data object TransitAlertsClicked : RestaurantDetailUiEvent
}

sealed interface RestaurantDetailUiEffect {
    data object NavigateBack : RestaurantDetailUiEffect
    data class OpenMap(val name: String, val location: String) : RestaurantDetailUiEffect
    data class StartNavigation(val name: String, val latitude: Double, val longitude: Double) : RestaurantDetailUiEffect
    data class OpenUrl(val url: String) : RestaurantDetailUiEffect
    data class DialPhone(val phoneNumber: String) : RestaurantDetailUiEffect
}
