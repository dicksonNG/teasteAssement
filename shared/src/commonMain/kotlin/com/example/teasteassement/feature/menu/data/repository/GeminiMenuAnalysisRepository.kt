package com.example.teasteassement.feature.menu.data.repository

import com.example.teasteassement.core.common.AppLog
import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.chat.data.remote.GeminiApi
import com.example.teasteassement.feature.chat.data.remote.dto.ContentDto
import com.example.teasteassement.feature.chat.data.remote.dto.GenerateContentRequest
import com.example.teasteassement.feature.chat.data.remote.dto.GenerationConfigDto
import com.example.teasteassement.feature.chat.data.remote.dto.InlineDataDto
import com.example.teasteassement.feature.chat.data.remote.dto.PartDto
import com.example.teasteassement.feature.menu.data.remote.MenuAnalysisDto
import com.example.teasteassement.feature.menu.data.remote.MenuPromptFactory
import com.example.teasteassement.feature.menu.data.remote.toDomain
import com.example.teasteassement.feature.menu.domain.model.MenuAnalysisError
import com.example.teasteassement.feature.menu.domain.model.MenuAnalysisResult
import com.example.teasteassement.feature.menu.domain.repository.MenuAnalysisRepository
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Sends the menu photo (base64 JPEG `inlineData`) plus a text prompt to Gemini in one
 * multimodal request, with Structured Output so the reply parses into [MenuAnalysisResult].
 * Reuses [GeminiApi], so it gets the same retry / fallback-model behaviour as chat.
 */
class GeminiMenuAnalysisRepository(
    private val geminiApi: GeminiApi,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher,
) : MenuAnalysisRepository {

    @OptIn(ExperimentalEncodingApi::class)
    override suspend fun analyzeMenu(
        imageJpeg: ByteArray,
        diningPartySize: Int,
        extraPrompt: String?,
        tasteProfile: TasteProfile,
        restaurantName: String?,
    ): Result<MenuAnalysisResult> = withContext(ioDispatcher) {
        if (!geminiApi.hasApiKey) return@withContext Result.failure(MenuAnalysisError.MissingApiKey())

        suspendRunCatching {
            val request = GenerateContentRequest(
                systemInstruction = ContentDto(parts = listOf(PartDto(MenuPromptFactory.systemInstruction(tasteProfile)))),
                contents = listOf(
                    ContentDto(
                        role = "user",
                        parts = listOf(
                            PartDto(inlineData = InlineDataDto(mimeType = "image/jpeg", data = Base64.encode(imageJpeg))),
                            PartDto(text = MenuPromptFactory.userPrompt(diningPartySize, extraPrompt, restaurantName)),
                        ),
                    ),
                ),
                generationConfig = GenerationConfigDto(
                    responseMimeType = "application/json",
                    responseSchema = MenuPromptFactory.responseSchema,
                    temperature = 0.3,
                ),
            )
            val raw = geminiApi.generateContent(request).candidates.firstOrNull()
                ?.content?.parts.orEmpty().mapNotNull { it.text }.joinToString("")
            if (raw.isBlank()) throw MenuAnalysisError.Unreadable()
            json.decodeFromString(MenuAnalysisDto.serializer(), raw).toDomain()
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(it.toMenuError()) },
        )
    }

    private fun Throwable.toMenuError(): MenuAnalysisError = when (this) {
        is MenuAnalysisError -> this
        is SerializationException -> MenuAnalysisError.Unreadable(this)
        is HttpRequestTimeoutException -> MenuAnalysisError.ServerBusy(this)
        is ResponseException -> when (val status = response.status.value) {
            429 -> MenuAnalysisError.QuotaExceeded(this)
            in 500..599 -> MenuAnalysisError.ServerBusy(this)
            400 -> MenuAnalysisError.Unreadable(this)
            else -> MenuAnalysisError.Network(this).also { AppLog.d("MenuAnalysis: HTTP $status") }
        }
        else -> MenuAnalysisError.Network(this)
    }
}
