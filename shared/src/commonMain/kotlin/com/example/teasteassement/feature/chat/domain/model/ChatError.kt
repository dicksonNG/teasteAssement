package com.example.teasteassement.feature.chat.domain.model

/**
 * Domain-level failures surfaced by chat operations. Each carries a warm Hong Kong
 * Cantonese [userMessage] that presentation can show directly.
 */
sealed class ChatError(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {

    abstract val userMessage: String

    data object EmptyMessage : ChatError("Message is blank") {
        override val userMessage = "打少少字先啦～"
    }

    /**
     * Not about dining. [isLocal] = blocked on the device before any AI call (0 tokens);
     * otherwise Gemini flagged it (`isOffTopic`). Off-topic turns are never stored, so they
     * don't clutter the chat or the AI's context.
     */
    class OffTopic(override val userMessage: String, val isLocal: Boolean) : ChatError("Off-topic request")

    data object MissingApiKey : ChatError("Gemini API key is not configured") {
        override val userMessage =
            "未設定 Gemini API Key 呀～請喺 local.properties 加返 GEMINI_API_KEY 再重新 build。"
    }

    /**
     * Connectivity or capacity failure after all retries/fallbacks.
     * [isServerBusy] is true for 503/429/5xx/timeouts (the AI service is overloaded).
     */
    class Network(
        cause: Throwable,
        val isServerBusy: Boolean = false,
    ) : ChatError("Network request failed", cause) {
        override val userMessage: String
            get() = if (isServerBusy) {
                "AI 伺服器暫時太繁忙，請過幾秒再試下！"
            } else {
                "網絡連線好似有啲問題，檢查下再試多次啦"
            }
    }

    /** 429: the API key's request quota is used up (very low on free-tier keys). */
    class QuotaExceeded(cause: Throwable) : ChatError("Gemini quota exceeded", cause) {
        override val userMessage = "今日 AI 免費額度暫時用晒，請等一兩分鐘再試。如果成日咁，可以喺 Google AI Studio 開通付費。"
    }

    /** Non-retryable rejection from the AI service (e.g. 400/401/403/404: bad key or model). */
    class Service(val statusCode: Int, cause: Throwable) : ChatError("AI service rejected request: $statusCode", cause) {
        override val userMessage =
            "AI 服務設定好似有問題（錯誤 $statusCode），請檢查下 GEMINI_MODEL 同 API Key。"
    }

    class Blocked(val reason: String) : ChatError("Response blocked: $reason") {
        override val userMessage = "呢條問題我暫時答唔到，不如換個講法試下？"
    }

    class InvalidResponse(cause: Throwable? = null) : ChatError("AI response could not be parsed", cause) {
        override val userMessage = "AI 回覆有啲古怪，麻煩再問多次"
    }
}
