package com.example.teasteassement.feature.transit.data

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.data.skytrain.SkyTrainNetworkData
import com.example.teasteassement.feature.transit.domain.model.EstimateSource
import com.example.teasteassement.feature.transit.domain.model.ExpoBranch
import com.example.teasteassement.feature.transit.domain.model.ExpoDirection
import com.example.teasteassement.feature.transit.domain.model.StationProximity
import com.example.teasteassement.feature.transit.domain.model.TransitEstimate
import com.example.teasteassement.feature.transit.domain.model.TransitLine
import com.example.teasteassement.feature.transit.domain.model.TransitOption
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

    /** A rail track: Expo is split in two by [branch] (trunk edges are on both), other lines have a null branch. */
    private data class Node(val stationId: String, val line: TransitLine, val branch: ExpoBranch?)

    private class Edge(val to: Node, val minutes: Double, val outbound: Boolean)

    private val stations: List<TransitStation> = rawStations.map {
        TransitStation(it.id, it.name, it.lines, GeoPoint(it.latitude, it.longitude))
    }
    private val stationById = stations.associateBy { it.id }
    private val edges: Map<Node, List<Edge>>
    private val nodesAt: Map<String, Set<Node>>

    /** Stations where an Expo train can change branch (Columbia): they touch both branch-only segments. */
    private val branchJunctions: Set<String>

    init {
        val map = mutableMapOf<Node, MutableList<Edge>>()
        val branchStations = mutableMapOf<ExpoBranch, MutableSet<String>>()
        for (s in rawSegments) {
            val branches: List<ExpoBranch?> = when {
                s.line != TransitLine.EXPO -> listOf(null)
                s.branch != null -> listOf(s.branch)
                else -> ExpoBranch.entries
            }
            s.branch?.let { branchStations.getOrPut(it) { mutableSetOf() }.run { add(s.fromId); add(s.toId) } }
            for (branch in branches) {
                val a = Node(s.fromId, s.line, branch)
                val b = Node(s.toId, s.line, branch)
                // Expo segments are stored outbound (away from Waterfront): from -> to.
                map.getOrPut(a) { mutableListOf() }.add(Edge(b, s.minutes, outbound = true))
                map.getOrPut(b) { mutableListOf() }.add(Edge(a, s.minutes, outbound = false))
            }
        }
        edges = map
        nodesAt = map.keys.groupBy { it.stationId }.mapValues { it.value.toSet() }
        branchJunctions = ExpoBranch.entries.map { branchStations[it].orEmpty() }
            .reduce { acc, set -> acc intersect set }
    }

    override suspend fun plan(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant?): TransitOption =
        try {
            decide(origin, destination)
        } catch (e: Exception) {
            TransitOption.Unavailable(TransitOption.Unavailable.Reason.NO_ROUTE)
        }

    override fun nearestStation(point: GeoPoint): StationProximity? =
        try {
            candidates(point, limit = 1).firstOrNull()?.let { (station, meters) ->
                StationProximity(station, walkMinutes(meters))
            }
        } catch (e: Exception) {
            null
        }

    private fun decide(origin: GeoPoint, destination: GeoPoint): TransitOption {
        val boards = candidates(origin, CANDIDATES)
        val alights = candidates(destination, CANDIDATES)
        val straightMeters = haversineMeters(origin, destination)
        val walkAll = walkMinutes(straightMeters)
        val walkOnly = TransitOption.WalkOnly(walkAll, straightMeters.roundToInt())

        val ride = if (boards.isEmpty() || alights.isEmpty()) null else bestRide(boards, alights)
        return when {
            ride != null -> if (walkAll <= ride.totalMinutes) walkOnly else TransitOption.Ride(ride)
            straightMeters <= SHORT_WALK_METERS -> walkOnly
            boards.isEmpty() -> TransitOption.Unavailable(TransitOption.Unavailable.Reason.NO_STATION_NEAR_ORIGIN)
            alights.isEmpty() -> TransitOption.Unavailable(TransitOption.Unavailable.Reason.NO_STATION_NEAR_DESTINATION)
            else -> TransitOption.Unavailable(TransitOption.Unavailable.Reason.NO_ROUTE)
        }
    }

    private fun bestRide(
        boards: List<Pair<TransitStation, Double>>,
        alights: List<Pair<TransitStation, Double>>,
    ): TransitEstimate? {
        var best: TransitEstimate? = null
        for ((board, boardMeters) in boards) {
            val ride = shortestRides(board)
            for ((alight, alightMeters) in alights) {
                if (alight.id == board.id) continue
                val result = nodesAt[alight.id].orEmpty().mapNotNull { ride[it] }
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
                    expoDirection = result.expoDirection,
                )
                val current = best
                if (current == null || estimate.totalMinutes < current.totalMinutes ||
                    (estimate.totalMinutes == current.totalMinutes && estimate.transfers < current.transfers)
                ) best = estimate
            }
        }
        return best
    }

    private class Reach(val cost: Double, val transfers: Int, val lines: List<TransitLine>, val expoDirection: ExpoDirection?)

    /**
     * Dijkstra from [start]; cost = in-vehicle minutes + transfer penalties. Ties: fewer transfers.
     * Riding through on the right Expo branch is free; changing line (or Expo branch at the junction) is a transfer.
     */
    private fun shortestRides(start: TransitStation): Map<Node, Reach> {
        val done = mutableSetOf<Node>()
        val reach = mutableMapOf<Node, Reach>()
        for (node in nodesAt[start.id].orEmpty()) reach[node] = Reach(0.0, 0, listOf(node.line), null)
        while (true) {
            val (node, r) = reach.entries
                .filter { it.key !in done }
                .minWithOrNull(compareBy<Map.Entry<Node, Reach>> { it.value.cost }.thenBy { it.value.transfers })
                ?: break
            done += node
            fun relax(next: Node, cost: Double, transfers: Int, direction: ExpoDirection?) {
                if (next in done) return
                val old = reach[next]
                if (old == null || cost < old.cost || (cost == old.cost && transfers < old.transfers)) {
                    val lines = if (r.lines.last() == next.line) r.lines else r.lines + next.line
                    reach[next] = Reach(cost, transfers, lines, direction)
                }
            }
            edges[node]?.forEach { edge ->
                val direction = r.expoDirection ?: when {
                    node.line != TransitLine.EXPO -> null
                    !edge.outbound -> ExpoDirection.WATERFRONT
                    node.branch == ExpoBranch.PRODUCTION_WAY -> ExpoDirection.PRODUCTION_WAY
                    else -> ExpoDirection.KING_GEORGE
                }
                relax(edge.to, r.cost + edge.minutes, r.transfers, direction)
            }
            nodesAt[node.stationId].orEmpty().forEach { other ->
                val sameLine = other.line == node.line
                if (other == node || (sameLine && node.stationId !in branchJunctions)) return@forEach
                relax(other, r.cost + TRANSFER_PENALTY_MINUTES, r.transfers + 1, r.expoDirection)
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
        const val SHORT_WALK_METERS = 1_500.0
        const val MAX_WALK_METERS = 1_200.0
        const val DETOUR_FACTOR = 1.3
        const val WALK_METERS_PER_MINUTE = 5_000.0 / 60.0
        const val TRANSFER_PENALTY_MINUTES = 5.0
    }
}
