package com.example.teasteassement.fakes

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.TransitHint
import com.example.teasteassement.feature.chat.domain.repository.LocationProvider
import com.example.teasteassement.feature.transit.domain.model.EstimateSource
import com.example.teasteassement.feature.transit.domain.model.MetroArea
import com.example.teasteassement.feature.transit.domain.model.StationProximity
import com.example.teasteassement.feature.transit.domain.model.TransitEstimate
import com.example.teasteassement.feature.transit.domain.model.TransitLine
import com.example.teasteassement.feature.transit.domain.model.TransitOption
import com.example.teasteassement.feature.transit.domain.model.TransitStation
import com.example.teasteassement.feature.transit.domain.repository.MetroAreaDirectory
import com.example.teasteassement.feature.transit.domain.repository.TransitPlanner
import kotlin.time.Instant

/** Shared builders for the transit tests. */
object TransitTestData {
    val metrotown = TransitStation("99941", "Metrotown", setOf(TransitLine.EXPO), GeoPoint(49.225825, -123.003920))

    fun estimate(
        total: Int = 35,
        transfers: Int = 0,
        lines: List<TransitLine> = listOf(TransitLine.EXPO),
    ) = TransitEstimate(
        totalMinutes = total,
        walkToStationMinutes = 5,
        rideMinutes = total - 10,
        walkFromStationMinutes = 5,
        transfers = transfers,
        boardStation = metrotown,
        alightStation = metrotown,
        lines = lines,
        summary = null,
        source = EstimateSource.OFFLINE_SKYTRAIN,
    )

    fun hint(
        total: Int = 30,
        transfers: Int = 0,
        stationText: String? = "近 Metrotown 站 · 行 6 分鐘",
    ) = TransitHint(
        text = "SkyTrain 約 $total 分鐘",
        stationText = stationText,
        totalMinutes = total,
        transfers = transfers,
        lines = listOf(TransitLine.EXPO),
        source = EstimateSource.OFFLINE_SKYTRAIN,
    )
}

/** Planner spy: counts calls, remembers arguments, answers with [result] (optionally after [onCall]). */
class FakeTransitPlanner(
    var result: TransitEstimate? = TransitTestData.estimate(),
    var nearest: StationProximity? = null,
) : TransitPlanner {
    var calls = 0
        private set
    val origins = mutableListOf<GeoPoint>()
    val destinations = mutableListOf<GeoPoint>()
    val arriveBys = mutableListOf<Instant?>()
    /** When set, wins over [result]: lets a test force WalkOnly / a specific Unavailable reason. */
    var option: TransitOption? = null
    var onCall: suspend () -> Unit = {}

    override suspend fun plan(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant?): TransitOption {
        calls++
        origins += origin
        destinations += destination
        arriveBys += arriveBy
        onCall()
        option?.let { return it }
        return result?.let { TransitOption.Ride(it) } ?: TransitOption.Unavailable(TransitOption.Unavailable.Reason.NO_ROUTE)
    }

    override fun nearestStation(point: GeoPoint): StationProximity? = nearest
}

class FakeMetroAreaDirectory(override val all: List<MetroArea>) : MetroAreaDirectory {
    override fun byId(id: String): MetroArea? = all.firstOrNull { it.id == id }
    override fun nearest(point: GeoPoint): MetroArea = all.first()
}

class FakeLocationProvider(var location: GeoPoint? = null) : LocationProvider {
    override suspend fun getCurrentLocation(): GeoPoint? = location
}
