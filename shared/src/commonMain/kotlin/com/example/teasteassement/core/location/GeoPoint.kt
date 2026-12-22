package com.example.teasteassement.core.location

/** A WGS84 coordinate. Pure value type shared by chat, transit and booking. */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
)
