package com.example.teasteassement.feature.menu.domain.model

/** Menu-scan failures with Cantonese copy for the UI. */
sealed class MenuAnalysisError(val userMessage: String, cause: Throwable? = null) : Exception(userMessage, cause) {
    class InvalidImage(userMessage: String) : MenuAnalysisError(userMessage)
    class MissingApiKey : MenuAnalysisError("未設定 Gemini API Key，暫時睇唔到 menu。")
    class ServerBusy(cause: Throwable) : MenuAnalysisError("AI 伺服器暫時太繁忙，請過幾秒再試下！", cause)
    class QuotaExceeded(cause: Throwable) : MenuAnalysisError("今日 AI 免費額度暫時用晒，請等一兩分鐘再試。如果成日咁，可以喺 Google AI Studio 開通付費。", cause)
    class Network(cause: Throwable) : MenuAnalysisError("網絡好似有啲問題，檢查下連線再試多次啦", cause)
    class Unreadable(cause: Throwable? = null) : MenuAnalysisError("AI 睇唔清楚呢張相，試下影近啲、光啲再試。", cause)
}
