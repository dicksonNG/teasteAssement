package com.example.teasteassement.feature.chat.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// ---- Request ----

@Serializable
data class GenerateContentRequest(
    val contents: List<ContentDto>,
    val systemInstruction: ContentDto? = null,
    val generationConfig: GenerationConfigDto? = null,
)

@Serializable
data class ContentDto(
    /** "user" or "model"; omitted for systemInstruction. */
    val role: String? = null,
    val parts: List<PartDto>,
)

@Serializable
data class PartDto(
    val text: String? = null,
    /** Image (or other binary) input for multimodal requests. */
    val inlineData: InlineDataDto? = null,
)

@Serializable
data class InlineDataDto(
    val mimeType: String,
    /** Base64-encoded bytes. */
    val data: String,
)

@Serializable
data class GenerationConfigDto(
    val responseMimeType: String,
    val responseSchema: JsonObject,
    val temperature: Double? = null,
    /** Omitted when null (model default). */
    val thinkingConfig: ThinkingConfigDto? = null,
    /** Hard cap on billed output tokens per reply. Omitted when null. */
    val maxOutputTokens: Int? = null,
)

/** `thinkingBudget = 0` turns the model's hidden "thinking" off for faster replies. */
@Serializable
data class ThinkingConfigDto(val thinkingBudget: Int)

// ---- Response ----

@Serializable
data class GenerateContentResponse(
    val candidates: List<CandidateDto> = emptyList(),
    val promptFeedback: PromptFeedbackDto? = null,
)

@Serializable
data class CandidateDto(
    val content: ContentDto? = null,
    val finishReason: String? = null,
)

@Serializable
data class PromptFeedbackDto(
    val blockReason: String? = null,
)

// ---- Structured output payload (matches GeminiResponseSchema) ----

@Serializable
data class AssistantReplyDto(
    /** Gemini's own guardrail: true when the question isn't about dining. */
    val isOffTopic: Boolean = false,
    val reply: String,
    val restaurants: List<RestaurantSuggestionDto> = emptyList(),
)

@Serializable
data class RestaurantSuggestionDto(
    val name: String,
    val cuisine: String,
    val district: String,
    val address: String? = null,
    val priceRange: String? = null,
    val rating: Double? = null,
    val signatureDishes: List<String> = emptyList(),
    val reviewSummary: String? = null,
    val reason: String? = null,
)
