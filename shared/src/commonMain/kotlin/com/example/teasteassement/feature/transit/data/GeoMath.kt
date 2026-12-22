package com.example.teasteassement.feature.transit.data

import com.example.teasteassement.core.location.GeoPoint
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_METERS = 6_371_000.0

/** Great-circle (Haversine) distance in metres. */
internal fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
    val lat1 = a.latitude * DEG_TO_RAD
    val lat2 = b.latitude * DEG_TO_RAD
    val dLat = lat2 - lat1
    val dLon = (b.longitude - a.longitude) * DEG_TO_RAD
    val h = sin(dLat / 2) * sin(dLat / 2) + cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * EARTH_RADIUS_METERS * asin(sqrt(h))
}

private const val DEG_TO_RAD = 0.017453292519943295
