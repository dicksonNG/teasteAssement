package com.example.teasteassement.feature.booking.domain.model

/** Failures with Cantonese copy that presentation can show directly. */
sealed class VoiceBookingError(
    val userMessage: String,
    cause: Throwable? = null,
) : Exception(userMessage, cause) {
    /** The form is incomplete or invalid; nothing was dialled. */
    class InvalidInput(userMessage: String) : VoiceBookingError(userMessage)

    /** The call could not be placed (auth, network, provider error…). */
    class CallFailed(userMessage: String, cause: Throwable? = null) : VoiceBookingError(userMessage, cause)
}
