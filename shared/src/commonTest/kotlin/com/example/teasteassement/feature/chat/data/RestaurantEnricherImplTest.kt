package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.core.network.createHttpClient
import com.example.teasteassement.fakes.FakeAddressVerifier
import com.example.teasteassement.fakes.testMockEngine
import com.example.teasteassement.feature.chat.data.enrichment.RestaurantEnricherImpl
import com.example.teasteassement.feature.chat.data.remote.places.GooglePlacesApi
import com.example.teasteassement.feature.chat.domain.model.GeoMatch
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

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

    /** A Places client whose HTTP engine fails the test if it is ever used. */
    private fun TestScope.disabledPlaces() = GooglePlacesApi(
        httpClient = createHttpClient(MockEngine { fail("Places must not be called without a key") }),
        apiKey = "",
    )

    private fun TestScope.enricher(verifier: FakeAddressVerifier, places: GooglePlacesApi = disabledPlaces()) =
        RestaurantEnricherImpl(verifier, places, ioDispatcher = StandardTestDispatcher(testScheduler))

    // ---------- Geocoder path (no Places key) ----------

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

    // ---------- Places path (key configured, fake server) ----------

    @Test
    fun placesDataIsUsedWhenAKeyIsConfigured() = runTest {
        val fakeServer = testMockEngine { request ->
            val json = headersOf(HttpHeaders.ContentType, "application/json")
            when {
                request.url.encodedPath.endsWith("places:searchText") -> respond(
                    content = """
                        {"places":[{
                          "formattedAddress":"2929 Barnet Hwy, Coquitlam, BC V3B 5R5, Canada",
                          "location":{"latitude":49.2795,"longitude":-122.7988},
                          "rating":4.6, "userRatingCount":321, "priceLevel":"PRICE_LEVEL_MODERATE",
                          "websiteUri":"https://demosushi.ca", "nationalPhoneNumber":"(604) 555-0123",
                          "photos":[{"name":"places/abc/photos/p1"}],
                          "reviews":[{"rating":5,"text":{"text":"好食！"},"authorAttribution":{"displayName":"Alex"},
                                      "relativePublishTimeDescription":"1 個月前"}]
                        }]}
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = json,
                )
                request.url.encodedPath.endsWith("/media") ->
                    respond("""{"photoUri":"https://example.com/p1.jpg"}""", HttpStatusCode.OK, json)
                else -> fail("Unexpected request ${request.url}")
            }
        }
        val places = GooglePlacesApi(createHttpClient(fakeServer), apiKey = "test-key")
        val verifier = FakeAddressVerifier()

        val result = enricher(verifier, places).enrich(aiSuggestion)

        assertTrue(result.isAddressVerified)
        assertEquals("2929 Barnet Hwy, Coquitlam, BC V3B 5R5, Canada", result.address)
        assertEquals(4.6, result.googleRating)
        assertEquals(2, result.googlePriceLevel)
        assertEquals("https://demosushi.ca", result.websiteUri)
        assertEquals("(604) 555-0123", result.phoneNumber)
        assertEquals(listOf("https://example.com/p1.jpg"), result.photoUrls)
        assertEquals("Alex", result.reviews.single().authorName)
        assertTrue(verifier.queries.isEmpty(), "geocoder is not needed when Places succeeds")
        // 📘 Security check: the key travels in a header, never in a URL.
        fakeServer.requestHistory.forEach { request ->
            assertEquals("test-key", request.headers["X-Goog-Api-Key"])
            assertFalse("test-key" in request.url.toString(), "key leaked into ${request.url}")
        }
    }

    @Test
    fun placesErrorFallsBackToTheGeocoder() = runTest {
        // Reproduces what we saw on the emulator: Places → 403 PERMISSION_DENIED.
        val forbidden = testMockEngine { respond("""{"error":{"code":403}}""", HttpStatusCode.Forbidden) }
        val places = GooglePlacesApi(createHttpClient(forbidden), apiKey = "restricted-key")
        val verifier = FakeAddressVerifier(mapOf(aiSuggestion.address!! to GeoMatch(coquitlamCentre, isStreetLevel = true)))

        val result = enricher(verifier, places).enrich(aiSuggestion)

        assertTrue(result.isAddressVerified)
        assertTrue(result.photoUrls.isEmpty())
        assertEquals(1, verifier.queries.size)
    }
}
