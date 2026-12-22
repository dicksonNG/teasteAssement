package com.example.teasteassement.feature.chat.domain.usecase

import com.example.teasteassement.feature.chat.domain.guard.DiningQueryGuard
import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import com.example.teasteassement.feature.profile.domain.group.GroupTasteMerger
import com.example.teasteassement.feature.chat.domain.model.ChatError
import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.repository.ChatRepository
import com.example.teasteassement.feature.profile.domain.repository.TasteProfileRepository
import com.example.teasteassement.feature.transit.domain.TransitConstraintParser
import kotlinx.coroutines.flow.first

/**
 * Sends a user message, enriching the AI request with the current taste profile — merged with
 * the chosen friends' taste cards when 飯局模式 is on, so the AI satisfies everyone at the table.
 */
class SendMessageUseCase(
    private val chatRepository: ChatRepository,
    private val tasteProfileRepository: TasteProfileRepository,
) {
    suspend operator fun invoke(
        text: String,
        isRetry: Boolean = false,
        diningFriends: List<FriendProfile> = emptyList(),
    ): Result<ChatMessage> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Result.failure(ChatError.EmptyMessage)
        // Zero-cost pre-filter: off-topic or over-long input never reaches the network.
        val verdict = DiningQueryGuard.check(trimmed)
        if (verdict is DiningQueryGuard.Result.Blocked) {
            return Result.failure(ChatError.OffTopic(DiningQueryGuard.refusalMessage(verdict.reason), isLocal = true))
        }
        val profile = tasteProfileRepository.observeTasteProfile().first()
        val group = diningFriends.takeIf { it.isNotEmpty() }?.let { GroupTasteMerger.merge(profile, it) }
        // Parsed on device (zero tokens). On retry the same text is re-sent, so the same constraints apply.
        val constraints = TransitConstraintParser.parse(trimmed)
        return chatRepository.sendMessage(trimmed, profile, isRetry, group, constraints)
    }
}
