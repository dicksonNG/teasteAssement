package com.example.teasteassement.feature.transit

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.fakes.FakeLocationProvider
import com.example.teasteassement.fakes.FakeMetroAreaDirectory
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.fakes.FakeTransitPlanner
import com.example.teasteassement.feature.chat.domain.repository.LocationProvider
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.transit.domain.TransitOriginResolver
import com.example.teasteassement.feature.transit.domain.model.MetroArea
import com.example.teasteassement.feature.transit.domain.model.OriginChoice
import com.example.teasteassement.feature.transit.domain.model.OriginKind
import com.example.teasteassement.feature.transit.domain.usecase.GetTransitToRestaurantUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Teaching note: the resolver is the single place that decides "where does the trip start". The privacy rule is
 * the important one: only in-bounds GPS may ever reach Gemini (promptLocation), the home area never does. All
 * collaborators are fakes; "outside Metro Vancouver" is the Mountain View default an emulator reports.
 */
class TransitOriginResolverTest {

    private val home = MetroArea("area_home", "Metrotown 附近", "Burnaby", GeoPoint(49.2258, -123.0039))
    private val vancouverGps = GeoPoint(49.2827, -123.1207)
    private val mountainView = GeoPoint(37.39, -122.08)

    private val location = FakeLocationProvider(vancouverGps)
    private val profiles = FakeTasteProfileRepository(TasteProfile(homeAreaId = home.id))

    private fun resolver(provider: LocationProvider = location) =
        TransitOriginResolver(provider, profiles, FakeMetroAreaDirectory(listOf(home)))

    @Test
    fun inBoundsGpsIsUsedForAutoAndCurrentLocation() = runTest {
        for (choice in listOf(OriginChoice.AUTO, OriginChoice.CURRENT_LOCATION)) {
            val origin = assertNotNull(resolver().resolve(choice), "$choice")
            assertEquals(vancouverGps, origin.point, "$choice")
            assertEquals(OriginKind.CURRENT_LOCATION, origin.kind, "$choice")
            assertEquals("目前位置", origin.label, "$choice")
        }
    }

    @Test
    fun gpsOutsideMetroVancouverFallsBackToTheHomeAreaForAuto() = runTest {
        location.location = mountainView

        val origin = assertNotNull(resolver().resolve(OriginChoice.AUTO))

        assertEquals(OriginKind.HOME_AREA, origin.kind)
        assertEquals(home.centroid, origin.point)
        assertEquals("Metrotown 附近", origin.label)
    }

    @Test
    fun outOfBoundsGpsIsNeverAcceptedAsCurrentLocation() = runTest {
        location.location = mountainView

        assertNull(resolver().resolve(OriginChoice.CURRENT_LOCATION))
    }

    @Test
    fun noGpsAndNoHomeAreaGivesNull() = runTest {
        location.location = null
        profiles.profile.value = TasteProfile(homeAreaId = null)

        assertNull(resolver().resolve(OriginChoice.AUTO))
    }

    @Test
    fun homeAreaChoiceWithoutAnAreaGivesNullEvenWithGps() = runTest {
        profiles.profile.value = TasteProfile(homeAreaId = null)

        assertNull(resolver().resolve(OriginChoice.HOME_AREA))
    }

    @Test
    fun homeAreaChoiceIgnoresGps() = runTest {
        assertEquals(OriginKind.HOME_AREA, resolver().resolve(OriginChoice.HOME_AREA)?.kind)
    }

    @Test
    fun aLocationProviderThatThrowsFallsBackInsteadOfCrashing() = runTest {
        val broken = object : LocationProvider {
            override suspend fun getCurrentLocation(): GeoPoint? = error("no permission")
        }

        assertEquals(OriginKind.HOME_AREA, resolver(broken).resolve(OriginChoice.AUTO)?.kind)
        assertNull(resolver(broken).promptLocation())
    }

    @Test
    fun promptLocationIsInBoundsGpsOnly() = runTest {
        assertEquals(vancouverGps, resolver().promptLocation())
    }

    @Test
    fun promptLocationNeverReturnsTheHomeAreaPrivacy() = runTest {
        // A home area IS set, but it must not leak into the Gemini prompt.
        location.location = mountainView
        assertNull(resolver().promptLocation(), "out of bounds GPS")

        location.location = null
        assertNull(resolver().promptLocation(), "no GPS")
    }

    // ---------- GetTransitToRestaurantUseCase ----------

    @Test
    fun useCaseReturnsNullWhenThereIsNoOriginAndDoesNotPlan() = runTest {
        location.location = null
        profiles.profile.value = TasteProfile(homeAreaId = null)
        val planner = FakeTransitPlanner()

        assertNull(GetTransitToRestaurantUseCase(resolver(), planner)(GeoPoint(49.2, -123.0), OriginChoice.AUTO))
        assertEquals(0, planner.calls)
    }

    @Test
    fun useCasePlansFromTheResolvedOrigin() = runTest {
        val planner = FakeTransitPlanner()
        val destination = GeoPoint(49.2, -123.0)

        val result = assertNotNull(GetTransitToRestaurantUseCase(resolver(), planner)(destination, OriginChoice.HOME_AREA))

        assertEquals(OriginKind.HOME_AREA, result.origin.kind)
        assertEquals(listOf(home.centroid), planner.origins)
        assertEquals(listOf(destination), planner.destinations)
    }
}
