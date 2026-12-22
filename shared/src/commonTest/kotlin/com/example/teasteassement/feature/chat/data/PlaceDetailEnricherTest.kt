package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.core.network.createHttpClient
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.testMockEngine
import com.example.teasteassement.feature.chat.data.enrichment.PlaceDetailEnricher
import com.example.teasteassement.feature.chat.data.remote.places.GooglePlacesApi
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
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
 * Teaching note: the Places lookup moved out of the chat-card enricher (cost fix). It now runs once
 * per restaurant from the detail screen. These tests are the old "Places path" tests of
 * RestaurantEnricherImplTest, pointed at [PlaceDetailEnricher] with a fake Places server.
 */
class PlaceDetailEnricherTest {

    private val aiSuggestion = RestaurantCardInfo(
        name = "Demo Sushi",
        cuisine = "日本菜",
        district = "Coquitlam",
        address = "2929 Barnet Hwy, Coquitlam, BC",
    )

    private fun TestScope.detail(places: GooglePlacesApi) =
        PlaceDetailEnricher(places, StandardTestDispatcher(testScheduler), TestTime.clock, TestTime.vancouver)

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
        val result = detail(places).fetch(aiSuggestion)!!

        assertTrue(result.isAddressVerified)
        assertEquals("2929 Barnet Hwy, Coquitlam, BC V3B 5R5, Canada", result.address)
        assertEquals(4.6, result.googleRating)
        assertEquals(2, result.googlePriceLevel)
        assertEquals("https://demosushi.ca", result.websiteUri)
        assertEquals("(604) 555-0123", result.phoneNumber)
        assertEquals(listOf("https://example.com/p1.jpg"), result.photoUrls)
        assertEquals("Alex", result.reviews.single().authorName)
        // 📘 Security check: the key travels in a header, never in a URL.
        fakeServer.requestHistory.forEach { request ->
            assertEquals("test-key", request.headers["X-Goog-Api-Key"])
            assertFalse("test-key" in request.url.toString(), "key leaked into ${request.url}")
        }
    }

    @Test
    fun placesErrorReturnsNullSoTheCardStaysUsable() = runTest {
        // Reproduces what we saw on the emulator: Places -> 403 PERMISSION_DENIED.
        val forbidden = testMockEngine { respond("""{"error":{"code":403}}""", HttpStatusCode.Forbidden) }
        val places = GooglePlacesApi(createHttpClient(forbidden), apiKey = "restricted-key")

        assertNull(detail(places).fetch(aiSuggestion))
    }

    @Test
    fun hangingPlacesTimesOutWithNull() = runTest {
        val hanging = testMockEngine { kotlinx.coroutines.delay(60_000); error("unreachable") }
        val places = GooglePlacesApi(createHttpClient(hanging), apiKey = "k")

        assertNull(detail(places).fetch(aiSuggestion))
    }

    @Test
    fun withoutAKeyPlacesIsNeverCalled() = runTest {
        val places = GooglePlacesApi(createHttpClient(testMockEngine { fail("Places must not be called without a key") }), apiKey = "")

        assertNull(detail(places).fetch(aiSuggestion))
    }
}
