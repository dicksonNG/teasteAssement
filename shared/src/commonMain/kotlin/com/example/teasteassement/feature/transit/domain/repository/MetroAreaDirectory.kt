package com.example.teasteassement.feature.transit.domain.repository

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.domain.model.MetroArea

interface MetroAreaDirectory {
    val all: List<MetroArea>
    fun byId(id: String): MetroArea?
    fun nearest(point: GeoPoint): MetroArea
}
