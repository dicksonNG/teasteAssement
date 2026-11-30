package com.example.teasteassement.feature.profile.domain.usecase

import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.profile.domain.repository.TasteProfileRepository
import kotlinx.coroutines.flow.Flow

class GetTasteProfileUseCase(
    private val repository: TasteProfileRepository,
) {
    operator fun invoke(): Flow<TasteProfile> = repository.observeTasteProfile()
}
