package com.example.teasteassement.feature.menu.domain.repository

import com.example.teasteassement.feature.menu.domain.model.MenuAnalysisResult
import com.example.teasteassement.feature.profile.domain.model.TasteProfile

interface MenuAnalysisRepository {
    /** Failures are [com.example.teasteassement.feature.menu.domain.model.MenuAnalysisError]. */
    suspend fun analyzeMenu(
        imageJpeg: ByteArray,
        diningPartySize: Int,
        extraPrompt: String?,
        tasteProfile: TasteProfile,
        restaurantName: String?,
    ): Result<MenuAnalysisResult>
}
