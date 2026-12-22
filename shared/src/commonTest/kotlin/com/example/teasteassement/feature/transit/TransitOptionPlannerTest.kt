package com.example.teasteassement.feature.transit

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.data.OfflineSkyTrainPlanner
import com.example.teasteassement.feature.transit.domain.TransitTextFormatter
import com.example.teasteassement.feature.transit.domain.model.ExpoDirection
import com.example.teasteassement.feature.transit.domain.model.TransitOption
import com.example.teasteassement.feature.transit.domain.model.TransitOption.Unavailable.Reason
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Teaching note (Milestone 1.1): the planner no longer answers "null" for everything that is not a ride. It says
 * WHY: walk (short trip), no station near the start, or no station near the end. We feed it real coordinates from
 * the bundled network and assert on the option type and reason, never on exact minute counts. The Expo tests pin
 * the branch direction copy and "changing branch at Columbia is a transfer".
 */
class TransitOptionPlannerTest {

    private val planner = OfflineSkyTrainPlanner()

    private val metrotown = GeoPoint(49.2258, -123.0039)
    private val waterfront = GeoPoint(49.2857, -123.1118)
    private val lougheed = GeoPoint(49.248512, -122.896805)
    private val kingGeorge = GeoPoint(49.182790, -122.844737)
    private val coquitlamCentral = GeoPoint(49.274340, -122.800421)
    private val barnetHwy = GeoPoint(49.2790, -122.7995)

    /** Nowhere near any station (Abbotsford-ish). */
    private val remoteA = GeoPoint(49.0000, -122.0000)
    private val remoteNear = GeoPoint(49.0050, -122.0000) // ~560 m from remoteA
    private val remoteFar = GeoPoint(49.0000, -121.9700) // ~2.2 km from remoteA

    private suspend fun ride(from: GeoPoint, to: GeoPoint) =
        assertIs<TransitOption.Ride>(planner.plan(from, to)).estimate

    // ---------- 2a: walk-only vs unavailable ----------

    @Test
    fun coquitlamCentralToBarnetHwyIsWalkOnlyNotUnavailable() = runTest {
        // REGRESSION (M1.1 2a): a ~0.5 km trip used to come back as "no route" (「計唔到車程」).
        val option = assertIs<TransitOption.WalkOnly>(planner.plan(coquitlamCentral, barnetHwy))

        assertTrue(option.distanceMeters in 400..700, "about 0.5 km, was ${option.distanceMeters}")
        assertTrue(option.walkMinutes in 5..12, "was ${option.walkMinutes}")
        assertEquals("行路約 ${option.walkMinutes} 分鐘，唔使搭車", TransitTextFormatter.walkText(option))
    }

    @Test
    fun noStationNearTheOriginGivesThatReason() = runTest {
        assertEquals(TransitOption.Unavailable(Reason.NO_STATION_NEAR_ORIGIN), planner.plan(remoteA, waterfront))
    }

    @Test
    fun noStationNearTheDestinationGivesThatReason() = runTest {
        assertEquals(TransitOption.Unavailable(Reason.NO_STATION_NEAR_DESTINATION), planner.plan(metrotown, remoteA))
    }

    @Test
    fun noRideButWithin1500mIsWalkOnly() = runTest {
        assertIs<TransitOption.WalkOnly>(planner.plan(remoteA, remoteNear))
    }

    @Test
    fun noRideAndBeyond1500mIsUnavailable() = runTest {
        assertIs<TransitOption.Unavailable>(planner.plan(remoteA, remoteFar))
    }

    @Test
    fun sameLineAndCrossLineRidesAreUnchanged() = runTest {
        assertEquals(0, ride(metrotown, waterfront).transfers)
        val crossLine = ride(GeoPoint(49.1679, -123.1364), metrotown)
        assertEquals(1, crossLine.transfers)
    }

    // ---------- Expo branches ----------

    @Test
    fun metrotownToLougheedRidesTheProductionWayBranchWithoutATransfer() = runTest {
        val estimate = ride(metrotown, lougheed)

        assertEquals(0, estimate.transfers)
        assertEquals(ExpoDirection.PRODUCTION_WAY, estimate.expoDirection)
        assertTrue("往 Production Way–University" in TransitTextFormatter.linesText(estimate), TransitTextFormatter.linesText(estimate))
    }

    @Test
    fun lougheedToMetrotownHeadsTowardsWaterfront() = runTest {
        val estimate = ride(lougheed, metrotown)

        assertEquals(0, estimate.transfers)
        assertEquals(ExpoDirection.WATERFRONT, estimate.expoDirection)
        assertTrue("往 Waterfront" in TransitTextFormatter.linesText(estimate))
    }

    @Test
    fun metrotownToKingGeorgeRidesTheKingGeorgeBranch() = runTest {
        val estimate = ride(metrotown, kingGeorge)

        assertEquals(0, estimate.transfers)
        assertEquals(ExpoDirection.KING_GEORGE, estimate.expoDirection)
    }

    @Test
    fun changingBranchAtColumbiaCountsAsOneTransfer() = runTest {
        val estimate = ride(kingGeorge, lougheed)

        assertEquals(1, estimate.transfers)
    }
}
