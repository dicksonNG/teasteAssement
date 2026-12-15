package com.example.teasteassement.feature.chat.domain.model

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Great-circle distance (Haversine formula) in kilometres. */
fun calculateDistanceKm(from: GeoPoint, to: GeoPoint): Double {
    val dLat = (to.latitude - from.latitude).toRadians()
    val dLon = (to.longitude - from.longitude).toRadians()
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(from.latitude.toRadians()) * cos(to.latitude.toRadians()) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * EARTH_RADIUS_KM * asin(sqrt(a))
}

/**
 * "850 m · 行路約 11 分鐘" (under 1 km nobody drives), "2.4 km · 開車約 5 分鐘".
 * Times are rough straight-line estimates ([WALKING_SPEED_KMH] / [AVERAGE_CITY_SPEED_KMH]),
 * so real routes (bridges, traffic) can take longer.
 */
fun formatDistanceAndDriveTime(distanceKm: Double): String {
    if (distanceKm < 1.0) {
        val metres = (distanceKm * 1000 / 10).roundToInt() * 10
        val walkMinutes = ceil(distanceKm / WALKING_SPEED_KMH * 60).toInt().coerceAtLeast(1)
        return "$metres m · 行路約 $walkMinutes 分鐘"
    }
    val km = (distanceKm * 10).roundToInt() / 10.0
    val driveMinutes = ceil(distanceKm / AVERAGE_CITY_SPEED_KMH * 60).toInt().coerceAtLeast(1)
    return "$km km · 開車約 $driveMinutes 分鐘"
}

private fun Double.toRadians() = this * PI / 180.0

private const val EARTH_RADIUS_KM = 6371.0
private const val AVERAGE_CITY_SPEED_KMH = 30.0
private const val WALKING_SPEED_KMH = 5.0
