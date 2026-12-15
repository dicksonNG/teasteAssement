package com.example.teasteassement.feature.booking.presentation

import androidx.compose.runtime.Immutable
import com.example.teasteassement.feature.booking.domain.model.BookingCallState

@Immutable
data class VoiceBookingUiState(
    val isSheetOpen: Boolean = false,
    /** False when Vapi keys are missing: the entry button is hidden. */
    val isAvailable: Boolean = false,
    val restaurantName: String = "",
    val restaurantAddress: String? = null,
    val partySize: Int = 2,
    val dateTimeText: String = DefaultDateTimeOptions.first(),
    val dateTimeOptions: List<String> = DefaultDateTimeOptions,
    val customerName: String = "",
    val callbackPhone: String = "",
    val targetPhone: String = "",
    val specialNotes: String = "",
    val noteSuggestions: List<String> = DefaultNoteSuggestions,
    val formError: String? = null,
    /** Live mode only: the "are you sure?" dialog before a real call. */
    val showLiveCallConfirmation: Boolean = false,
    val callState: BookingCallState = BookingCallState.Idle,
    val isAddingToCalendar: Boolean = false,
    /** Cantonese feedback after "加入手機日曆", shown on the result card. */
    val calendarMessage: String? = null,
) {
    val isCallActive: Boolean
        get() = callState is BookingCallState.Dialing || callState is BookingCallState.InProgress

    val canStart: Boolean
        get() = !isCallActive && dateTimeText.isNotBlank() && customerName.isNotBlank() &&
            callbackPhone.isNotBlank() && targetPhone.isNotBlank()

    companion object {
        const val MIN_PARTY = 1
        const val MAX_PARTY = 10
        val DefaultDateTimeOptions = listOf("今晚 7:00", "今晚 8:00", "聽晚 7:30", "星期六 12:30")
        val DefaultNoteSuggestions = listOf("要BB凳", "想坐窗邊", "有人生日", "需要輪椅位")
    }
}

sealed interface VoiceBookingUiEvent {
    data class Open(
        val restaurantName: String,
        val restaurantPhone: String?,
        val restaurantAddress: String?,
    ) : VoiceBookingUiEvent
    data object Dismiss : VoiceBookingUiEvent
    data class PartySizeChanged(val partySize: Int) : VoiceBookingUiEvent
    data class DateTimeChanged(val text: String) : VoiceBookingUiEvent
    data class CustomerNameChanged(val text: String) : VoiceBookingUiEvent
    data class CallbackPhoneChanged(val text: String) : VoiceBookingUiEvent
    data class TargetPhoneChanged(val text: String) : VoiceBookingUiEvent
    data class NotesChanged(val text: String) : VoiceBookingUiEvent
    data class NoteSuggestionClicked(val note: String) : VoiceBookingUiEvent
    data object StartClicked : VoiceBookingUiEvent
    data object LiveCallConfirmed : VoiceBookingUiEvent
    data object LiveCallCancelled : VoiceBookingUiEvent
    data object StartOver : VoiceBookingUiEvent
    data object AddToCalendarClicked : VoiceBookingUiEvent
}
