package com.example.teasteassement.feature.menu.domain.usecase

import com.example.teasteassement.feature.menu.domain.model.BillEstimate
import com.example.teasteassement.feature.menu.domain.model.MenuAnalysisError
import com.example.teasteassement.feature.menu.domain.model.MenuAnalysisResult
import com.example.teasteassement.feature.menu.domain.repository.MenuAnalysisRepository
import com.example.teasteassement.feature.profile.domain.model.TasteProfile

/**
 * Validates the photo, asks the AI to read the menu, then does the bill arithmetic itself:
 * the AI's job is reading prices, not adding them up.
 */
class AnalyzeMenuImageUseCase(
    private val repository: MenuAnalysisRepository,
) {
    suspend operator fun invoke(
        imageBytes: ByteArray,
        diningPartySize: Int,
        extraPrompt: String?,
        tasteProfile: TasteProfile,
        restaurantName: String? = null,
    ): Result<MenuAnalysisResult> {
        if (imageBytes.isEmpty()) return Result.failure(MenuAnalysisError.InvalidImage("揀咗嘅相讀唔到，請再揀過。"))
        if (imageBytes.size > MAX_IMAGE_BYTES) return Result.failure(MenuAnalysisError.InvalidImage("張相太大，請再試過。"))
        val partySize = diningPartySize.coerceIn(MIN_PARTY, MAX_PARTY)

        return repository.analyzeMenu(
            imageJpeg = imageBytes,
            diningPartySize = partySize,
            extraPrompt = extraPrompt?.trim()?.takeIf { it.isNotEmpty() },
            tasteProfile = tasteProfile,
            restaurantName = restaurantName,
        ).map { result ->
            val bill = BillEstimate.forDishes(result.recommendedDishes)
                ?: result.estimatedSubtotalCad?.takeIf { it > 0 }?.let(BillEstimate::fromSubtotal)
            result.copy(
                bill = bill,
                estimatedSubtotalCad = bill?.subtotalCad,
                estimatedTotalWithTaxAndTipCad = bill?.summary,
            )
        }
    }

    private companion object {
        const val MIN_PARTY = 1
        const val MAX_PARTY = 20
        const val MAX_IMAGE_BYTES = 4 * 1024 * 1024
    }
}
