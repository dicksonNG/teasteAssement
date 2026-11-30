package com.example.teasteassement.feature.chat.domain.usecase

import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow

class GetRestaurantDetailUseCase(
    private val repository: ChatRepository,
) {
    operator fun invoke(messageId: Long, index: Int): Flow<RestaurantCardInfo?> =
        repository.observeRestaurant(messageId, index)
}
