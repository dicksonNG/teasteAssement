package com.example.teasteassement.feature.booking.data.remote

import com.example.teasteassement.feature.booking.domain.model.BookingCallState
import kotlinx.serialization.json.JsonPrimitive

/** Maps Vapi's call object to our domain [BookingCallState]. */
internal fun VapiCall.toCallState(): BookingCallState = when (status) {
    "ended" -> endedState()
    "in-progress", "forwarding" -> BookingCallState.InProgress(
        callId = id,
        liveStatus = if (status == "forwarding") "轉駁緊電話" else "AI 同餐廳傾緊",
        liveTranscriptLines = transcriptLines(),
    )
    else -> BookingCallState.Dialing(callId = id) // queued, ringing, unknown
}

private fun VapiCall.endedState(): BookingCallState {
    val reason = endedReason.orEmpty()
    when {
        "did-not-answer" in reason || "no-answer" in reason -> return BookingCallState.Failed("餐廳冇人聽電話，遲啲再試或者自己打過去啦。")
        "busy" in reason -> return BookingCallState.Failed("餐廳電話傳出忙音，遲啲再試下。")
        "voicemail" in reason -> return BookingCallState.Failed("轉咗去留言信箱，AI 冇留言，未能訂位。")
        "error" in reason || "failed" in reason -> return BookingCallState.Failed("通話出錯（$reason），請再試。")
    }
    val lines = transcriptLines()
    val confirmed = (analysis?.successEvaluation as? JsonPrimitive)?.content?.lowercase() in setOf("true", "pass")
    return BookingCallState.Completed(
        isConfirmed = confirmed,
        summary = analysis?.summary ?: summary ?: if (confirmed) "訂位成功。" else "未能確認訂位，請睇下對話內容。",
        transcript = transcript ?: lines.joinToString("\n").ifBlank { null },
    )
}

/** Dialogue lines as "AI: …" / "店員: …", from structured messages or the plain transcript. */
internal fun VapiCall.transcriptLines(): List<String> {
    val structured = (artifact?.messages?.takeIf { it.isNotEmpty() } ?: messages)
        .mapNotNull { message ->
            val text = message.message?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            when (message.role) {
                "bot", "assistant" -> "AI: $text"
                "user" -> "店員: $text"
                else -> null // system prompt, tool calls…
            }
        }
    if (structured.isNotEmpty()) return structured

    return (artifact?.transcript ?: transcript).orEmpty()
        .lines()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .map { line -> if (line.startsWith("User:")) "店員:" + line.removePrefix("User:") else line }
}
