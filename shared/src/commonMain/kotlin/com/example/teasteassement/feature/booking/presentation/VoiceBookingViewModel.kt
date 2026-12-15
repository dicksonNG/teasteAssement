package com.example.teasteassement.feature.booking.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teasteassement.feature.booking.domain.model.BookingCallState
import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.model.BookingRequest
import com.example.teasteassement.feature.booking.domain.model.CalendarError
import com.example.teasteassement.feature.booking.domain.model.VoiceBookingError
import com.example.teasteassement.feature.booking.domain.usecase.AddBookingToCalendarUseCase
import com.example.teasteassement.feature.booking.domain.usecase.ObserveBookingCallUseCase
import com.example.teasteassement.feature.booking.domain.usecase.StartVoiceBookingUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the AI booking sheet. Scoped to the restaurant-detail navigation entry, so a call
 * keeps being tracked if the user closes and reopens the sheet.
 */
class VoiceBookingViewModel(
    private val startVoiceBooking: StartVoiceBookingUseCase,
    private val observeBookingCall: ObserveBookingCallUseCase,
    private val addBookingToCalendar: AddBookingToCalendarUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoiceBookingUiState(isAvailable = startVoiceBooking.isAvailable))
    val uiState: StateFlow<VoiceBookingUiState> = _uiState.asStateFlow()

    private var callJob: Job? = null

    fun onEvent(event: VoiceBookingUiEvent) {
        when (event) {
            is VoiceBookingUiEvent.Open -> _uiState.update { state ->
                state.copy(
                    isSheetOpen = true,
                    restaurantName = event.restaurantName,
                    restaurantAddress = event.restaurantAddress,
                    targetPhone = state.targetPhone.ifBlank { event.restaurantPhone.orEmpty() },
                )
            }
            VoiceBookingUiEvent.Dismiss ->
                _uiState.update { it.copy(isSheetOpen = false, showLiveCallConfirmation = false) }
            is VoiceBookingUiEvent.PartySizeChanged -> editForm {
                it.copy(partySize = event.partySize.coerceIn(VoiceBookingUiState.MIN_PARTY, VoiceBookingUiState.MAX_PARTY))
            }
            is VoiceBookingUiEvent.DateTimeChanged -> editForm { it.copy(dateTimeText = event.text) }
            is VoiceBookingUiEvent.CustomerNameChanged -> editForm { it.copy(customerName = event.text) }
            is VoiceBookingUiEvent.CallbackPhoneChanged -> editForm { it.copy(callbackPhone = event.text) }
            is VoiceBookingUiEvent.TargetPhoneChanged -> editForm { it.copy(targetPhone = event.text) }
            is VoiceBookingUiEvent.NotesChanged -> editForm { it.copy(specialNotes = event.text) }
            is VoiceBookingUiEvent.NoteSuggestionClicked -> editForm { state ->
                val notes = state.specialNotes.trim()
                if (event.note in notes) state else state.copy(specialNotes = if (notes.isEmpty()) event.note else "$notes、${event.note}")
            }
            VoiceBookingUiEvent.StartClicked -> {
                // A real call can't be undone: check the form, then always ask for confirmation.
                startVoiceBooking.validate(_uiState.value.toRequest()).fold(
                    onSuccess = { _uiState.update { it.copy(showLiveCallConfirmation = true, formError = null) } },
                    onFailure = { error ->
                        _uiState.update { it.copy(formError = (error as? VoiceBookingError)?.userMessage ?: "資料唔完整。") }
                    },
                )
            }
            VoiceBookingUiEvent.LiveCallConfirmed -> {
                _uiState.update { it.copy(showLiveCallConfirmation = false) }
                startCall()
            }
            VoiceBookingUiEvent.LiveCallCancelled -> _uiState.update { it.copy(showLiveCallConfirmation = false) }
            VoiceBookingUiEvent.StartOver -> {
                if (_uiState.value.isCallActive) return
                callJob?.cancel()
                _uiState.update { it.copy(callState = BookingCallState.Idle, formError = null, calendarMessage = null) }
            }
            VoiceBookingUiEvent.AddToCalendarClicked -> addToCalendar()
        }
    }

    private fun editForm(transform: (VoiceBookingUiState) -> VoiceBookingUiState) {
        _uiState.update { transform(it).copy(formError = null) }
    }

    private fun startCall() {
        val state = _uiState.value
        if (state.isCallActive) return

        val request = state.toRequest()
        _uiState.update { it.copy(callState = BookingCallState.Dialing(callId = ""), formError = null) }
        callJob = viewModelScope.launch {
            startVoiceBooking(request).fold(
                onSuccess = { callId ->
                    observeBookingCall(callId).collect { callState ->
                        _uiState.update { it.copy(callState = callState) }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        when (error) {
                            is VoiceBookingError.InvalidInput ->
                                it.copy(callState = BookingCallState.Idle, formError = error.userMessage)
                            is VoiceBookingError -> it.copy(callState = BookingCallState.Failed(error.userMessage))
                            else -> it.copy(callState = BookingCallState.Failed("出咗啲意外，請再試一次。"))
                        }
                    }
                },
            )
        }
    }

    private fun addToCalendar() {
        val state = _uiState.value
        val result = state.callState as? BookingCallState.Completed ?: return
        if (state.isAddingToCalendar || !result.isConfirmed) return

        _uiState.update { it.copy(isAddingToCalendar = true, calendarMessage = null) }
        viewModelScope.launch {
            val record = BookingRecord(
                restaurantName = state.restaurantName,
                address = state.restaurantAddress,
                phoneNumber = state.targetPhone,
                partySize = state.partySize,
                dateTimeText = state.dateTimeText,
                scheduledEpochMillis = null, // derived from dateTimeText by the calendar
                customerName = state.customerName,
                specialNotes = state.specialNotes.trim().ifEmpty { null },
                callSummary = result.summary,
                transcript = result.transcript,
                createdAtMillis = 0,
            )
            val message = addBookingToCalendar(record).fold(
                onSuccess = { "📅 已經開咗日曆，記得確認儲存！" },
                onFailure = { (it as? CalendarError)?.userMessage ?: "加入日曆失敗，請再試一次。" },
            )
            _uiState.update { it.copy(isAddingToCalendar = false, calendarMessage = message) }
        }
    }

    private fun VoiceBookingUiState.toRequest() = BookingRequest(
        restaurantName = restaurantName,
        targetPhoneNumber = targetPhone,
        partySize = partySize,
        dateTimeText = dateTimeText,
        customerName = customerName,
        customerCallbackPhone = callbackPhone,
        specialNotes = specialNotes,
        restaurantAddress = restaurantAddress,
    )
}
