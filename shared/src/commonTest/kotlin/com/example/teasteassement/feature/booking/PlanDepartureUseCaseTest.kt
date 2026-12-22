package com.example.teasteassement.feature.booking

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.fakes.FakeLocationProvider
import com.example.teasteassement.fakes.FakeMetroAreaDirectory
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.fakes.FakeTransitPlanner
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.TestTime.millis
import com.example.teasteassement.fakes.TransitTestData
import com.example.teasteassement.feature.booking.domain.model.PlannedVisit
import com.example.teasteassement.feature.transit.domain.TransitOriginResolver
import com.example.teasteassement.feature.transit.domain.model.OriginChoice
import com.example.teasteassement.feature.transit.domain.model.OriginKind
import com.example.teasteassement.feature.booking.domain.usecase.PlanDepartureUseCase
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.transit.data.OfflineSkyTrainPlanner
import com.example.teasteassement.feature.transit.domain.model.MetroArea
import com.example.teasteassement.feature.transit.domain.model.TransitOption
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days

/**
 * Teaching note: PlanDepartureUseCase is pure orchestration, so every collaborator is a fake. "Now" is frozen
 * at Mon 14 Dec 2026 10:00 (TestTime) and the visits are placed relative to it.
 */
class PlanDepartureUseCaseTest {

    private val home = MetroArea("area_home", "Metrotown 附近", "Burnaby", GeoPoint(49.2258, -123.0039))
    private val here = GeoPoint(49.1679, -123.1364)
    private val restaurant = GeoPoint(49.2857, -123.1118)

    private val planner = FakeTransitPlanner(TransitTestData.estimate(total = 35))
    private val location = FakeLocationProvider(here)
    private val profiles = FakeTasteProfileRepository(TasteProfile(homeAreaId = home.id))

    private val useCase = PlanDepartureUseCase(
        TransitOriginResolver(location, profiles, FakeMetroAreaDirectory(listOf(home))),
        planner, TestTime.clock, TestTime.vancouver,
    )

    private fun visit(startMillis: Long = millis(2026, 12, 14, 18, 0), destination: GeoPoint? = restaurant) =
        PlannedVisit("Demo Sushi", "1 Main St", destination, 2, startMillis)

    @Test
    fun homeAreaUsesTheAreaCentroid() = runTest {
        val plan = assertNotNull(useCase(visit(), OriginChoice.HOME_AREA))

        assertEquals(listOf(home.centroid), planner.origins)
        assertEquals(listOf(restaurant), planner.destinations)
        assertEquals(OriginKind.HOME_AREA, plan.origin)
        assertEquals("Metrotown 附近", plan.originLabel)
    }

    @Test
    fun currentLocationUsesTheLocationProvider() = runTest {
        val plan = assertNotNull(useCase(visit(), OriginChoice.CURRENT_LOCATION))

        assertEquals(listOf(here), planner.origins)
        assertEquals("目前位置", plan.originLabel)
    }

    @Test
    fun arrivalTimeIsPassedToThePlanner() = runTest {
        useCase(visit(), OriginChoice.CURRENT_LOCATION)

        assertEquals(millis(2026, 12, 14, 18, 0), planner.arriveBys.single()?.toEpochMilliseconds())
    }

    @Test
    fun missingOriginGivesNull() = runTest {
        location.location = null
        assertNull(useCase(visit(), OriginChoice.CURRENT_LOCATION), "no location")

        profiles.profile.value = TasteProfile(homeAreaId = null)
        assertNull(useCase(visit(), OriginChoice.HOME_AREA), "no home area chosen")

        profiles.profile.value = TasteProfile(homeAreaId = "area_gone")
        assertNull(useCase(visit(), OriginChoice.HOME_AREA), "home area id no longer exists")
        assertEquals(0, planner.calls)
    }

    @Test
    fun missingDestinationGivesNull() = runTest {
        assertNull(useCase(visit(destination = null), OriginChoice.CURRENT_LOCATION))
        assertEquals(0, planner.calls)
    }

    @Test
    fun noTransitOptionGivesNull() = runTest {
        planner.result = null

        assertNull(useCase(visit(), OriginChoice.CURRENT_LOCATION))
    }

    @Test
    fun pastVisitsGiveNull() = runTest {
        assertNull(useCase(visit(millis(2026, 12, 14, 9, 0)), OriginChoice.CURRENT_LOCATION))
        assertNull(useCase(visit(TestTime.now.toEpochMilliseconds()), OriginChoice.CURRENT_LOCATION), "starting right now")
    }

    @Test
    fun visitsMoreThan14DaysAheadGiveNullButExactly14DaysIsPlanned() = runTest {
        val limit = (TestTime.now + 14.days).toEpochMilliseconds()

        assertNotNull(useCase(visit(limit), OriginChoice.CURRENT_LOCATION))
        assertNull(useCase(visit(limit + 60_000), OriginChoice.CURRENT_LOCATION))
    }

    @Test
    fun leaveTimeIsStartMinusTripMinus10MinuteBuffer() = runTest {
        // 18:00 - 35 min - 10 min = 17:15 exactly.
        val plan = assertNotNull(useCase(visit(), OriginChoice.CURRENT_LOCATION))

        assertEquals(millis(2026, 12, 14, 17, 15), plan.leaveAtEpochMillis)
        assertEquals("17:15 出門搭 Expo Line（約 35 分鐘）", plan.text)
    }

    @Test
    fun leaveTimeIsRoundedDownToFiveMinutes() = runTest {
        planner.result = TransitTestData.estimate(total = 33) // 18:00 - 43 min = 17:17 -> 17:15

        val plan = assertNotNull(useCase(visit(), OriginChoice.CURRENT_LOCATION))

        assertEquals(millis(2026, 12, 14, 17, 15), plan.leaveAtEpochMillis)
        assertEquals("17:15 出門搭 Expo Line（約 33 分鐘）", plan.text)
    }

    @Test
    fun plannerFailureNeverEscapes() = runTest {
        planner.onCall = { error("boom") }

        assertNull(useCase(visit(), OriginChoice.CURRENT_LOCATION))
    }

    @Test
    fun walkOnlyLeaveTimeUsesTheFiveMinuteBufferAndRoundsDown() = runTest {
        // 18:00 - 8 min walk - 5 min buffer = 17:47 -> rounded down to 17:45 (a ride would use a 10-minute buffer).
        planner.option = TransitOption.WalkOnly(walkMinutes = 8, distanceMeters = 500)

        val plan = assertNotNull(useCase(visit(), OriginChoice.CURRENT_LOCATION))

        assertEquals(millis(2026, 12, 14, 17, 45), plan.leaveAtEpochMillis)
        assertEquals("17:45 出門行路去（約 8 分鐘）", plan.text)
    }

    @Test
    fun everyUnavailableReasonGivesNull() = runTest {
        TransitOption.Unavailable.Reason.entries.forEach { reason ->
            planner.option = TransitOption.Unavailable(reason)
            assertNull(useCase(visit(), OriginChoice.CURRENT_LOCATION), "reason $reason")
        }
    }

    @Test
    fun coquitlamCentralToBarnetHwyIsAWalkNotNoRoute() = runTest {
        // REGRESSION (M1.1 2a): Coquitlam Central -> 2929 Barnet Hwy (about 0.5 km) used to give null, so the sheet said
        // 「計唔到車程」. It must be WalkOnly with a walking leave time. Real planner, real distances.
        val coquitlamCentral = MetroArea("station_99930", "Coquitlam Central 站", "Coquitlam", GeoPoint(49.274340, -122.800421))
        val barnetHwy = GeoPoint(49.2790, -122.7995)
        val realPlanner = OfflineSkyTrainPlanner()
        val walk = assertIs<TransitOption.WalkOnly>(realPlanner.plan(coquitlamCentral.centroid, barnetHwy))
        assertTrue(walk.distanceMeters in 400..700, "about 0.5 km, was ${walk.distanceMeters}")

        val realUseCase = PlanDepartureUseCase(
            TransitOriginResolver(FakeLocationProvider(null), FakeTasteProfileRepository(TasteProfile(homeAreaId = coquitlamCentral.id)), FakeMetroAreaDirectory(listOf(coquitlamCentral))),
            realPlanner, TestTime.clock, TestTime.vancouver,
        )
        val plan = assertNotNull(realUseCase(visit(destination = barnetHwy), OriginChoice.HOME_AREA))

        val rawLeave = millis(2026, 12, 14, 18, 0) - (walk.walkMinutes + 5) * 60_000L
        assertEquals(rawLeave - rawLeave.mod(300_000L), plan.leaveAtEpochMillis, "5-minute buffer, rounded down")
        assertTrue(plan.text.endsWith("出門行路去（約 ${walk.walkMinutes} 分鐘）"), plan.text)
        assertIs<TransitOption.WalkOnly>(plan.option)
    }
}
