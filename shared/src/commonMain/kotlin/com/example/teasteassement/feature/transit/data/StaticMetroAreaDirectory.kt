package com.example.teasteassement.feature.transit.data

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.data.skytrain.SkyTrainNetworkData
import com.example.teasteassement.feature.transit.domain.model.MetroArea
import com.example.teasteassement.feature.transit.domain.repository.MetroAreaDirectory

/** Coarse home areas: every SkyTrain station plus a few well-known neighbourhoods without a station. */
class StaticMetroAreaDirectory : MetroAreaDirectory {
    override val all: List<MetroArea> =
        (SkyTrainNetworkData.stations.map {
            MetroArea("station_${it.id}", "${it.name} 站", STATION_CITY[it.id] ?: "Metro Vancouver", GeoPoint(it.latitude, it.longitude))
        } + NEIGHBOURHOODS).sortedBy { it.name }

    private val byId = all.associateBy { it.id }

    override fun byId(id: String): MetroArea? = byId[id]

    override fun nearest(point: GeoPoint): MetroArea = all.minBy { haversineMeters(point, it.centroid) }

    private companion object {
        fun area(id: String, name: String, city: String, lat: Double, lon: Double) =
            MetroArea("area_$id", name, city, GeoPoint(lat, lon))

        /** Municipality of each SkyTrain station, by GTFS stop id. */
        val STATION_CITY = mapOf(
            "12034" to "Vancouver",
            "99901" to "Richmond",
            "99902" to "Richmond",
            "99903" to "Richmond",
            "99904" to "Richmond",
            "99905" to "Richmond",
            "99906" to "Richmond",
            "99907" to "Richmond",
            "99908" to "Vancouver",
            "99909" to "Vancouver",
            "99910" to "Vancouver",
            "99911" to "Vancouver",
            "99912" to "Vancouver",
            "99913" to "Vancouver",
            "99914" to "Vancouver",
            "99915" to "Vancouver",
            "99916" to "Vancouver",
            "99917" to "Vancouver",
            "99918" to "Vancouver",
            "99919" to "Vancouver",
            "99920" to "Burnaby",
            "99921" to "Burnaby",
            "99922" to "Burnaby",
            "99923" to "Burnaby",
            "99924" to "Burnaby",
            "99925" to "Burnaby",
            "99926" to "Burnaby",
            "99927" to "Coquitlam",
            "99928" to "Port Moody",
            "99929" to "Port Moody",
            "99930" to "Coquitlam",
            "99931" to "Coquitlam",
            "99932" to "Coquitlam",
            "99933" to "Vancouver",
            "99934" to "Vancouver",
            "99935" to "Vancouver",
            "99936" to "Vancouver",
            "99937" to "Vancouver",
            "99938" to "Vancouver",
            "99939" to "Vancouver",
            "99940" to "Burnaby",
            "99941" to "Burnaby",
            "99942" to "Burnaby",
            "99943" to "Burnaby",
            "99944" to "New Westminster",
            "99945" to "New Westminster",
            "99946" to "New Westminster",
            "99947" to "New Westminster",
            "99948" to "New Westminster",
            "99949" to "Surrey",
            "99950" to "Surrey",
            "99951" to "Surrey",
            "99952" to "Surrey",
            "99959" to "Richmond",
        )

        val NEIGHBOURHOODS = listOf(
            area("kitsilano", "Kitsilano", "Vancouver", 49.2680, -123.1625),
            area("lonsdale", "Lonsdale (North Vancouver)", "North Vancouver", 49.3100, -123.0820),
            area("steveston", "Steveston", "Richmond", 49.1262, -123.1853),
            area("cloverdale", "Cloverdale", "Surrey", 49.1050, -122.7350),
            area("ladner", "Ladner", "Delta", 49.0890, -123.0820),
            area("langley_city", "Langley City", "Langley", 49.1040, -122.6600),
            area("walnut_grove", "Walnut Grove", "Langley", 49.1700, -122.6350),
            area("port_moody_centre", "Port Moody Centre", "Port Moody", 49.2830, -122.8310),
            area("maple_ridge", "Maple Ridge", "Maple Ridge", 49.2194, -122.5984),
            area("fleetwood", "Fleetwood", "Surrey", 49.1500, -122.8000),
            area("newton", "Newton", "Surrey", 49.1300, -122.8450),
            area("dunbar", "Dunbar", "Vancouver", 49.2500, -123.1850),
            area("kerrisdale", "Kerrisdale", "Vancouver", 49.2340, -123.1550),
            area("mount_pleasant", "Mount Pleasant", "Vancouver", 49.2640, -123.1000),
            area("deep_cove", "Deep Cove", "North Vancouver", 49.3290, -122.9540),
        )
    }
}
