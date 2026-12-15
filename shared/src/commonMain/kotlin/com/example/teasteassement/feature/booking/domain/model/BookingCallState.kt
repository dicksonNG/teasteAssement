package com.example.teasteassement.feature.booking.domain.model

/** Lifecycle of one real AI booking phone call placed through Vapi. */
sealed interface BookingCallState {
    data object Idle : BookingCallState

    data class Dialing(val callId: String) : BookingCallState

    data class InProgress(
        val callId: String,
        /** Short human-readable status, e.g. "AI 同餐廳傾緊". */
        val liveStatus: String,
        /** Dialogue so far, each line prefixed "AI:" or "店員:". */
        val liveTranscriptLines: List<String>,
    ) : BookingCallState

    data class Completed(
        val isConfirmed: Boolean,
        val summary: String,
        val transcript: String?,
    ) : BookingCallState

    data class Failed(val reason: String) : BookingCallState
}
