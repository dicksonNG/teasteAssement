package com.example.teasteassement.feature.transit

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.data.OfflineSkyTrainPlanner
import com.example.teasteassement.feature.transit.domain.model.EstimateSource
import com.example.teasteassement.feature.transit.domain.model.TransitLine
import com.example.teasteassement.feature.transit.domain.model.TransitOption
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Teaching note: the offline planner is pure computation over the bundled SkyTrain network, so we test it
 * with real coordinates and no fakes. We pick points a few hundred metres from known stations and assert on
 * the rules in the spec (transfers, walking range, "walk instead of ride"), not on exact minute counts.
 */
class OfflineSkyTrainPlannerTest {

    private val planner = OfflineSkyTrainPlanner()

    private suspend fun estimateOf(origin: GeoPoint, destination: GeoPoint) =
        (planner.plan(origin, destination) as? TransitOption.Ride)?.estimate

    private val metrotown = GeoPoint(49.2258, -123.0039)
    private val waterfront = GeoPoint(49.2857, -123.1118)
    private val brighouse = GeoPoint(49.1679, -123.1364)
    private val farAway = GeoPoint(49.0000, -122.0000)

    @Test
    fun sameLineTripNeedsNoTransfer() = runTest {
        val estimate = assertNotNull(estimateOf(metrotown, waterfront))

        assertEquals(0, estimate.transfers)
        assertEquals(listOf(TransitLine.EXPO), estimate.lines)
        assertEquals(EstimateSource.OFFLINE_SKYTRAIN, estimate.source)
        assertEquals(
            estimate.walkToStationMinutes + estimate.rideMinutes + estimate.walkFromStationMinutes,
            estimate.totalMinutes,
        )
    }

    @Test
    fun crossLineTripHasExactlyOneTransfer() = runTest {
        val estimate = assertNotNull(estimateOf(brighouse, metrotown))

        assertEquals(1, estimate.transfers)
        assertEquals(listOf(TransitLine.CANADA, TransitLine.EXPO), estimate.lines)
    }

    @Test
    fun noStationWithin1200mGivesNull() = runTest {
        assertNull(estimateOf(farAway, waterfront), "origin out of range")
        assertNull(estimateOf(metrotown, farAway), "destination out of range")
    }

    @Test
    fun walkingBeatsRidingForVeryClosePoints() = runTest {
        val nearMetrotown = GeoPoint(49.2262, -123.0041)

        assertNull(estimateOf(metrotown, nearMetrotown))
    }

    @Test
    fun sameInputGivesTheSameEstimate() = runTest {
        assertEquals(estimateOf(brighouse, metrotown), estimateOf(brighouse, metrotown))
    }

    @Test
    fun nearestStationWithinRangeReportsWalkTime() {
        val proximity = assertNotNull(planner.nearestStation(metrotown))

        assertEquals("Metrotown", proximity.station.name)
        assertTrue(proximity.walkMinutes in 1..2, "about 40 m away, got ${proximity.walkMinutes}")
    }

    @Test
    fun nearestStationOutsideRangeIsNull() {
        assertNull(planner.nearestStation(farAway))
    }
}
