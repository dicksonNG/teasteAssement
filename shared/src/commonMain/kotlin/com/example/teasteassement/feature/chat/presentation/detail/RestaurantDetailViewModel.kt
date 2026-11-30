package com.example.teasteassement.feature.chat.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.usecase.GetRestaurantDetailUseCase
import com.example.teasteassement.feature.chat.presentation.ratingLabel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RestaurantDetailViewModel(
    messageId: Long,
    index: Int,
    getRestaurantDetail: GetRestaurantDetailUseCase,
) : ViewModel() {

    private val _effects = Channel<RestaurantDetailUiEffect>(Channel.BUFFERED)
    val effects: Flow<RestaurantDetailUiEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<RestaurantDetailUiState> = getRestaurantDetail(messageId, index)
        .map<RestaurantCardInfo?, RestaurantDetailUiState> { restaurant ->
            restaurant?.let { RestaurantDetailUiState.Content(it.toDetailUi()) } ?: RestaurantDetailUiState.NotFound
        }
        .catch { emit(RestaurantDetailUiState.NotFound) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RestaurantDetailUiState.Loading,
        )

    fun onEvent(event: RestaurantDetailUiEvent) {
        val restaurant = (uiState.value as? RestaurantDetailUiState.Content)?.restaurant
        val effect = when (event) {
            RestaurantDetailUiEvent.BackClicked -> RestaurantDetailUiEffect.NavigateBack
            RestaurantDetailUiEvent.OpenInMapsClicked -> restaurant?.let {
                RestaurantDetailUiEffect.OpenMap(it.name, it.mapsLocation)
            }
            RestaurantDetailUiEvent.NavigateClicked -> restaurant?.let {
                if (it.latitude != null && it.longitude != null) {
                    RestaurantDetailUiEffect.StartNavigation(it.name, it.latitude, it.longitude)
                } else {
                    RestaurantDetailUiEffect.OpenMap(it.name, it.mapsLocation)
                }
            }
        } ?: return
        viewModelScope.launch { _effects.send(effect) }
    }
}

private fun RestaurantCardInfo.toDetailUi(): RestaurantDetailUi = RestaurantDetailUi(
    name = name,
    cuisine = cuisine,
    district = district,
    address = address,
    isAddressVerified = isAddressVerified,
    latitude = latitude,
    longitude = longitude,
    priceRange = priceRange,
    googlePriceLabel = googlePriceLevel?.let { if (it == 0) "免費" else "$".repeat(it) },
    ratingLabel = ratingLabel(),
    ratingSource = when {
        googleRating != null -> googleRatingCount?.let { "Google 評分（$it 則）" } ?: "Google 評分"
        rating != null -> "AI 估計"
        else -> null
    },
    signatureDishes = signatureDishes,
    reviewSummary = reviewSummary,
    reason = reason,
    photoUrls = photoUrls,
    reviews = reviews.map { review ->
        ReviewUi(
            author = review.authorName,
            stars = review.rating?.coerceIn(0, 5)?.let { "★".repeat(it) + "☆".repeat(5 - it) },
            text = review.text,
            relativeTime = review.relativeTime,
        )
    },
    mapsLocation = mapsLocation,
    hasGoogleData = googleRating != null || googlePriceLevel != null || photoUrls.isNotEmpty() || reviews.isNotEmpty(),
)
