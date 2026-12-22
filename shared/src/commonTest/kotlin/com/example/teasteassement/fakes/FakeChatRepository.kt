package com.example.teasteassement.fakes

import com.example.teasteassement.feature.profile.domain.group.GroupDiningContext
import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.model.MessageAuthor
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.repository.ChatRepository
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.transit.domain.model.TransitConstraints
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [ChatRepository] with a few "knobs" tests can turn:
 * - [replyRestaurants]  what the fake AI recommends
 * - [nextFailure]       make the next send fail with this error
 * - [sendGate]          pause sendMessage until the test completes it (to observe "Sending…")
 * and "spies" tests can inspect: [sentRequests], [clearCalls].
 */
class FakeChatRepository : ChatRepository {
    val messages = MutableStateFlow<List<ChatMessage>>(emptyList())

    var replyRestaurants: List<RestaurantCardInfo> = emptyList()
    var nextFailure: Throwable? = null
    var sendGate: CompletableDeferred<Unit>? = null

    val sentRequests = mutableListOf<Pair<String, TasteProfile>>()
    val retryFlags = mutableListOf<Boolean>()
    val groups = mutableListOf<GroupDiningContext?>()
    val transitConstraintsSent = mutableListOf<TransitConstraints>()
    val enrichDetailCalls = mutableListOf<Pair<Long, Int>>()
    var enrichDetailResult: Result<Unit> = Result.success(Unit)
    var clearCalls = 0
        private set

    override fun observeChatHistory(): Flow<List<ChatMessage>> = messages

    override suspend fun sendMessage(
        text: String,
        profile: TasteProfile,
        isRetry: Boolean,
        group: GroupDiningContext?,
        transitConstraints: TransitConstraints,
    ): Result<ChatMessage> {
        sentRequests += text to profile
        retryFlags += isRetry
        groups += group
        transitConstraintsSent += transitConstraints
        sendGate?.await()

        nextFailure?.let { error ->
            nextFailure = null
            return Result.failure(error)
        }
        if (!isRetry) add(MessageAuthor.USER, text)
        val reply = add(MessageAuthor.ASSISTANT, "收到：$text", replyRestaurants)
        return Result.success(reply)
    }

    override fun observeRestaurant(messageId: Long, index: Int): Flow<RestaurantCardInfo?> =
        messages.map { list -> list.firstOrNull { it.id == messageId }?.restaurants?.getOrNull(index) }

    override suspend fun enrichRestaurantDetail(messageId: Long, index: Int): Result<Unit> {
        enrichDetailCalls += messageId to index
        return enrichDetailResult
    }

    override suspend fun clearHistory() {
        clearCalls++
        messages.value = emptyList()
    }

    private fun add(author: MessageAuthor, text: String, restaurants: List<RestaurantCardInfo> = emptyList()): ChatMessage {
        val message = ChatMessage(
            id = messages.value.size + 1L,
            author = author,
            text = text,
            restaurants = restaurants,
            timestampMillis = 0,
        )
        messages.update { it + message }
        return message
    }
}
