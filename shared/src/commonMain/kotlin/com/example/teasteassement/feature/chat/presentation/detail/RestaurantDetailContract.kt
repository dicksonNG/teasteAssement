package com.example.teasteassement.feature.chat.presentation.detail

import androidx.compose.runtime.Immutable

@Immutable
sealed interface RestaurantDetailUiState {
    data object Loading : RestaurantDetailUiState
    data object NotFound : RestaurantDetailUiState
    data class Content(val restaurant: RestaurantDetailUi) : RestaurantDetailUiState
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
) {
    val hasCoordinates: Boolean get() = latitude != null && longitude != null
}

@Immutable
data class ReviewUi(
    val author: String,
    val stars: String?,
    val text: String,
    val relativeTime: String?,
)

sealed interface RestaurantDetailUiEvent {
    data object BackClicked : RestaurantDetailUiEvent
    data object OpenInMapsClicked : RestaurantDetailUiEvent
    data object NavigateClicked : RestaurantDetailUiEvent
}

sealed interface RestaurantDetailUiEffect {
    data object NavigateBack : RestaurantDetailUiEffect
    data class OpenMap(val name: String, val location: String) : RestaurantDetailUiEffect
    data class StartNavigation(val name: String, val latitude: Double, val longitude: Double) : RestaurantDetailUiEffect
}
