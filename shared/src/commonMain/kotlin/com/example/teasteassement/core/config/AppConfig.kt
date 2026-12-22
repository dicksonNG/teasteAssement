package com.example.teasteassement.core.config

/** Build-level settings supplied by each platform entry point. */
data class AppConfig(
    /** Debug builds only: serve sample AI replies when Gemini is busy/unreachable. */
    val useMockAiFallback: Boolean,
    /** Debug builds only: use OpenStreetMap geocoding when the platform geocoder is missing. */
    val useOsmGeocoderFallback: Boolean = useMockAiFallback,
    /** Debug builds only: print diagnostic logs (never API keys) to logcat / Xcode console. */
    val debugLogging: Boolean = useMockAiFallback,
    val features: FeatureFlags = FeatureFlags(),
)
