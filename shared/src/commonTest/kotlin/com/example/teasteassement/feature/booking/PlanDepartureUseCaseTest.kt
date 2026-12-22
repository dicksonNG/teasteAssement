package com.example.teasteassement.feature.booking

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.fakes.FakeLocationProvider
import com.example.teasteassement.fakes.FakeMetroAreaDirectory
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.fakes.FakeTransitPlanner
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.TestTime.millis
import com.example.teasteassement.fakes.TransitTestData
import com.example.teasteassement.feature.booking.domain.model.DepartureOrigin
import com.example.teasteassement.feature.booking.domain.model.PlannedVisit
import com.example.teasteassement.feature.booking.domain.usecase.PlanDepartureUseCase
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.transit.domain.model.MetroArea
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days

/**
 * Teaching note: PlanDepartureUseCase is pure orchestration, so every collaborator is a fake. "Now" is frozen
 * at Mon 14 Dec 2026 10:00 (TestTime) and the visits are placed relative to it.
 */
class PlanDepartureUseCaseTest {

    private val home = MetroArea("area_home", "Metrotown 附近", GeoPoint(49.2258, -123.0039))
    private val here = GeoPoint(49.1679, -123.1364)
    private val restaurant = GeoPoint(49.2857, -123.1118)

    private val planner = FakeTransitPlanner(TransitTestData.estimate(total = 35))
    private val location = FakeLocationProvider(here)
    private val profiles = FakeTasteProfileRepository(TasteProfile(homeAreaId = home.id))

    private val useCase = PlanDepartureUseCase(
        planner, location, profiles, FakeMetroAreaDirectory(listOf(home)), TestTime.clock, TestTime.vancouver,
    )

    private fun visit(startMillis: Long = millis(2026, 12, 14, 18, 0), destination: GeoPoint? = restaurant) =
        PlannedVisit("Demo Sushi", "1 Main St", destination, 2, startMillis)

    @Test
    fun homeAreaUsesTheAreaCentroid() = runTest {
        val plan = assertNotNull(useCase(visit(), DepartureOrigin.HOME_AREA))

        assertEquals(listOf(home.centroid), planner.origins)
        assertEquals(listOf(restaurant), planner.destinations)
        assertEquals(DepartureOrigin.HOME_AREA, plan.origin)
        assertEquals("Metrotown 附近", plan.originLabel)
    }

    @Test
    fun currentLocationUsesTheLocationProvider() = runTest {
        val plan = assertNotNull(useCase(visit(), DepartureOrigin.CURRENT_LOCATION))

        assertEquals(listOf(here), planner.origins)
        assertEquals("目前位置", plan.originLabel)
    }

    @Test
    fun arrivalTimeIsPassedToThePlanner() = runTest {
        useCase(visit(), DepartureOrigin.CURRENT_LOCATION)

        assertEquals(millis(2026, 12, 14, 18, 0), planner.arriveBys.single()?.toEpochMilliseconds())
    }

    @Test
    fun missingOriginGivesNull() = runTest {
        location.location = null
        assertNull(useCase(visit(), DepartureOrigin.CURRENT_LOCATION), "no location")

        profiles.profile.value = TasteProfile(homeAreaId = null)
        assertNull(useCase(visit(), DepartureOrigin.HOME_AREA), "no home area chosen")

        profiles.profile.value = TasteProfile(homeAreaId = "area_gone")
        assertNull(useCase(visit(), DepartureOrigin.HOME_AREA), "home area id no longer exists")
        assertEquals(0, planner.calls)
    }

    @Test
    fun missingDestinationGivesNull() = runTest {
        assertNull(useCase(visit(destination = null), DepartureOrigin.CURRENT_LOCATION))
        assertEquals(0, planner.calls)
    }

    @Test
    fun noTransitOptionGivesNull() = runTest {
        planner.result = null

        assertNull(useCase(visit(), DepartureOrigin.CURRENT_LOCATION))
    }

    @Test
    fun pastVisitsGiveNull() = runTest {
        assertNull(useCase(visit(millis(2026, 12, 14, 9, 0)), DepartureOrigin.CURRENT_LOCATION))
        assertNull(useCase(visit(TestTime.now.toEpochMilliseconds()), DepartureOrigin.CURRENT_LOCATION), "starting right now")
    }

    @Test
    fun visitsMoreThan14DaysAheadGiveNullButExactly14DaysIsPlanned() = runTest {
        val limit = (TestTime.now + 14.days).toEpochMilliseconds()

        assertNotNull(useCase(visit(limit), DepartureOrigin.CURRENT_LOCATION))
        assertNull(useCase(visit(limit + 60_000), DepartureOrigin.CURRENT_LOCATION))
    }

    @Test
    fun leaveTimeIsStartMinusTripMinus10MinuteBuffer() = runTest {
        // 18:00 - 35 min - 10 min = 17:15 exactly.
        val plan = assertNotNull(useCase(visit(), DepartureOrigin.CURRENT_LOCATION))

        assertEquals(millis(2026, 12, 14, 17, 15), plan.leaveAtEpochMillis)
        assertEquals("17:15 出門搭 Expo Line（約 35 分鐘）", plan.text)
    }

    @Test
    fun leaveTimeIsRoundedDownToFiveMinutes() = runTest {
        planner.result = TransitTestData.estimate(total = 33) // 18:00 - 43 min = 17:17 -> 17:15

        val plan = assertNotNull(useCase(visit(), DepartureOrigin.CURRENT_LOCATION))

        assertEquals(millis(2026, 12, 14, 17, 15), plan.leaveAtEpochMillis)
        assertEquals("17:15 出門搭 Expo Line（約 33 分鐘）", plan.text)
    }

    @Test
    fun plannerFailureNeverEscapes() = runTest {
        planner.onCall = { error("boom") }

        assertNull(useCase(visit(), DepartureOrigin.CURRENT_LOCATION))
    }
}
