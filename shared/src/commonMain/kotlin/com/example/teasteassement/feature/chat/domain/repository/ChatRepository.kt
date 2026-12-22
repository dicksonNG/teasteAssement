package com.example.teasteassement.feature.chat.domain.repository

import com.example.teasteassement.feature.profile.domain.group.GroupDiningContext
import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.transit.domain.model.TransitConstraints
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    /** Full conversation history, oldest first. */
    fun observeChatHistory(): Flow<List<ChatMessage>>

    /**
     * Persists the user's [text], asks the AI for a reply personalised by [profile],
     * persists the reply and returns it. Failures are returned as [com.example.teasteassement.feature.chat.domain.model.ChatError].
     */
    /**
     * Sends [text] to the AI and stores the reply.
     * @param isRetry `true` when re-asking after a failure: the user's message is already stored,
     *   so it must not be saved (and shown) a second time.
     * @param group everyone at the table when 飯局模式 is on; `null` = just me.
     */
    suspend fun sendMessage(
        text: String,
        profile: TasteProfile,
        isRetry: Boolean = false,
        group: GroupDiningContext? = null,
        transitConstraints: TransitConstraints = TransitConstraints(),
    ): Result<ChatMessage>

    /** The [index]-th restaurant of message [messageId]; emits `null` if it no longer exists. */
    fun observeRestaurant(messageId: Long, index: Int): Flow<RestaurantCardInfo?>

    /** Fetches Places details once for the [index]-th restaurant of [messageId] and saves them into the card JSON. */
    suspend fun enrichRestaurantDetail(messageId: Long, index: Int): Result<Unit>

    suspend fun clearHistory()
}
