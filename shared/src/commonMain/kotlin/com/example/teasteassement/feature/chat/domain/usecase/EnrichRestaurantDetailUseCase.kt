package com.example.teasteassement.feature.chat.domain.usecase

import com.example.teasteassement.feature.chat.domain.repository.ChatRepository

/**
 * Runs the one-off Google Places lookup for a restaurant when its detail screen opens.
 * Idempotent: a card that already has its place details returns success without a network call.
 */
class EnrichRestaurantDetailUseCase(private val chatRepository: ChatRepository) {
    suspend operator fun invoke(messageId: Long, index: Int): Result<Unit> =
        chatRepository.enrichRestaurantDetail(messageId, index)
}
