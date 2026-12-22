package com.example.teasteassement.feature.transit

import com.example.teasteassement.feature.transit.data.StaticMetroAreaDirectory
import com.example.teasteassement.feature.transit.data.skytrain.SkyTrainNetworkData
import com.example.teasteassement.feature.transit.domain.model.ExpoBranch
import com.example.teasteassement.feature.transit.domain.model.TransitLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Teaching note: SkyTrainNetworkData is generated from a GTFS feed, so nobody reviews it by eye. These
 * structural checks catch a bad regeneration (missing station, broken line, duplicated row) before it ships.
 */
class SkyTrainNetworkDataTest {

    private val stations = SkyTrainNetworkData.stations
    private val segments = SkyTrainNetworkData.segments
    private val ids = stations.map { it.id }.toSet()

    @Test
    fun stationIdsAreUnique() {
        val duplicates = stations.groupBy { it.id }.filterValues { it.size > 1 }.keys
        assertTrue(duplicates.isEmpty(), "duplicate station rows: $duplicates")
    }

    @Test
    fun everySegmentReferencesKnownStations() {
        segments.forEach {
            assertTrue(it.fromId in ids, "unknown station ${it.fromId}")
            assertTrue(it.toId in ids, "unknown station ${it.toId}")
            assertTrue(it.minutes > 0, "non-positive ride time on ${it.fromId}-${it.toId}")
        }
    }

    @Test
    fun allThreeLinesArePresent() {
        assertEquals(TransitLine.entries.toSet(), stations.flatMap { it.lines }.toSet())
        assertEquals(TransitLine.entries.toSet(), segments.map { it.line }.toSet())
    }

    @Test
    fun eachLineGraphIsConnected() {
        TransitLine.entries.forEach { line ->
            val lineSegments = segments.filter { it.line == line }
            val lineStations = lineSegments.flatMap { listOf(it.fromId, it.toId) }.toSet()
            val reached = mutableSetOf(lineStations.first())
            val queue = ArrayDeque(reached)
            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                lineSegments.forEach { s ->
                    val next = when (current) { s.fromId -> s.toId; s.toId -> s.fromId; else -> null }
                    if (next != null && reached.add(next)) queue.add(next)
                }
            }
            assertEquals(lineStations, reached, "$line splits into separate pieces")
        }
    }

    @Test
    fun everyStationDeclaresTheLinesItsSegmentsUse() {
        stations.forEach { station ->
            val used = segments.filter { station.id in listOf(it.fromId, it.toId) }.map { it.line }.toSet()
            assertEquals(station.lines, used, "${station.name}: lines vs segments")
        }
    }

    @Test
    fun transferStationsAreSharedBetweenLines() {
        fun linesAt(name: String) = stations.single { it.name == name }.lines
        assertEquals(setOf(TransitLine.EXPO, TransitLine.MILLENNIUM), linesAt("Commercial-Broadway"))
        assertEquals(setOf(TransitLine.EXPO, TransitLine.MILLENNIUM), linesAt("Lougheed Town Centre"))
        assertEquals(setOf(TransitLine.EXPO, TransitLine.CANADA), linesAt("Waterfront"))
    }

    @Test
    fun areaDirectoryHasUniqueIdsSoThePickerCanKeyByThem() {
        val all = StaticMetroAreaDirectory().all
        assertEquals(all.size, all.map { it.id }.toSet().size, "duplicate area ids")
    }

    @Test
    fun expoBranchTagsAreConsistentAndTheTrunkIsUntagged() {
        val expo = segments.filter { it.line == TransitLine.EXPO }
        fun branchStations(branch: ExpoBranch) =
            expo.filter { it.branch == branch }.flatMap { listOf(it.fromId, it.toId) }.toSet()
        val productionWay = branchStations(ExpoBranch.PRODUCTION_WAY)
        val kingGeorge = branchStations(ExpoBranch.KING_GEORGE)
        val columbia = stations.single { it.name == "Columbia" }.id

        assertTrue(productionWay.isNotEmpty() && kingGeorge.isNotEmpty(), "both branches are tagged")
        assertEquals(setOf(columbia), productionWay intersect kingGeorge, "the branches only meet at Columbia")
        expo.filter { it.branch == null }.forEach {
            val branchOnly = (productionWay + kingGeorge) - columbia
            assertTrue(it.fromId !in branchOnly && it.toId !in branchOnly, "trunk segment ${it.fromId}-${it.toId} touches a branch-only station")
        }
        segments.filter { it.line != TransitLine.EXPO }.forEach {
            assertEquals(null, it.branch, "${it.line} must not carry an Expo branch tag")
        }
        val waterfront = stations.single { it.name == "Waterfront" }.id
        assertTrue(expo.any { it.branch == null && waterfront in listOf(it.fromId, it.toId) }, "Waterfront starts on the trunk")
    }
}
