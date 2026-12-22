package com.example.teasteassement.feature.transit.data

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.data.skytrain.SkyTrainNetworkData
import com.example.teasteassement.feature.transit.domain.model.MetroArea
import com.example.teasteassement.feature.transit.domain.repository.MetroAreaDirectory

/** Coarse home areas: every SkyTrain station plus a few well-known neighbourhoods without a station. */
class StaticMetroAreaDirectory : MetroAreaDirectory {
    override val all: List<MetroArea> =
        (SkyTrainNetworkData.stations.map {
            MetroArea("station_${it.id}", "${it.name} 站", GeoPoint(it.latitude, it.longitude))
        } + NEIGHBOURHOODS).sortedBy { it.name }

    private val byId = all.associateBy { it.id }

    override fun byId(id: String): MetroArea? = byId[id]

    override fun nearest(point: GeoPoint): MetroArea = all.minBy { haversineMeters(point, it.centroid) }

    private companion object {
        fun area(id: String, name: String, lat: Double, lon: Double) = MetroArea("area_$id", name, GeoPoint(lat, lon))

        val NEIGHBOURHOODS = listOf(
            area("kitsilano", "Kitsilano", 49.2680, -123.1625),
            area("lonsdale", "Lonsdale (North Vancouver)", 49.3100, -123.0820),
            area("steveston", "Steveston", 49.1262, -123.1853),
            area("cloverdale", "Cloverdale", 49.1050, -122.7350),
            area("ladner", "Ladner", 49.0890, -123.0820),
            area("langley_city", "Langley City", 49.1040, -122.6600),
            area("walnut_grove", "Walnut Grove", 49.1700, -122.6350),
            area("port_moody_centre", "Port Moody Centre", 49.2830, -122.8310),
            area("maple_ridge", "Maple Ridge", 49.2194, -122.5984),
            area("fleetwood", "Fleetwood", 49.1500, -122.8000),
            area("newton", "Newton", 49.1300, -122.8450),
            area("dunbar", "Dunbar", 49.2500, -123.1850),
            area("kerrisdale", "Kerrisdale", 49.2340, -123.1550),
            area("mount_pleasant", "Mount Pleasant", 49.2640, -123.1000),
            area("deep_cove", "Deep Cove", 49.3290, -122.9540),
        )
    }
}
