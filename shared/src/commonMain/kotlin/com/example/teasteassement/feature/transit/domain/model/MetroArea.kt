package com.example.teasteassement.feature.transit.domain.model

import com.example.teasteassement.core.location.GeoPoint

data class MetroArea(val id: String, val name: String, val city: String, val centroid: GeoPoint)
