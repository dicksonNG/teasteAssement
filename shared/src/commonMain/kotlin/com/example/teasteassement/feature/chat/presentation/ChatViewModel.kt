package com.example.teasteassement.feature.chat.presentation

import com.example.teasteassement.core.config.FeatureFlags
import com.example.teasteassement.feature.chat.domain.guard.DiningQueryGuard
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.Clock
import com.example.teasteassement.feature.profile.domain.usecase.ObserveFriendProfilesUseCase
import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teasteassement.feature.chat.domain.model.ChatError
import com.example.teasteassement.feature.chat.domain.usecase.ClearChatHistoryUseCase
import com.example.teasteassement.feature.chat.domain.usecase.GetChatHistoryUseCase
import com.example.teasteassement.feature.chat.domain.usecase.SendMessageUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ChatViewModel(
    getChatHistory: GetChatHistoryUseCase,
    private val sendMessage: SendMessageUseCase,
    private val clearChatHistory: ClearChatHistoryUseCase,
    observeFriends: ObserveFriendProfilesUseCase,
    private val clock: Clock,
    features: FeatureFlags,
) : ViewModel() {

    /** Screen-local state that isn't persisted. */
    private data class LocalState(
        val inputText: String = "",
        val sendStatus: SendStatus = SendStatus.Idle,
        val expandedCardKeys: Set<String> = emptySet(),
        val showClearConfirmation: Boolean = false,
        /** Friends joining this meal (飯局模式). Not persisted: each meal starts as just me. */
        val selectedFriendIds: Set<Long> = emptySet(),
        val showGroupPicker: Boolean = false,
        val offTopicNotice: OffTopicNoticeUi? = null,
    )

    /** Time of the last submission, for the anti-spam cooldown. */
    private var lastSubmitAt: Instant? = null

    private val localState = MutableStateFlow(LocalState())

    private val _effects = Channel<ChatUiEffect>(Channel.BUFFERED)
    val effects: Flow<ChatUiEffect> = _effects.receiveAsFlow()

    private val friends: StateFlow<List<FriendProfile>> = observeFriends()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val showBookingHistory = features.voiceBooking

    val uiState: StateFlow<ChatUiState> = combine(
        getChatHistory()
            .map { messages -> messages.map { it.toUi() } }
            .catch {
                emit(emptyList())
                _effects.send(ChatUiEffect.ShowSnackbar("讀取對話紀錄失敗"))
            },
        localState,
        friends,
    ) { messages, local, friends ->
        ChatUiState(
            messages = messages,
            isLoadingHistory = false,
            inputText = local.inputText,
            sendStatus = local.sendStatus,
            expandedCardKeys = local.expandedCardKeys,
            showClearConfirmation = local.showClearConfirmation,
            groupFriends = friends.map { GroupFriendUi(it.id, it.nickname, isSelected = it.id in local.selectedFriendIds) },
            showGroupPicker = local.showGroupPicker,
            offTopicNotice = local.offTopicNotice,
            showBookingHistory = showBookingHistory,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChatUiState(isLoadingHistory = true, showBookingHistory = showBookingHistory),
    )

    fun onEvent(event: ChatUiEvent) {
        when (event) {
            // Hard limit while typing; the guard re-checks pasted / programmatic text.
            is ChatUiEvent.InputChanged -> localState.update { it.copy(inputText = event.text.take(DiningQueryGuard.MAX_LENGTH)) }
            ChatUiEvent.SendClicked -> send(localState.value.inputText, fromChip = false)
            is ChatUiEvent.QuickPromptClicked -> send(event.prompt, fromChip = true)
            is ChatUiEvent.RestaurantCardToggled -> localState.update {
                val keys = it.expandedCardKeys
                it.copy(expandedCardKeys = if (event.key in keys) keys - event.key else keys + event.key)
            }
            is ChatUiEvent.OpenMapClicked -> emit(
                ChatUiEffect.OpenMap(name = event.restaurant.name, location = event.restaurant.mapsLocation),
            )
            is ChatUiEvent.BookTableClicked -> emit(ChatUiEffect.OpenUrl(event.restaurant.bookingUrl))
            is ChatUiEvent.RestaurantClicked -> emit(
                ChatUiEffect.NavigateToRestaurant(event.restaurant.messageId, event.restaurant.index),
            )
            ChatUiEvent.ErrorDismissed -> localState.update { it.copy(sendStatus = SendStatus.Idle) }
            ChatUiEvent.RetryClicked -> retry()
            ChatUiEvent.ClearChatClicked -> localState.update { it.copy(showClearConfirmation = true) }
            ChatUiEvent.ClearChatDismissed -> localState.update { it.copy(showClearConfirmation = false) }
            ChatUiEvent.ClearChatConfirmed -> clearChat()
            ChatUiEvent.OpenProfileClicked -> emit(ChatUiEffect.NavigateToProfile)
            ChatUiEvent.OpenBookingHistoryClicked -> emit(ChatUiEffect.NavigateToBookingHistory)
            ChatUiEvent.GroupModeClicked -> localState.update { it.copy(showGroupPicker = true) }
            ChatUiEvent.GroupPickerDismissed -> localState.update { it.copy(showGroupPicker = false) }
            is ChatUiEvent.GroupFriendToggled -> localState.update {
                val ids = it.selectedFriendIds
                it.copy(selectedFriendIds = if (event.friendId in ids) ids - event.friendId else ids + event.friendId)
            }
            ChatUiEvent.GroupModeCleared -> localState.update { it.copy(selectedFriendIds = emptySet()) }
            is ChatUiEvent.OffTopicSuggestionClicked -> send(event.prompt, fromChip = true)
            ChatUiEvent.OffTopicDismissed -> localState.update { it.copy(offTopicNotice = null) }
            ChatUiEvent.ImportFriendsClicked -> {
                localState.update { it.copy(showGroupPicker = false) }
                emit(ChatUiEffect.NavigateToProfile)
            }
        }
    }

    /**
     * @param fromChip true for quick-prompt / suggestion chips: the app offered that text, so
     * tapping it is never throttled and its text is never put back in the input box.
     */
    private fun send(text: String, fromChip: Boolean) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || localState.value.sendStatus == SendStatus.Sending) return

        // Client-side cooldown so rapid typed repeats don't each cost an AI request. Only messages
        // that will really reach the AI count: a message the on-device guard blocks costs nothing,
        // so it must not lock the user out of the suggestion chips it shows.
        val reachesAi = DiningQueryGuard.check(trimmed) == DiningQueryGuard.Result.Allowed
        if (reachesAi) {
            val now = clock.now()
            val last = lastSubmitAt
            if (!fromChip && last != null && now - last < SEND_COOLDOWN) {
                emit(ChatUiEffect.ShowSnackbar("慢慢嚟，等幾秒先再問啦"))
                return
            }
            lastSubmitAt = now
        }

        localState.update { it.copy(inputText = "", sendStatus = SendStatus.Sending, offTopicNotice = null) }
        request(trimmed, isRetry = false, restoreTextOnOffTopic = !fromChip)
    }

    /** Re-asks the AI for the failed message without saving the user's bubble twice; keeps any new typing. */
    private fun retry() {
        val text = (localState.value.sendStatus as? SendStatus.Error)?.retryText ?: return
        localState.update { it.copy(sendStatus = SendStatus.Sending) }
        request(text, isRetry = true)
    }

    private fun request(trimmed: String, isRetry: Boolean, restoreTextOnOffTopic: Boolean = false) {
        viewModelScope.launch {
            // Deleted friends simply drop out of the selection.
            val diningFriends = friends.value.filter { it.id in localState.value.selectedFriendIds }
            sendMessage(trimmed, isRetry, diningFriends)
                .onSuccess { localState.update { it.copy(sendStatus = SendStatus.Idle) } }
                .onFailure { error ->
                    if (error is ChatError.OffTopic) {
                        // Not an error: a friendly nudge back to dining, no retry button. The message
                        // was not kept in the chat, so give typed text back (unless the user has
                        // started typing something new) — they can rephrase instead of retyping.
                        localState.update {
                            it.copy(
                                sendStatus = SendStatus.Idle,
                                offTopicNotice = OffTopicNoticeUi(error.userMessage, error.isLocal),
                                inputText = if (restoreTextOnOffTopic && it.inputText.isBlank()) trimmed else it.inputText,
                            )
                        }
                        return@onFailure
                    }
                    localState.update { state ->
                        state.copy(
                            sendStatus = SendStatus.Error(
                                message = error.toUserMessage(),
                                // Nothing was stored without a key / for blank text, so retrying can't help.
                                retryText = trimmed.takeUnless {
                                    error is ChatError.MissingApiKey || error is ChatError.EmptyMessage
                                },
                            ),
                            // The message was never stored, so give the text back to the user.
                            inputText = if (error is ChatError.MissingApiKey) trimmed else state.inputText,
                        )
                    }
                }
        }
    }

    private fun clearChat() {
        localState.update {
            it.copy(showClearConfirmation = false, expandedCardKeys = emptySet(), sendStatus = SendStatus.Idle)
        }
        viewModelScope.launch {
            clearChatHistory()
            _effects.send(ChatUiEffect.ShowSnackbar("已經清除晒對話紀錄"))
        }
    }

    private fun emit(effect: ChatUiEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private companion object {
        val SEND_COOLDOWN = 3.seconds
    }
}
