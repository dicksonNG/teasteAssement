package com.example.teasteassement.core.location

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined

@Composable
actual fun RequestLocationPermission() {
    // Kept alive while the screen is shown so the system prompt isn't dismissed early.
    val manager = remember { CLLocationManager() }
    LaunchedEffect(Unit) {
        if (manager.authorizationStatus == kCLAuthorizationStatusNotDetermined) {
            manager.requestWhenInUseAuthorization()
        }
    }
}
