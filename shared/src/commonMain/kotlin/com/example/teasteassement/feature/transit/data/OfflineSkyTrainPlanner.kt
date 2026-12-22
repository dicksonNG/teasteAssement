package com.example.teasteassement.feature.transit.data

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.data.skytrain.SkyTrainNetworkData
import com.example.teasteassement.feature.transit.domain.model.EstimateSource
import com.example.teasteassement.feature.transit.domain.model.StationProximity
import com.example.teasteassement.feature.transit.domain.model.TransitEstimate
import com.example.teasteassement.feature.transit.domain.model.TransitLine
import com.example.teasteassement.feature.transit.domain.model.TransitStation
import com.example.teasteassement.feature.transit.domain.repository.TransitPlanner
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.time.Instant

/**
 * SkyTrain-only estimate from the bundled GTFS-derived network: walk to one of the 3 nearest stations,
 * ride (Dijkstra over (station, line) with a transfer penalty), walk to the destination.
 * Pure computation: no I/O, never throws.
 */
class OfflineSkyTrainPlanner internal constructor(
    rawStations: List<SkyTrainNetworkData.RawStation>,
    rawSegments: List<SkyTrainNetworkData.RawSegment>,
) : TransitPlanner {

    constructor() : this(SkyTrainNetworkData.stations, SkyTrainNetworkData.segments)

    private data class Node(val stationId: String, val line: TransitLine)

    private val stations: List<TransitStation> = rawStations.map {
        TransitStation(it.id, it.name, it.lines, GeoPoint(it.latitude, it.longitude))
    }
    private val stationById = stations.associateBy { it.id }
    private val edges: Map<Node, List<Pair<Node, Double>>>

    init {
        val map = mutableMapOf<Node, MutableList<Pair<Node, Double>>>()
        for (s in rawSegments) {
            val a = Node(s.fromId, s.line)
            val b = Node(s.toId, s.line)
            map.getOrPut(a) { mutableListOf() }.add(b to s.minutes)
            map.getOrPut(b) { mutableListOf() }.add(a to s.minutes)
        }
        edges = map
    }

    override suspend fun estimate(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant?): TransitEstimate? =
        try {
            compute(origin, destination)
        } catch (e: Exception) {
            null
        }

    override fun nearestStation(point: GeoPoint): StationProximity? =
        try {
            candidates(point, limit = 1).firstOrNull()?.let { (station, meters) ->
                StationProximity(station, walkMinutes(meters))
            }
        } catch (e: Exception) {
            null
        }

    private fun compute(origin: GeoPoint, destination: GeoPoint): TransitEstimate? {
        val boards = candidates(origin, CANDIDATES)
        val alights = candidates(destination, CANDIDATES)
        if (boards.isEmpty() || alights.isEmpty()) return null
        val walkAll = walkMinutes(haversineMeters(origin, destination))

        var best: TransitEstimate? = null
        for ((board, boardMeters) in boards) {
            val ride = shortestRides(board)
            for ((alight, alightMeters) in alights) {
                if (alight.id == board.id) continue
                val result = alight.lines.mapNotNull { ride[Node(alight.id, it)] }
                    .minWithOrNull(compareBy<Reach> { it.cost }.thenBy { it.transfers }) ?: continue
                val walkTo = walkMinutes(boardMeters)
                val walkFrom = walkMinutes(alightMeters)
                val rideMinutes = result.cost.roundToInt().coerceAtLeast(1)
                val estimate = TransitEstimate(
                    totalMinutes = walkTo + rideMinutes + walkFrom,
                    walkToStationMinutes = walkTo,
                    rideMinutes = rideMinutes,
                    walkFromStationMinutes = walkFrom,
                    transfers = result.transfers,
                    boardStation = board,
                    alightStation = alight,
                    lines = result.lines,
                    summary = null,
                    source = EstimateSource.OFFLINE_SKYTRAIN,
                )
                val current = best
                if (current == null || estimate.totalMinutes < current.totalMinutes ||
                    (estimate.totalMinutes == current.totalMinutes && estimate.transfers < current.transfers)
                ) best = estimate
            }
        }
        val chosen = best ?: return null
        return if (walkAll <= chosen.totalMinutes) null else chosen
    }

    private class Reach(val cost: Double, val transfers: Int, val lines: List<TransitLine>)

    /** Dijkstra from [start]; cost = in-vehicle minutes + transfer penalties. Ties: fewer transfers. */
    private fun shortestRides(start: TransitStation): Map<Node, Reach> {
        val done = mutableSetOf<Node>()
        val reach = mutableMapOf<Node, Reach>()
        for (line in start.lines) reach[Node(start.id, line)] = Reach(0.0, 0, listOf(line))
        while (true) {
            val (node, r) = reach.entries
                .filter { it.key !in done }
                .minWithOrNull(compareBy<Map.Entry<Node, Reach>> { it.value.cost }.thenBy { it.value.transfers })
                ?: break
            done += node
            fun relax(next: Node, cost: Double, transfers: Int) {
                if (next in done) return
                val old = reach[next]
                if (old == null || cost < old.cost || (cost == old.cost && transfers < old.transfers)) {
                    val lines = if (r.lines.last() == next.line) r.lines else r.lines + next.line
                    reach[next] = Reach(cost, transfers, lines)
                }
            }
            edges[node]?.forEach { (next, minutes) -> relax(next, r.cost + minutes, r.transfers) }
            stationById[node.stationId]?.lines?.forEach { other ->
                if (other != node.line) relax(Node(node.stationId, other), r.cost + TRANSFER_PENALTY_MINUTES, r.transfers + 1)
            }
        }
        return reach
    }

    private fun candidates(point: GeoPoint, limit: Int): List<Pair<TransitStation, Double>> =
        stations.map { it to haversineMeters(point, it.point) }
            .filter { it.second <= MAX_WALK_METERS }
            .sortedBy { it.second }
            .take(limit)

    private fun walkMinutes(straightMeters: Double): Int =
        ceil(straightMeters * DETOUR_FACTOR / WALK_METERS_PER_MINUTE).toInt().coerceAtLeast(1)

    private companion object {
        const val CANDIDATES = 3
        const val MAX_WALK_METERS = 1_200.0
        const val DETOUR_FACTOR = 1.3
        const val WALK_METERS_PER_MINUTE = 5_000.0 / 60.0
        const val TRANSFER_PENALTY_MINUTES = 5.0
    }
}
