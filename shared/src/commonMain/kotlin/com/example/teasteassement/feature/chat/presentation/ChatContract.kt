package com.example.teasteassement.feature.chat.presentation

import com.example.teasteassement.feature.chat.domain.guard.DiningQueryGuard
import androidx.compose.runtime.Immutable

@Immutable
data class ChatUiState(
    val messages: List<ChatMessageUi> = emptyList(),
    val isLoadingHistory: Boolean = false,
    val inputText: String = "",
    val sendStatus: SendStatus = SendStatus.Idle,
    val expandedCardKeys: Set<String> = emptySet(),
    val showClearConfirmation: Boolean = false,
    /** Saved friends for 飯局模式, with who is joining this meal. */
    val groupFriends: List<GroupFriendUi> = emptyList(),
    val showGroupPicker: Boolean = false,
    /** Shown instead of an AI reply when a question isn't about dining. */
    val offTopicNotice: OffTopicNoticeUi? = null,
    val quickPrompts: List<String> = DefaultQuickPrompts,
    /** The 「我嘅訂位」 top-bar icon; hidden while AI phone booking is behind a feature flag. */
    val showBookingHistory: Boolean = false,
) {
    val isSending: Boolean get() = sendStatus is SendStatus.Sending
    val errorMessage: String? get() = (sendStatus as? SendStatus.Error)?.message
    val canRetry: Boolean get() = (sendStatus as? SendStatus.Error)?.retryText != null
    val canSend: Boolean get() = inputText.isNotBlank() && !isSending
    val maxInputLength: Int get() = DiningQueryGuard.MAX_LENGTH
    val canClear: Boolean get() = messages.isNotEmpty() && !isSending
    val diningFriends: List<GroupFriendUi> get() = groupFriends.filter { it.isSelected }
    val isGroupMode: Boolean get() = diningFriends.isNotEmpty()

    /** e.g. "我 + 2位朋友". */
    val groupLabel: String get() = if (isGroupMode) "我 + ${diningFriends.size}位朋友" else "飯局模式"

    companion object {
        val DefaultQuickPrompts = listOf(
            "今日好攰，想食暖笠笠湯麵",
            "Coquitlam 有咩高質日本嘢？",
            "想食清淡少少、唔好太貴",
            "Richmond 有冇正宗港式茶餐廳？",
        )
    }
}

/** "I only help with dining" card with chips that steer back on topic. */
@Immutable
data class OffTopicNoticeUi(
    val message: String,
    /** true = blocked on the device (no AI call was made). */
    val isLocal: Boolean,
    val suggestions: List<String> = DefaultSuggestions,
) {
    companion object {
        val DefaultSuggestions = listOf("Coquitlam 有咩好食？", "想食唔太辣嘅川菜", "Richmond 有冇抵食點心？")
    }
}

@Immutable
data class GroupFriendUi(val id: Long, val nickname: String, val isSelected: Boolean)

@Immutable
sealed interface SendStatus {
    data object Idle : SendStatus
    data object Sending : SendStatus
    /** @param retryText the message to re-ask on 「再試一次」; `null` when retrying can't help (e.g. no API key). */
    data class Error(val message: String, val retryText: String? = null) : SendStatus
}

@Immutable
data class ChatMessageUi(
    val id: Long,
    val isFromUser: Boolean,
    val text: String,
    val restaurants: List<RestaurantCardUi>,
)

@Immutable
data class RestaurantCardUi(
    /** Stable key unique across the whole chat: "<messageId>-<index>". */
    val key: String,
    val messageId: Long,
    val index: Int,
    val name: String,
    val cuisine: String,
    val district: String,
    val address: String?,
    val isAddressVerified: Boolean,
    val priceRange: String?,
    val ratingLabel: String?,
    val signatureDishes: List<String>,
    val reviewSummary: String?,
    val reason: String?,
    val thumbnailUrl: String?,
    val mapsLocation: String,
    /** Official website, or an OpenTable search that always exists (see BookingOption). */
    val bookingUrl: String,
    /** Only set while the Places check is fresh (see OpeningHoursFormatter.isFresh). */
    val openStatus: OpenStatusUi? = null,
    val distanceText: String? = null,
    val transit: TransitPillUi? = null,
    /** Subtle badge when a transit constraint from the question isn't met; null = nothing to flag. */
    val transitConstraintNote: String? = null,
)

@Immutable
data class TransitPillUi(
    val text: String,
    val stationText: String?,
    val mode: TransitPillMode = TransitPillMode.RIDE,
    /** 「目前位置」 / area name; null on old saved cards. */
    val originLabel: String? = null,
)

enum class TransitPillMode { RIDE, WALK, STATION_ONLY }

@Immutable
data class OpenStatusUi(val isOpen: Boolean, val label: String)

sealed interface ChatUiEvent {
    data class InputChanged(val text: String) : ChatUiEvent
    data object SendClicked : ChatUiEvent
    data class QuickPromptClicked(val prompt: String) : ChatUiEvent
    data class RestaurantCardToggled(val key: String) : ChatUiEvent
    data class OpenMapClicked(val restaurant: RestaurantCardUi) : ChatUiEvent
    data class RestaurantClicked(val restaurant: RestaurantCardUi) : ChatUiEvent
    data class BookTableClicked(val restaurant: RestaurantCardUi) : ChatUiEvent
    data object ErrorDismissed : ChatUiEvent
    data object RetryClicked : ChatUiEvent
    data object ClearChatClicked : ChatUiEvent
    data object ClearChatConfirmed : ChatUiEvent
    data object ClearChatDismissed : ChatUiEvent
    data object OpenProfileClicked : ChatUiEvent
    data object OpenBookingHistoryClicked : ChatUiEvent

    // 👥 飯局模式
    data object GroupModeClicked : ChatUiEvent
    data object GroupPickerDismissed : ChatUiEvent
    data class GroupFriendToggled(val friendId: Long) : ChatUiEvent
    data object GroupModeCleared : ChatUiEvent
    data object ImportFriendsClicked : ChatUiEvent

    // Off-topic guardrail
    data class OffTopicSuggestionClicked(val prompt: String) : ChatUiEvent
    data object OffTopicDismissed : ChatUiEvent
}

sealed interface ChatUiEffect {
    data class OpenMap(val name: String, val location: String) : ChatUiEffect
    data object NavigateToProfile : ChatUiEffect
    data object NavigateToBookingHistory : ChatUiEffect
    data class NavigateToRestaurant(val messageId: Long, val index: Int) : ChatUiEffect
    data class OpenUrl(val url: String) : ChatUiEffect
    data class ShowSnackbar(val message: String) : ChatUiEffect
}
