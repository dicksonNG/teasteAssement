package com.example.teasteassement.feature.booking.presentation.visit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.booking.domain.model.CalendarError
import com.example.teasteassement.feature.booking.domain.model.DepartureOrigin
import com.example.teasteassement.feature.booking.domain.model.PlannedVisit
import com.example.teasteassement.feature.booking.domain.usecase.AddVisitToCalendarUseCase
import com.example.teasteassement.feature.booking.domain.usecase.PlanDepartureUseCase
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.usecase.GetRestaurantDetailUseCase
import com.example.teasteassement.feature.profile.domain.usecase.GetTasteProfileUseCase
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * Drives 「加入日曆／計出門時間」. Scoped to the restaurant-detail entry; reads the restaurant
 * from the same chat stream as the detail screen and only ever adds a calendar event
 * (no booking record is created).
 */
class PlanVisitViewModel(
    messageId: Long,
    index: Int,
    getRestaurantDetail: GetRestaurantDetailUseCase,
    getTasteProfile: GetTasteProfileUseCase,
    private val planDeparture: PlanDepartureUseCase,
    private val addVisitToCalendar: AddVisitToCalendarUseCase,
    private val clock: Clock,
    private val timeZone: TimeZone,
) : ViewModel() {

    private val _uiState = MutableStateFlow(defaultState())
    val uiState: StateFlow<PlanVisitUiState> = _uiState.asStateFlow()

    private val _effects = Channel<PlanVisitUiEffect>(Channel.BUFFERED)
    val effects: Flow<PlanVisitUiEffect> = _effects.receiveAsFlow()

    private val restaurant = MutableStateFlow<RestaurantCardInfo?>(null)

    /** null = the user hasn't picked yet: home area if one is set, otherwise current location. */
    private var originChoice: DepartureOrigin? = null
    private var hasHomeArea = false

    init {
        viewModelScope.launch {
            getRestaurantDetail(messageId, index).catch { }.collect { info ->
                restaurant.value = info
                _uiState.update { it.copy(restaurantName = info?.name.orEmpty()) }
            }
        }
        viewModelScope.launch {
            getTasteProfile().catch { }.collect { profile ->
                hasHomeArea = profile.homeAreaId != null
                _uiState.update { it.copy(hasHomeArea = hasHomeArea, origin = effectiveOrigin()) }
            }
        }
        observeInputsForPreview()
    }

    @OptIn(FlowPreview::class)
    private fun observeInputsForPreview() {
        viewModelScope.launch {
            combine(
                _uiState.map { PreviewKey(it.isOpen, it.date, it.hour, it.minute, it.origin) }.distinctUntilChanged(),
                restaurant.map { it?.name to (it?.latitude to it?.longitude) }.distinctUntilChanged(),
            ) { key, _ -> key }
                .onEach { key ->
                    if (key.isOpen) _uiState.update { it.copy(preview = DeparturePreview.Loading) }
                }
                .debounce(PREVIEW_DEBOUNCE_MS)
                .collectLatest { key ->
                    if (!key.isOpen) return@collectLatest
                    val plan = planDeparture(buildVisit(), key.origin)
                    _uiState.update {
                        it.copy(preview = plan?.let { p -> DeparturePreview.Ready(p.text) } ?: DeparturePreview.Unavailable)
                    }
                }
        }
    }

    fun onEvent(event: PlanVisitUiEvent) {
        when (event) {
            PlanVisitUiEvent.Open -> {
                originChoice = null
                _uiState.update { defaultState().copy(isOpen = true, restaurantName = it.restaurantName, hasHomeArea = hasHomeArea, origin = effectiveOrigin()) }
            }
            PlanVisitUiEvent.Dismiss -> _uiState.update { it.copy(isOpen = false, showDatePicker = false, showTimePicker = false) }
            PlanVisitUiEvent.DateClicked -> _uiState.update { it.copy(showDatePicker = true) }
            is PlanVisitUiEvent.DateSelected -> _uiState.update { it.copy(date = event.date, showDatePicker = false, errorMessage = null) }
            PlanVisitUiEvent.DatePickerDismissed -> _uiState.update { it.copy(showDatePicker = false) }
            PlanVisitUiEvent.TimeClicked -> _uiState.update { it.copy(showTimePicker = true) }
            is PlanVisitUiEvent.TimeSelected -> _uiState.update {
                it.copy(hour = event.hour.coerceIn(0, 23), minute = event.minute.coerceIn(0, 59), showTimePicker = false, errorMessage = null)
            }
            PlanVisitUiEvent.TimePickerDismissed -> _uiState.update { it.copy(showTimePicker = false) }
            is PlanVisitUiEvent.PartySizeChanged -> _uiState.update {
                it.copy(partySize = event.partySize.coerceIn(PlanVisitUiState.MIN_PARTY, PlanVisitUiState.MAX_PARTY))
            }
            is PlanVisitUiEvent.OriginSelected -> {
                if (event.origin == DepartureOrigin.HOME_AREA && !hasHomeArea) return
                originChoice = event.origin
                _uiState.update { it.copy(origin = effectiveOrigin()) }
            }
            PlanVisitUiEvent.SetHomeAreaClicked -> {
                _uiState.update { it.copy(isOpen = false) }
                emit(PlanVisitUiEffect.NavigateToProfile)
            }
            PlanVisitUiEvent.ConfirmClicked -> confirm()
        }
    }

    private fun confirm() {
        val state = _uiState.value
        if (!state.canConfirm) return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            val visit = buildVisit()
            val plan = planDeparture(visit, state.origin)
            addVisitToCalendar(visit, plan).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSaving = false, isOpen = false) }
                    _effects.send(PlanVisitUiEffect.ShowSnackbar(successMessage(plan?.leaveAtEpochMillis)))
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = (error as? CalendarError)?.userMessage ?: "加入日曆失敗，請再試一次。")
                    }
                },
            )
        }
    }

    private fun successMessage(leaveAtMillis: Long?): String {
        if (leaveAtMillis == null) return "已加入日曆"
        val time = Instant.fromEpochMilliseconds(leaveAtMillis).toLocalDateTime(timeZone)
        return "已加入日曆，建議 ${time.hour}:${time.minute.toString().padStart(2, '0')} 出門"
    }

    private fun effectiveOrigin(): DepartureOrigin {
        val choice = originChoice ?: if (hasHomeArea) DepartureOrigin.HOME_AREA else DepartureOrigin.CURRENT_LOCATION
        return if (choice == DepartureOrigin.HOME_AREA && !hasHomeArea) DepartureOrigin.CURRENT_LOCATION else choice
    }

    private fun buildVisit(): PlannedVisit {
        val state = _uiState.value
        val info = restaurant.value
        val destination = if (info?.latitude != null && info.longitude != null) GeoPoint(info.latitude, info.longitude) else null
        return PlannedVisit(
            restaurantName = info?.name ?: state.restaurantName,
            address = info?.address,
            destination = destination,
            partySize = state.partySize,
            startEpochMillis = state.date.atTime(state.hour, state.minute).toInstant(timeZone).toEpochMilliseconds(),
        )
    }

    /** Defaults to about two hours from now, rounded up to the next half hour. */
    private fun defaultState(): PlanVisitUiState {
        val start = (clock.now() + 2.hours).toLocalDateTime(timeZone)
        val totalMinutes = start.hour * 60 + start.minute
        val rounded = (totalMinutes + 29) / 30 * 30
        val date: LocalDate = if (rounded >= 24 * 60) start.date.plus(1, DateTimeUnit.DAY) else start.date
        val minuteOfDay = rounded % (24 * 60)
        return PlanVisitUiState(date = date, hour = minuteOfDay / 60, minute = minuteOfDay % 60)
    }

    private fun emit(effect: PlanVisitUiEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private data class PreviewKey(val isOpen: Boolean, val date: LocalDate, val hour: Int, val minute: Int, val origin: DepartureOrigin)

    private companion object {
        const val PREVIEW_DEBOUNCE_MS = 300L
    }
}
