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
import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.chat.presentation.initialOriginChoice
import com.example.teasteassement.feature.profile.domain.usecase.GetTasteProfileUseCase
import com.example.teasteassement.feature.transit.domain.TransitTextFormatter
import com.example.teasteassement.feature.transit.domain.model.OriginChoice
import com.example.teasteassement.feature.transit.domain.model.OriginKind
import com.example.teasteassement.feature.transit.domain.model.TransitLinks
import com.example.teasteassement.feature.transit.domain.model.TransitOption
import com.example.teasteassement.feature.transit.domain.usecase.GetTransitToRestaurantUseCase
import com.example.teasteassement.feature.transit.domain.usecase.TransitResult
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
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
    private val getTransitToRestaurant: GetTransitToRestaurantUseCase,
    getTasteProfile: GetTasteProfileUseCase,
) : ViewModel() {

    private val _effects = Channel<RestaurantDetailUiEffect>(Channel.BUFFERED)
    val effects: Flow<RestaurantDetailUiEffect> = _effects.receiveAsFlow()

    /** Latest domain model: booking links/numbers are derived from it, not from UI strings. */
    private var restaurant: RestaurantCardInfo? = null

    private val isHoursExpanded = MutableStateFlow(false)
    private val isPlaceLoading = MutableStateFlow(false)

    /** The chip the user tapped; null = still the card's own origin. Never written back to the saved card. */
    private val chosenOrigin = MutableStateFlow<OriginChoice?>(null)
    private val transit = MutableStateFlow(TransitState())
    private val homeAreaSet = MutableStateFlow(false)

    private data class TransitState(
        val loading: Boolean = true,
        val result: TransitResult? = null,
        val computed: Boolean = false,
        val choice: OriginChoice = OriginChoice.AUTO,
    )

    private data class TransitInput(val destination: GeoPoint?, val cardChoice: OriginChoice, val homeSet: Boolean, val chosen: OriginChoice?)

    init {
        observeHomeArea(getTasteProfile)
        observeTransit(getRestaurantDetail(messageId, index))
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

    private fun observeHomeArea(getTasteProfile: GetTasteProfileUseCase) {
        viewModelScope.launch {
            getTasteProfile().catch { }.collect { homeAreaSet.value = it.homeAreaId != null }
        }
    }

    /** Offline planner: recompute whenever the restaurant, the chip or the home area changes. */
    private fun observeTransit(restaurantFlow: Flow<RestaurantCardInfo?>) {
        viewModelScope.launch {
            combine(
                restaurantFlow.catch { emit(null) }.map { info ->
                    val point = if (info?.latitude != null && info.longitude != null) GeoPoint(info.latitude, info.longitude) else null
                    point to info?.transit.initialOriginChoice()
                }.distinctUntilChanged(),
                homeAreaSet,
                chosenOrigin,
            ) { (point, cardChoice), homeSet, chosen -> TransitInput(point, cardChoice, homeSet, chosen) }
                .collectLatest { input ->
                    val destination = input.destination
                    var choice = input.chosen ?: input.cardChoice
                    if (choice == OriginChoice.HOME_AREA && !input.homeSet) choice = OriginChoice.AUTO
                    if (destination == null) {
                        transit.value = TransitState(loading = false, computed = true, choice = choice)
                        return@collectLatest
                    }
                    transit.update { it.copy(loading = true, choice = choice) }
                    val result = getTransitToRestaurant(destination, choice)
                    transit.value = TransitState(loading = false, result = result, computed = true, choice = choice)
                }
        }
    }

    val uiState: StateFlow<RestaurantDetailUiState> = combine(
        combine(getRestaurantDetail(messageId, index), isHoursExpanded, isPlaceLoading, ::Triple),
        transit,
        homeAreaSet,
    ) { (restaurant, expanded, loading), transitState, homeSet ->
        this.restaurant = restaurant
        restaurant?.let { info ->
            RestaurantDetailUiState.Content(
                restaurant = info.toDetailUi(),
                isHoursExpanded = expanded,
                isPlaceLoading = loading,
                originChoice = transitState.result?.origin?.kind?.toChoice() ?: transitState.choice,
                isHomeAreaSet = homeSet,
                transitLoading = transitState.loading,
                transit = if (transitState.computed) transitState.toUi(info) else null,
                showAlertsButton = TransitLinks.ALERTS_URL.isNotBlank(),
            )
        } ?: RestaurantDetailUiState.NotFound
    }
        .catch { emit(RestaurantDetailUiState.NotFound) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RestaurantDetailUiState.Loading,
        )

    private fun TransitState.toUi(info: RestaurantCardInfo): TransitDetailUi {
        val origin = result?.origin ?: return TransitDetailUi.Unavailable(NO_ORIGIN_MESSAGE, originText = null)
        val originText = TransitTextFormatter.originText(origin)
        return when (val option = result.option) {
            is TransitOption.Ride -> TransitDetailUi.Ride(
                estimateText = TransitTextFormatter.cardText(option.estimate),
                stationText = info.transit?.stationText?.takeIf { it.isNotBlank() },
                originText = originText,
            )
            is TransitOption.WalkOnly -> TransitDetailUi.Walk(TransitTextFormatter.walkText(option), originText)
            is TransitOption.Unavailable -> TransitDetailUi.Unavailable(NO_STATION_MESSAGE, originText)
        }
    }

    fun onEvent(event: RestaurantDetailUiEvent) {
        val restaurant = (uiState.value as? RestaurantDetailUiState.Content)?.restaurant
        val effect = when (event) {
            RestaurantDetailUiEvent.OpeningHoursToggled -> {
                isHoursExpanded.update { !it }
                null
            }
            RestaurantDetailUiEvent.TransitAlertsClicked ->
                TransitLinks.ALERTS_URL.takeIf { it.isNotBlank() }?.let { RestaurantDetailUiEffect.OpenUrl(it) }
            is RestaurantDetailUiEvent.TransitOriginSelected -> {
                if (event.choice != OriginChoice.HOME_AREA || homeAreaSet.value) chosenOrigin.value = event.choice
                null
            }
            RestaurantDetailUiEvent.SetHomeAreaClicked -> RestaurantDetailUiEffect.OpenProfile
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
)

private fun OriginKind.toChoice(): OriginChoice = when (this) {
    OriginKind.CURRENT_LOCATION -> OriginChoice.CURRENT_LOCATION
    OriginKind.HOME_AREA -> OriginChoice.HOME_AREA
}

private const val NO_STATION_MESSAGE = "附近冇 SkyTrain 站，暫時計唔到公共交通時間"
private const val NO_ORIGIN_MESSAGE = "未知你喺邊，暫時計唔到公共交通時間"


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
