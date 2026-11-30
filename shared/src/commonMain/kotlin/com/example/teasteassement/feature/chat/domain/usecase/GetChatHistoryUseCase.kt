package com.example.teasteassement.feature.chat.domain.usecase

import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow

class GetChatHistoryUseCase(
    private val repository: ChatRepository,
) {
    operator fun invoke(): Flow<List<ChatMessage>> = repository.observeChatHistory()
}
