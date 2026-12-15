package com.example.teasteassement.feature.booking.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

// Vapi REST API — https://docs.vapi.ai/api-reference/calls/create

data class VapiConfig(
    val apiKey: String,
    val phoneNumberId: String,
) {
    val isConfigured: Boolean get() = apiKey.isNotBlank() && phoneNumberId.isNotBlank()
}

@Serializable
data class VapiCreateCallRequest(
    val phoneNumberId: String,
    val customer: VapiCustomer,
    /** A transient assistant defined inline for this one call. */
    val assistant: VapiAssistant,
)

@Serializable
data class VapiCustomer(
    /** E.164, e.g. "+16045550123". */
    val number: String,
    val name: String? = null,
)

@Serializable
data class VapiAssistant(
    val firstMessage: String,
    val model: VapiModel,
)

@Serializable
data class VapiModel(
    val provider: String = "openai",
    val model: String = "gpt-4o",
    val messages: List<VapiModelMessage>,
)

@Serializable
data class VapiModelMessage(val role: String, val content: String)

/** Subset of the Call object returned by POST /call and GET /call/{id}. */
@Serializable
data class VapiCall(
    val id: String,
    /** queued | ringing | in-progress | forwarding | ended */
    val status: String? = null,
    val endedReason: String? = null,
    val transcript: String? = null,
    val summary: String? = null,
    val analysis: VapiAnalysis? = null,
    val artifact: VapiArtifact? = null,
    val messages: List<VapiCallMessage> = emptyList(),
)

@Serializable
data class VapiAnalysis(
    val summary: String? = null,
    /** Usually "true"/"false" (string) but may be a boolean. */
    val successEvaluation: JsonElement? = null,
)

@Serializable
data class VapiArtifact(
    val transcript: String? = null,
    val messages: List<VapiCallMessage> = emptyList(),
)

@Serializable
data class VapiCallMessage(
    /** bot | assistant | user | system | tool_calls … */
    val role: String? = null,
    val message: String? = null,
)
