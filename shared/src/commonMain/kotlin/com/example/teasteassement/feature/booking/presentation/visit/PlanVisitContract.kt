package com.example.teasteassement.feature.booking.presentation.visit

import androidx.compose.runtime.Immutable
import com.example.teasteassement.feature.transit.domain.model.OriginChoice
import kotlinx.datetime.LocalDate

/** Live preview of the departure plan under the form. */
@Immutable
sealed interface DeparturePreview {
    /** Not worked out yet (sheet just opened or restaurant still loading). */
    data object Idle : DeparturePreview
    data object Loading : DeparturePreview
    /**
     * [text] e.g. 「6:25 出門搭 Expo Line（約 35 分鐘）」 or, for a walk, the leave line
     * 「6:15 出門行路去（約 8 分鐘）」 with [walkText] 「行路約 8 分鐘，唔使搭車」 above it.
     */
    data class Ready(val text: String, val walkText: String? = null) : DeparturePreview
    /** No SkyTrain nearby (or origin unknown): the event is still added to the calendar. */
    data object Unavailable : DeparturePreview
}

@Immutable
data class PlanVisitUiState(
    val isOpen: Boolean = false,
    val restaurantName: String = "",
    val date: LocalDate = LocalDate(2000, 1, 1),
    val hour: Int = 18,
    val minute: Int = 30,
    val partySize: Int = 2,
    val origin: OriginChoice = OriginChoice.CURRENT_LOCATION,
    /** 「屋企」 is only selectable once a home area is set in the profile. */
    val hasHomeArea: Boolean = false,
    val preview: DeparturePreview = DeparturePreview.Idle,
    val showDatePicker: Boolean = false,
    val showTimePicker: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
) {
    val canConfirm: Boolean get() = restaurantName.isNotBlank() && !isSaving
    val dateLabel: String get() = "${date.year}年${date.monthNumber}月${date.dayOfMonth}日"
    val timeLabel: String get() = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

    companion object {
        const val MIN_PARTY = 1
        const val MAX_PARTY = 20
    }
}

sealed interface PlanVisitUiEvent {
    /** Opens the sheet with fresh defaults. */
    data object Open : PlanVisitUiEvent
    data object Dismiss : PlanVisitUiEvent
    data object DateClicked : PlanVisitUiEvent
    data class DateSelected(val date: LocalDate) : PlanVisitUiEvent
    data object DatePickerDismissed : PlanVisitUiEvent
    data object TimeClicked : PlanVisitUiEvent
    data class TimeSelected(val hour: Int, val minute: Int) : PlanVisitUiEvent
    data object TimePickerDismissed : PlanVisitUiEvent
    data class PartySizeChanged(val partySize: Int) : PlanVisitUiEvent
    data class OriginSelected(val origin: OriginChoice) : PlanVisitUiEvent
    /** 「去設定」 next to the disabled 「屋企」 chip. */
    data object SetHomeAreaClicked : PlanVisitUiEvent
    data object ConfirmClicked : PlanVisitUiEvent
}

sealed interface PlanVisitUiEffect {
    data class ShowSnackbar(val message: String) : PlanVisitUiEffect
    data object NavigateToProfile : PlanVisitUiEffect
}
