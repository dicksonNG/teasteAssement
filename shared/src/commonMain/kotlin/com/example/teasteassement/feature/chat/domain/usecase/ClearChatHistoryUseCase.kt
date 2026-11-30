package com.example.teasteassement.feature.chat.domain.usecase

import com.example.teasteassement.feature.chat.domain.repository.ChatRepository

class ClearChatHistoryUseCase(
    private val repository: ChatRepository,
) {
    suspend operator fun invoke() = repository.clearHistory()
}
