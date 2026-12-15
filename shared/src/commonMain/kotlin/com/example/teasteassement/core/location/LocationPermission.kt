package com.example.teasteassement.core.location

import androidx.compose.runtime.Composable

/**
 * Asks once (per screen session) for "while in use" location permission if it hasn't been
 * granted. Denying is fine: features that need location simply stay hidden.
 * - Android: system runtime-permission dialog (coarse + fine).
 * - iOS: CLLocationManager.requestWhenInUseAuthorization().
 */
@Composable
expect fun RequestLocationPermission()
