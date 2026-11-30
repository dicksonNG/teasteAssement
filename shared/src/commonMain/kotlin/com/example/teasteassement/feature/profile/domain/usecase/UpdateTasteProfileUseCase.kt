package com.example.teasteassement.feature.profile.domain.usecase

import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.profile.domain.repository.TasteProfileRepository

/**
 * Applies [transform] to the stored profile and persists the result, normalising
 * free-text lists (trimmed, blank-free, de-duplicated) so storage stays clean.
 */
class UpdateTasteProfileUseCase(
    private val repository: TasteProfileRepository,
) {
    suspend operator fun invoke(transform: (TasteProfile) -> TasteProfile): TasteProfile =
        repository.updateTasteProfile { current ->
            transform(current).normalized()
        }

    private fun TasteProfile.normalized(): TasteProfile = copy(
        preferredCuisines = preferredCuisines.cleaned(),
        dynamicTags = dynamicTags.cleaned().takeLast(MAX_DYNAMIC_TAGS),
    )

    private fun List<String>.cleaned(): List<String> =
        map(String::trim).filter(String::isNotEmpty).distinct()

    private companion object {
        const val MAX_DYNAMIC_TAGS = 50
    }
}
