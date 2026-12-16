package com.example.teasteassement.feature.chat.presentation.detail

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.example.teasteassement.core.designsystem.IconText
import com.example.teasteassement.core.designsystem.AppIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToLong

/**
 * Interactive map centred on the restaurant with a pin showing [restaurantName] / [address].
 * - Android: Google Maps Compose (`GoogleMap` + `Marker`), key from `MAPS_API_KEY` via the manifest;
 *   falls back to [MapUnavailablePlaceholder] when the key is blank.
 * - iOS: MapKit `MKMapView` via `UIKitView` (no key or extra dependency needed).
 */
@Composable
expect fun RestaurantMapView(
    latitude: Double,
    longitude: Double,
    restaurantName: String,
    address: String,
    modifier: Modifier = Modifier,
)

@Composable
fun MapUnavailablePlaceholder(
    message: String,
    modifier: Modifier = Modifier,
    latitude: Double? = null,
    longitude: Double? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.background(Brush.verticalGradient(listOf(colors.secondaryContainer, colors.tertiaryContainer))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Icon(AppIcons.Map, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(40.dp))
        if (latitude != null && longitude != null) {
            IconText(
                icon = AppIcons.Place,
                text = "${latitude.format5()}, ${longitude.format5()}",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSecondaryContainer,
            )
        }
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSecondaryContainer,
            textAlign = TextAlign.Center,
        )
    }
}

private fun Double.format5(): String = ((this * 100_000).roundToLong() / 100_000.0).toString()
