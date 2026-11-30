package com.example.teasteassement.core.platform

/**
 * Opens an external maps app searching for a restaurant.
 * Android: Google Maps app → any geo handler → browser.
 * iOS: Google Maps app (`comgooglemaps://`) → Apple Maps.
 */
expect class MapNavigator {
    /** @return `true` if some app accepted the request. */
    fun openRestaurant(name: String, location: String): Boolean

    /** Starts turn-by-turn directions to exact coordinates. @return `true` if some app accepted it. */
    fun navigateTo(name: String, latitude: Double, longitude: Double): Boolean
}

internal fun mapSearchQuery(name: String, location: String): String =
    listOf(name, location).map(String::trim).filter(String::isNotEmpty).joinToString(", ")
