package com.example.teasteassement.feature.chat.presentation.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.teasteassement.BuildKonfig
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState

@Composable
actual fun RestaurantMapView(
    latitude: Double,
    longitude: Double,
    restaurantName: String,
    address: String,
    modifier: Modifier,
) {
    // Without a Maps SDK key Google Maps renders blank tiles, and without Google Play services
    // (e.g. Huawei devices, AOSP emulators) it shows a raw system error; use a static preview instead.
    val context = LocalContext.current
    val hasPlayServices = remember {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }
    val unavailableReason = when {
        BuildKonfig.MAPS_API_KEY.isBlank() -> "喺 local.properties 加入 MAPS_API_KEY 就可以睇互動地圖"
        !hasPlayServices -> "呢部裝置冇 Google Play 服務，未能顯示互動地圖，\n可以撳下面「喺地圖搵」。"
        else -> null
    }
    if (unavailableReason != null) {
        MapUnavailablePlaceholder(
            message = unavailableReason,
            latitude = latitude,
            longitude = longitude,
            modifier = modifier,
        )
        return
    }

    val target = remember(latitude, longitude) { LatLng(latitude, longitude) }
    val cameraPositionState = rememberCameraPositionState(key = "$latitude,$longitude") {
        position = CameraPosition.fromLatLngZoom(target, ZOOM)
    }
    val markerState = remember(target) { MarkerState(position = target) }

    GoogleMap(
        modifier = modifier,
        cameraPositionState = cameraPositionState,
        uiSettings = MapUiSettings(
            zoomControlsEnabled = true,
            mapToolbarEnabled = false,
            myLocationButtonEnabled = false,
        ),
    ) {
        Marker(state = markerState, title = restaurantName, snippet = address)
    }
}

/** ~500 m around the pin on a phone-width map. */
private const val ZOOM = 15.5f
