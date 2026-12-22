package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.feature.transit.domain.model.OriginKind
import com.example.teasteassement.feature.transit.domain.model.ResolvedOrigin
import com.example.teasteassement.fakes.FakeAddressVerifier
import com.example.teasteassement.feature.chat.data.enrichment.RestaurantEnricherImpl
import com.example.teasteassement.feature.transit.data.OfflineSkyTrainPlanner
import com.example.teasteassement.feature.chat.domain.model.GeoMatch
import com.example.teasteassement.feature.chat.domain.model.HintMode
import com.example.teasteassement.feature.chat.domain.model.calculateDistanceKm
import com.example.teasteassement.feature.chat.domain.model.formatDistanceAndDriveTime
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 📘 LESSON 4 — Testing a class with several collaborators
 *
 * RestaurantEnricherImpl talks to (a) a geocoder and (b) Google Places over HTTP.
 * - The geocoder is an interface → pass a [FakeAddressVerifier].
 * - Places uses Ktor → give the real client a [MockEngine]: a fake server where the
 *   test decides the response for each URL. No internet, no API key, fully repeatable.
 *
 * Each test sets up ONE scenario and checks ONE outcome. Bug fixes get a
 * "regression test" so the bug can never silently come back.
 */
class RestaurantEnricherImplTest {

    private val coquitlamCentre = GeoPoint(49.2795, -122.7988)

    private val aiSuggestion = RestaurantCardInfo(
        name = "Demo Sushi",
        cuisine = "日本菜",
        district = "Coquitlam",
        address = "2929 Barnet Hwy, Coquitlam, BC",
    )

    // Cards never call Places any more (cost fix): the enricher has no Places dependency at all.
    private fun TestScope.enricher(verifier: FakeAddressVerifier) =
        RestaurantEnricherImpl(verifier, OfflineSkyTrainPlanner(), ioDispatcher = StandardTestDispatcher(testScheduler))

    // ---------- Geocoder path ----------

    @Test
    fun streetLevelMatchInsideVancouverIsVerified() = runTest {
        val verifier = FakeAddressVerifier(mapOf(aiSuggestion.address!! to GeoMatch(coquitlamCentre, isStreetLevel = true)))

        val result = enricher(verifier).enrich(aiSuggestion)

        assertTrue(result.isAddressVerified)
        assertEquals(coquitlamCentre.latitude, result.latitude)
        assertEquals(coquitlamCentre.longitude, result.longitude)
    }

    @Test
    fun cityLevelMatchIsNotVerified() = runTest {
        // REGRESSION TEST: the geocoder found only "Coquitlam" (no street) for a fake
        // restaurant and we used to mark it 已核實.
        val nameQuery = "Demo Sushi, Coquitlam, BC, Canada"
        val verifier = FakeAddressVerifier(mapOf(nameQuery to GeoMatch(coquitlamCentre, isStreetLevel = false)))

        val result = enricher(verifier).enrich(aiSuggestion)

        assertFalse(result.isAddressVerified)
        assertNull(result.latitude)
    }

    @Test
    fun matchOutsideMetroVancouverIsNotVerified() = runTest {
        val hongKong = GeoMatch(GeoPoint(22.3193, 114.1694), isStreetLevel = true)
        val verifier = FakeAddressVerifier(mapOf(aiSuggestion.address!! to hongKong))

        assertFalse(enricher(verifier).enrich(aiSuggestion).isAddressVerified)
    }

    @Test
    fun triesAddressFirstThenNamePlusDistrict() = runTest {
        val verifier = FakeAddressVerifier() // nothing matches

        enricher(verifier).enrich(aiSuggestion)

        assertEquals(
            listOf("2929 Barnet Hwy, Coquitlam, BC", "Demo Sushi, Coquitlam, BC, Canada"),
            verifier.queries,
        )
    }

    @Test
    fun geocoderCrashReturnsTheOriginalUnverifiedSuggestion() = runTest {
        val verifier = FakeAddressVerifier(error = IllegalStateException("boom"))

        val result = enricher(verifier).enrich(aiSuggestion)

        assertEquals(aiSuggestion, result) // unchanged, and no exception escaped
    }

    // ---------- Offline transit hint ----------

    private val metrotownRestaurant = aiSuggestion.copy(name = "Metro Noodle", district = "Burnaby", address = "4700 Kingsway, Burnaby, BC")
    private val metrotownPoint = GeoPoint(49.2262, -123.0036)
    private val userInVancouver = GeoPoint(49.2827, -123.1207)

    @Test
    fun restaurantNearStationGetsRideEstimateAndStationText() = runTest {
        val verifier = FakeAddressVerifier(mapOf(metrotownRestaurant.address!! to GeoMatch(metrotownPoint, isStreetLevel = true)))

        val hint = enricher(verifier).enrich(metrotownRestaurant, ResolvedOrigin(userInVancouver, OriginKind.CURRENT_LOCATION, "目前位置")).transit

        assertTrue(hint != null && hint.text.startsWith("SkyTrain 約"), "was $hint")
        assertTrue(hint.stationText!!.contains("Metrotown"), "was ${hint.stationText}")
    }

    @Test
    fun withoutUserLocationOnlyTheStationTextIsSet() = runTest {
        val verifier = FakeAddressVerifier(mapOf(metrotownRestaurant.address!! to GeoMatch(metrotownPoint, isStreetLevel = true)))

        val result = enricher(verifier).enrich(metrotownRestaurant, origin = null)

        assertNull(result.distanceText)
        assertEquals(result.transit!!.stationText, result.transit!!.text)
        assertTrue(result.transit!!.text.startsWith("近 Metrotown 站"))
    }

    @Test
    fun unverifiedCardHasNoTransitHint() = runTest {
        assertNull(enricher(FakeAddressVerifier()).enrich(aiSuggestion, ResolvedOrigin(userInVancouver, OriginKind.CURRENT_LOCATION, "目前位置")).transit)
    }

    // ---------- M1.1: one origin, three hint modes, raw origin label ----------

    private val maplePoint = GeoPoint(49.2194, -122.5984) // Maple Ridge: no SkyTrain station within walking range
    private fun verifierForMetrotown() =
        FakeAddressVerifier(mapOf(metrotownRestaurant.address!! to GeoMatch(metrotownPoint, isStreetLevel = true)))

    @Test
    fun farAwayRideGivesRideModeWithTheRawGpsLabel() = runTest {
        val origin = ResolvedOrigin(userInVancouver, OriginKind.CURRENT_LOCATION, "目前位置")

        val hint = enricher(verifierForMetrotown()).enrich(metrotownRestaurant, origin).transit!!

        assertEquals(HintMode.RIDE, hint.mode)
        assertEquals("目前位置", hint.originLabel, "raw label: the UI adds 「由…計」")
    }

    @Test
    fun veryCloseOriginGivesWalkMode() = runTest {
        val origin = ResolvedOrigin(GeoPoint(49.2275, -123.0036), OriginKind.CURRENT_LOCATION, "目前位置")

        val hint = enricher(verifierForMetrotown()).enrich(metrotownRestaurant, origin).transit!!

        assertEquals(HintMode.WALK, hint.mode)
        assertTrue(hint.text.startsWith("行路約") && hint.text.endsWith("唔使搭車"), hint.text)
        assertEquals(emptyList(), hint.lines)
    }

    @Test
    fun originWithoutAStationGivesStationOnlyModeAndKeepsTheAreaName() = runTest {
        val origin = ResolvedOrigin(maplePoint, OriginKind.HOME_AREA, "Maple Ridge")

        val hint = enricher(verifierForMetrotown()).enrich(metrotownRestaurant, origin).transit!!

        assertEquals(HintMode.STATION_ONLY, hint.mode)
        assertEquals("Maple Ridge", hint.originLabel)
        assertTrue(hint.text.startsWith("近 Metrotown 站"), hint.text)
    }

    @Test
    fun distanceAndTransitAreMeasuredFromTheSameOrigin() = runTest {
        val origin = ResolvedOrigin(maplePoint, OriginKind.HOME_AREA, "Maple Ridge")

        val result = enricher(verifierForMetrotown()).enrich(metrotownRestaurant, origin)

        assertEquals(formatDistanceAndDriveTime(calculateDistanceKm(maplePoint, metrotownPoint)), result.distanceText)
        assertEquals("Maple Ridge", result.transit!!.originLabel, "the transit pill uses the origin the distance pill used")
    }

    @Test
    fun withoutAnOriginThereIsNoLabel() = runTest {
        val hint = enricher(verifierForMetrotown()).enrich(metrotownRestaurant, origin = null).transit!!

        assertEquals(HintMode.STATION_ONLY, hint.mode)
        assertNull(hint.originLabel)
    }
}
