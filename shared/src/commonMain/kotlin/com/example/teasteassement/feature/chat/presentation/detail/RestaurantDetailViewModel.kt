package com.example.teasteassement.feature.chat.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teasteassement.feature.chat.domain.model.BookingOption
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.model.bookingOption
import com.example.teasteassement.feature.chat.domain.model.dialablePhoneNumber
import com.example.teasteassement.feature.chat.domain.usecase.EnrichRestaurantDetailUseCase
import com.example.teasteassement.feature.chat.domain.usecase.GetRestaurantDetailUseCase
import com.example.teasteassement.feature.chat.presentation.openStatusUi
import com.example.teasteassement.feature.transit.domain.model.TransitLinks
import com.example.teasteassement.feature.chat.presentation.ratingLabel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Clock

class RestaurantDetailViewModel(
    messageId: Long,
    index: Int,
    getRestaurantDetail: GetRestaurantDetailUseCase,
    private val enrichRestaurantDetail: EnrichRestaurantDetailUseCase,
) : ViewModel() {

    private val _effects = Channel<RestaurantDetailUiEffect>(Channel.BUFFERED)
    val effects: Flow<RestaurantDetailUiEffect> = _effects.receiveAsFlow()

    /** Latest domain model: booking links/numbers are derived from it, not from UI strings. */
    private var restaurant: RestaurantCardInfo? = null

    private val isHoursExpanded = MutableStateFlow(false)
    private val isPlaceLoading = MutableStateFlow(false)

    init {
        // One Places lookup when the screen first opens (the ViewModel survives rotation).
        // Failure is silent: the card stays usable and the next open retries.
        viewModelScope.launch {
            isPlaceLoading.value = true
            try {
                enrichRestaurantDetail(messageId, index)
            } finally {
                isPlaceLoading.value = false
            }
        }
    }

    val uiState: StateFlow<RestaurantDetailUiState> = combine(getRestaurantDetail(messageId, index), isHoursExpanded, isPlaceLoading) { restaurant, expanded, loading ->
        this.restaurant = restaurant
        restaurant?.let { RestaurantDetailUiState.Content(it.toDetailUi(), isHoursExpanded = expanded, isPlaceLoading = loading) }
            ?: RestaurantDetailUiState.NotFound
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
            RestaurantDetailUiEvent.OpeningHoursToggled -> {
                isHoursExpanded.update { !it }
                null
            }
            RestaurantDetailUiEvent.TransitAlertsClicked ->
                TransitLinks.ALERTS_URL.takeIf { it.isNotBlank() }?.let { RestaurantDetailUiEffect.OpenUrl(it) }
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
            RestaurantDetailUiEvent.BookTableClicked ->
                this.restaurant?.let { RestaurantDetailUiEffect.OpenUrl(it.bookingOption().url) }
            RestaurantDetailUiEvent.CallToBookClicked ->
                this.restaurant?.dialablePhoneNumber()?.let { RestaurantDetailUiEffect.DialPhone(it) }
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
            starCount = review.rating?.coerceIn(0, 5),
            text = review.text,
            relativeTime = review.relativeTime,
        )
    },
    mapsLocation = mapsLocation,
    hasGoogleData = googleRating != null || googlePriceLevel != null || photoUrls.isNotEmpty() || reviews.isNotEmpty(),
    booking = toBookingUi(),
    openStatus = openStatusUi(Clock.System.now().toEpochMilliseconds()),
    distanceText = distanceText,
    weeklyHours = weeklyHours,
    transit = transit?.let {
        TransitDetailUi(
            estimateText = it.text,
            stationText = it.stationText?.takeIf { s -> s != it.text },
            showAlertsButton = TransitLinks.ALERTS_URL.isNotBlank(),
        )
    },
)

internal fun RestaurantCardInfo.toBookingUi(): BookingUi = when (bookingOption()) {
    is BookingOption.Website -> BookingUi(
        primaryLabel = "前往官網訂座",
        hint = "會喺瀏覽器打開餐廳官網，揀「Reservations」或「Book」就得。",
        phoneDisplay = phoneNumber.takeIf { dialablePhoneNumber() != null },
    )
    is BookingOption.OpenTableSearch -> BookingUi(
        primaryLabel = "喺 OpenTable 搜尋訂位",
        hint = "未有餐廳官網資料，會幫你喺 OpenTable 搵呢間餐廳；如果搵唔到，可以直接打去問。",
        phoneDisplay = phoneNumber.takeIf { dialablePhoneNumber() != null },
    )
}
