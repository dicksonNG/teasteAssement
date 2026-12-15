package com.example.teasteassement.feature.booking.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.model.CalendarError
import com.example.teasteassement.feature.booking.domain.usecase.AddBookingToCalendarUseCase
import com.example.teasteassement.feature.booking.domain.usecase.DeleteBookingRecordUseCase
import com.example.teasteassement.feature.booking.domain.usecase.ObserveBookingHistoryUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

class BookingHistoryViewModel(
    observeBookingHistory: ObserveBookingHistoryUseCase,
    private val deleteBookingRecord: DeleteBookingRecordUseCase,
    private val addBookingToCalendar: AddBookingToCalendarUseCase,
    private val clock: Clock,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) : ViewModel() {

    private data class LocalState(
        val expandedIds: Set<Long> = emptySet(),
        val pendingDeleteId: Long? = null,
    )

    private val localState = MutableStateFlow(LocalState())
    private var records: List<BookingRecord> = emptyList()

    private val _effects = Channel<BookingHistoryUiEffect>(Channel.BUFFERED)
    val effects: Flow<BookingHistoryUiEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<BookingHistoryUiState> =
        combine(observeBookingHistory(), localState) { latest, local ->
            records = latest
            val now = clock.now().toEpochMilliseconds()
            BookingHistoryUiState(
                isLoading = false,
                items = latest.map { it.toUi(now) },
                expandedIds = local.expandedIds,
                pendingDeleteName = latest.firstOrNull { it.id == local.pendingDeleteId }?.restaurantName,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookingHistoryUiState())

    fun onEvent(event: BookingHistoryUiEvent) {
        when (event) {
            BookingHistoryUiEvent.BackClicked -> send(BookingHistoryUiEffect.NavigateBack)
            is BookingHistoryUiEvent.TranscriptToggled -> localState.update {
                val ids = it.expandedIds
                it.copy(expandedIds = if (event.id in ids) ids - event.id else ids + event.id)
            }
            is BookingHistoryUiEvent.AddToCalendarClicked -> {
                val record = records.firstOrNull { it.id == event.id } ?: return
                viewModelScope.launch {
                    val message = addBookingToCalendar(record).fold(
                        onSuccess = { "📅 已經開咗日曆，記得確認儲存！" },
                        onFailure = { (it as? CalendarError)?.userMessage ?: "加入日曆失敗，請再試一次。" },
                    )
                    _effects.send(BookingHistoryUiEffect.ShowMessage(message))
                }
            }
            is BookingHistoryUiEvent.DeleteClicked -> localState.update { it.copy(pendingDeleteId = event.id) }
            BookingHistoryUiEvent.DeleteDismissed -> localState.update { it.copy(pendingDeleteId = null) }
            BookingHistoryUiEvent.DeleteConfirmed -> {
                val id = localState.value.pendingDeleteId ?: return
                localState.update { it.copy(pendingDeleteId = null, expandedIds = it.expandedIds - id) }
                viewModelScope.launch {
                    deleteBookingRecord(id)
                    _effects.send(BookingHistoryUiEffect.ShowMessage("已經刪除咗呢個訂位紀錄（餐廳嗰邊嘅訂位唔會取消）。"))
                }
            }
        }
    }

    private fun send(effect: BookingHistoryUiEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun BookingRecord.toUi(nowMillis: Long) = BookingHistoryItemUi(
        id = id,
        restaurantName = restaurantName,
        whenLabel = scheduledEpochMillis?.let(::formatWhen) ?: dateTimeText,
        partyLabel = "$partySize 位",
        address = address,
        customerName = customerName,
        specialNotes = specialNotes,
        summary = callSummary,
        transcriptLines = transcript.orEmpty().lines().filter { it.isNotBlank() },
        isPast = scheduledEpochMillis?.let { it < nowMillis } ?: false,
    )

    private fun formatWhen(epochMillis: Long): String {
        val t = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone)
        val weekday = WEEKDAYS[t.date.dayOfWeek.isoDayNumber - 1]
        val minute = t.minute.toString().padStart(2, '0')
        return "${t.date.month.number}月${t.date.day}日（$weekday）${t.hour}:$minute"
    }

    private companion object {
        val WEEKDAYS = listOf("一", "二", "三", "四", "五", "六", "日")
    }
}
