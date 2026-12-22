package com.example.teasteassement.core.config

/** Compile-time/product switches supplied through [AppConfig]. */
data class FeatureFlags(
    /** AI phone booking (Vapi) and the chat top-bar booking history entry. */
    val voiceBooking: Boolean = false,
)
