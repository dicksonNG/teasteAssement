package com.example.teasteassement.feature.booking.presentation.history

import androidx.compose.runtime.Immutable

@Immutable
data class BookingHistoryUiState(
    val isLoading: Boolean = true,
    val items: List<BookingHistoryItemUi> = emptyList(),
    val expandedIds: Set<Long> = emptySet(),
    /** Restaurant name of the booking awaiting delete confirmation. */
    val pendingDeleteName: String? = null,
)

@Immutable
data class BookingHistoryItemUi(
    val id: Long,
    val restaurantName: String,
    /** e.g. "12月15日（一）19:30" or the original text when it couldn't be parsed. */
    val whenLabel: String,
    val partyLabel: String,
    val address: String?,
    val customerName: String,
    val specialNotes: String?,
    val summary: String,
    val transcriptLines: List<String>,
    val isPast: Boolean,
)

sealed interface BookingHistoryUiEvent {
    data object BackClicked : BookingHistoryUiEvent
    data class TranscriptToggled(val id: Long) : BookingHistoryUiEvent
    data class AddToCalendarClicked(val id: Long) : BookingHistoryUiEvent
    data class DeleteClicked(val id: Long) : BookingHistoryUiEvent
    data object DeleteConfirmed : BookingHistoryUiEvent
    data object DeleteDismissed : BookingHistoryUiEvent
}

sealed interface BookingHistoryUiEffect {
    data object NavigateBack : BookingHistoryUiEffect
    data class ShowMessage(val message: String) : BookingHistoryUiEffect
}
