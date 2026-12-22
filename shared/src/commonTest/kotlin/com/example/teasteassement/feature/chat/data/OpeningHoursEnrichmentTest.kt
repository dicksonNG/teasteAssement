package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.feature.transit.domain.model.OriginKind
import com.example.teasteassement.feature.transit.domain.model.ResolvedOrigin
import com.example.teasteassement.core.network.createHttpClient
import com.example.teasteassement.fakes.FakeAddressVerifier
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.testMockEngine
import com.example.teasteassement.feature.chat.data.enrichment.PlaceDetailEnricher
import com.example.teasteassement.feature.chat.data.enrichment.RestaurantEnricherImpl
import com.example.teasteassement.feature.transit.data.OfflineSkyTrainPlanner
import com.example.teasteassement.feature.chat.data.remote.GeminiPromptFactory
import com.example.teasteassement.feature.chat.data.remote.places.GooglePlacesApi
import com.example.teasteassement.feature.chat.domain.model.GeoMatch
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.presentation.openStatusUi
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OpeningHoursEnrichmentTest {

    private val suggestion = RestaurantCardInfo(name = "Demo Sushi", cuisine = "日本菜", district = "Coquitlam", address = "2929 Barnet Hwy")
    private val userAtWaterfront = GeoPoint(49.2856, -123.1115)

    @Test
    fun placesOpeningHoursAreFilledInByTheDetailStep() = runTest {
        val requestedFieldMasks = mutableListOf<String?>()
        val server = testMockEngine { request ->
            requestedFieldMasks += request.headers["X-Goog-FieldMask"]
            respond(
                """{"places":[{"location":{"latitude":49.2795,"longitude":-122.7988},
                    "currentOpeningHours":{"openNow":true,"nextCloseTime":"2026-12-15T06:30:00Z",
                      "weekdayDescriptions":["星期一: 11:30–22:30","星期二: 11:30–22:30"]}}]}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val detail = PlaceDetailEnricher(
            placesApi = GooglePlacesApi(createHttpClient(server), apiKey = "k"),
            ioDispatcher = StandardTestDispatcher(testScheduler),
            clock = TestTime.clock,
            timeZone = TestTime.vancouver,
        )

        val result = detail.fetch(suggestion)!!

        assertTrue(requestedFieldMasks.single()!!.contains("places.currentOpeningHours"))
        assertEquals(true, result.isOpenNow)
        assertEquals("營業中 · 22:30 打烊", result.openingStatusText, "06:30Z = 22:30 in Vancouver")
        assertEquals(listOf("星期一: 11:30–22:30", "星期二: 11:30–22:30"), result.weeklyHours)
        assertEquals(TestTime.now.toEpochMilliseconds(), result.openingCheckedAtMillis)
    }

    @Test
    fun cardEnrichmentFillsDistanceWithoutAnyPlacesCall() = runTest {
        // REGRESSION TEST (cost fix): cards used to hit Places for every suggestion.
        val enricher = RestaurantEnricherImpl(
            addressVerifier = FakeAddressVerifier(mapOf("2929 Barnet Hwy" to GeoMatch(GeoPoint(49.2795, -122.7988), true))),
            offlinePlanner = OfflineSkyTrainPlanner(),
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        val result = enricher.enrich(suggestion, ResolvedOrigin(userAtWaterfront, OriginKind.CURRENT_LOCATION, "目前位置"))

        assertTrue(result.isAddressVerified)
        assertTrue(result.distanceText!!.startsWith("22.7 km"))
        assertFalse(result.isPlaceDetailLoaded)
        assertNull(result.isOpenNow)
    }

    @Test
    fun withoutUserLocationThereIsNoDistance() = runTest {
        val enricher = RestaurantEnricherImpl(
            addressVerifier = FakeAddressVerifier(mapOf("2929 Barnet Hwy" to GeoMatch(GeoPoint(49.2795, -122.7988), true))),
            offlinePlanner = OfflineSkyTrainPlanner(),
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        val result = enricher.enrich(suggestion, origin = null)

        assertTrue(result.isAddressVerified)
        assertNull(result.distanceText)
        assertNull(result.isOpenNow, "geocoder has no opening hours")
    }

    @Test
    fun promptGetsRoundedLocationNotTheExactOne() {
        val prompt = GeminiPromptFactory.systemInstruction(TasteProfile(), GeoPoint(49.283476, -123.115482))

        assertTrue("緯度 49.28，經度 -123.12" in prompt, prompt)
        assertFalse("49.283476" in prompt, "exact coordinates must not be sent")
        assertFalse("【用戶大概位置】" in GeminiPromptFactory.systemInstruction(TasteProfile(), null))
    }

    @Test
    fun staleOpenStatusIsHiddenOnTheCard() {
        val now = TestTime.now.toEpochMilliseconds()
        val fresh = suggestion.copy(isOpenNow = false, openingStatusText = "休息中", openingCheckedAtMillis = now - 5 * 60_000, isPlaceDetailLoaded = true)
        val stale = fresh.copy(openingCheckedAtMillis = now - 3 * 60 * 60_000)

        assertEquals(false, fresh.openStatusUi(now)!!.isOpen)
        assertNull(fresh.copy(isPlaceDetailLoaded = false).openStatusUi(now), "cards only show the badge after the detail screen loaded Places")
        assertNull(stale.openStatusUi(now), "a 3-hour-old 「休息中」 would be misleading")
    }
}
