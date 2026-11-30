package com.example.teasteassement.feature.chat.presentation.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.MapKit.MKCoordinateRegionMakeWithDistance
import platform.MapKit.MKMapView
import platform.MapKit.MKPointAnnotation

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun RestaurantMapView(
    latitude: Double,
    longitude: Double,
    restaurantName: String,
    address: String,
    modifier: Modifier,
) {
    UIKitView(
        factory = { MKMapView() },
        modifier = modifier,
        update = { mapView ->
            val coordinate = CLLocationCoordinate2DMake(latitude, longitude)
            // Distances are the full span, so 1,000 m ≈ a 500 m radius around the restaurant.
            mapView.setRegion(
                MKCoordinateRegionMakeWithDistance(coordinate, REGION_SPAN_METERS, REGION_SPAN_METERS),
                animated = false,
            )
            mapView.removeAnnotations(mapView.annotations)
            val pin = MKPointAnnotation()
            pin.setCoordinate(coordinate)
            pin.setTitle(restaurantName)
            pin.setSubtitle(address)
            mapView.addAnnotation(pin)
            mapView.selectAnnotation(pin, animated = false)
        },
    )
}

private const val REGION_SPAN_METERS = 1_000.0
