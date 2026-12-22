package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.feature.transit.domain.model.OriginKind
import com.example.teasteassement.feature.transit.domain.model.ResolvedOrigin
import com.example.teasteassement.core.network.AppJson
import com.example.teasteassement.core.network.createHttpClient
import com.example.teasteassement.fakes.FakeChatMessageDao
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.TransitTestData.hint
import com.example.teasteassement.fakes.testMockEngine
import com.example.teasteassement.feature.chat.data.enrichment.PlaceDetailEnricher
import com.example.teasteassement.feature.chat.data.local.restaurantsToDomain
import com.example.teasteassement.feature.chat.data.local.toEntity
import com.example.teasteassement.feature.chat.data.remote.GeminiApi
import com.example.teasteassement.feature.chat.data.remote.GeminiConfig
import com.example.teasteassement.feature.chat.data.remote.places.GooglePlacesApi
import com.example.teasteassement.feature.chat.data.repository.ChatRepositoryImpl
import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.MessageAuthor
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.repository.RestaurantEnricher
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.core.location.GeoPoint as CoreGeoPoint
import com.example.teasteassement.fakes.FakeAddressVerifier
import com.example.teasteassement.fakes.FakeLocationProvider
import com.example.teasteassement.fakes.FakeMetroAreaDirectory
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.feature.chat.data.enrichment.RestaurantEnricherImpl
import com.example.teasteassement.feature.chat.domain.model.GeoMatch
import com.example.teasteassement.feature.transit.data.OfflineSkyTrainPlanner
import com.example.teasteassement.feature.transit.domain.TransitOriginResolver
import com.example.teasteassement.feature.transit.domain.model.MetroArea
import com.example.teasteassement.feature.transit.domain.model.TransitConstraints
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Teaching note: two Milestone 1 behaviours of ChatRepositoryImpl, tested through its public API with a
 * fake DAO and fake HTTP servers (one for Places, one for Gemini):
 * 1. enrichRestaurantDetail calls Places at most once per card and saves the result into the card JSON.
 * 2. With transit constraints in the message, cards are re-ordered (never dropped) and flagged.
 */
class ChatRepositoryTransitTest {

    private val dao = FakeChatMessageDao()
    private val json = AppJson

    private val seededCard = RestaurantCardInfo(
        name = "Demo Sushi", cuisine = "日本菜", district = "Burnaby", address = "1 Main St, Burnaby, BC",
        distanceText = "2.4 km", transit = hint(total = 25), meetsTransitConstraints = true,
    )

    private suspend fun seedMessage(card: RestaurantCardInfo = seededCard): Long =
        dao.insert(
            ChatMessage(0, MessageAuthor.ASSISTANT, "試下", listOf(card), 1L).toEntity(json),
        )

    private fun placesEngine(scope: TestScope, status: HttpStatusCode = HttpStatusCode.OK, body: String = PLACES_BODY): MockEngine =
        scope.testMockEngine {
            respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }

    private fun TestScope.detailRepository(engine: MockEngine, apiKey: String = "test-key"): ChatRepositoryImpl {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return ChatRepositoryImpl(
            dao = dao,
            geminiApi = GeminiApi(createHttpClient(engine), GeminiConfig(apiKey = "k", model = "m", retryDelaysMillis = emptyList())),
            restaurantEnricher = passThroughEnricher,
            placeDetailEnricher = PlaceDetailEnricher(
                GooglePlacesApi(createHttpClient(engine), apiKey = apiKey), dispatcher, TestTime.clock, TestTime.vancouver,
            ),
            json = json,
            clock = TestTime.clock,
            ioDispatcher = dispatcher,
        )
    }

    private val passThroughEnricher = object : RestaurantEnricher {
        override suspend fun enrich(restaurant: RestaurantCardInfo, origin: ResolvedOrigin?) = restaurant
    }

    private fun savedCard(id: Long) = dao.rows.value.first { it.id == id }.restaurantsToDomain(json).single()

    // ---------- enrichRestaurantDetail ----------

    @Test
    fun firstDetailOpenCallsPlacesOnceAndMarksTheCardLoaded() = runTest {
        val engine = placesEngine(this)
        val repo = detailRepository(engine)
        val id = seedMessage()

        val result = repo.enrichRestaurantDetail(id, 0)

        assertTrue(result.isSuccess)
        assertEquals(1, engine.requestHistory.count { it.url.encodedPath.endsWith("places:searchText") })
        val saved = savedCard(id)
        assertTrue(saved.isPlaceDetailLoaded)
        assertEquals(4.6, saved.googleRating)
        assertEquals("2.4 km", saved.distanceText, "card-level fields survive the Places merge")
        assertEquals(seededCard.transit, saved.transit)
        assertEquals(true, saved.meetsTransitConstraints)
    }

    @Test
    fun secondDetailOpenMakesNoRequest() = runTest {
        val engine = placesEngine(this)
        val repo = detailRepository(engine)
        val id = seedMessage()
        repo.enrichRestaurantDetail(id, 0)
        val requestsAfterFirst = engine.requestHistory.size

        val second = repo.enrichRestaurantDetail(id, 0)

        assertTrue(second.isSuccess)
        assertEquals(requestsAfterFirst, engine.requestHistory.size, "no Places call for an already loaded card")
    }

    @Test
    fun withoutAPlacesKeyItSucceedsWithoutMarkingTheCard() = runTest {
        val engine = placesEngine(this)
        val repo = detailRepository(engine, apiKey = "")
        val id = seedMessage()

        val result = repo.enrichRestaurantDetail(id, 0)

        assertTrue(result.isSuccess)
        assertTrue(engine.requestHistory.isEmpty())
        assertFalse(savedCard(id).isPlaceDetailLoaded)
    }

    @Test
    fun placesFailureIsAFailureAndLeavesTheCardUnchanged() = runTest {
        val repo = detailRepository(placesEngine(this, HttpStatusCode.Forbidden, """{"error":{"code":403}}"""))
        val id = seedMessage()
        val before = dao.rows.value.first { it.id == id }.restaurantsJson

        val result = repo.enrichRestaurantDetail(id, 0)

        assertTrue(result.isFailure)
        assertEquals(before, dao.rows.value.first { it.id == id }.restaurantsJson)
        assertFalse(savedCard(id).isPlaceDetailLoaded, "a failed fetch must be retried next time")
    }

    @Test
    fun unknownMessageOrIndexIsAFailure() = runTest {
        val repo = detailRepository(placesEngine(this))
        val id = seedMessage()

        assertTrue(repo.enrichRestaurantDetail(999, 0).isFailure)
        assertTrue(repo.enrichRestaurantDetail(id, 5).isFailure)
    }

    // ---------- constraint ranking in sendMessage ----------

    private val transferCard = hint(transfers = 1)
    private val directCard = hint(transfers = 0)

    /** Attaches a transit hint by restaurant name: "Transfer *" needs a transfer, "Direct *" does not, others unknown. */
    private val hintingEnricher = object : RestaurantEnricher {
        override suspend fun enrich(restaurant: RestaurantCardInfo, origin: ResolvedOrigin?) = when {
            restaurant.name.startsWith("Transfer") -> restaurant.copy(transit = transferCard)
            restaurant.name.startsWith("Direct") -> restaurant.copy(transit = directCard)
            else -> restaurant
        }
    }

    private var lastGeminiRequest = ""

    private fun TestScope.chatRepository(): ChatRepositoryImpl {
        val replyJson = """{"isOffTopic":false,"reply":"試下呢幾間","restaurants":[
            {"name":"Transfer Cafe","cuisine":"茶餐廳","district":"Richmond"},
            {"name":"Unknown Cafe","cuisine":"茶餐廳","district":"Burnaby"},
            {"name":"Direct Cafe","cuisine":"茶餐廳","district":"Burnaby"}]}"""
        val engine = testMockEngine { request ->
            lastGeminiRequest = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
            val envelope = """{"candidates":[{"content":{"parts":[{"text":${JsonPrimitive(replyJson)}}]}}]}"""
            respond(envelope, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        return ChatRepositoryImpl(
            dao = dao,
            geminiApi = GeminiApi(createHttpClient(engine), GeminiConfig(apiKey = "k", model = "m", retryDelaysMillis = emptyList())),
            restaurantEnricher = hintingEnricher,
            json = json,
            clock = TestTime.clock,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
    }

    @Test
    fun noTransferConstraintPutsTheDirectCardFirstAndFlagsEveryCard() = runTest {
        val message = chatRepository()
            .sendMessage("唔好轉車嘅茶餐廳", TasteProfile(), transitConstraints = TransitConstraints(noTransfer = true))
            .getOrThrow()

        assertEquals(listOf("Direct Cafe", "Unknown Cafe", "Transfer Cafe"), message.restaurants.map { it.name })
        assertEquals(listOf(true, null, false), message.restaurants.map { it.meetsTransitConstraints })
        assertEquals(message.restaurants.map { it.name }, savedNames(message.id), "the saved row has the same order")
        assertTrue("交通要求" in lastGeminiRequest, "the prompt got the transit line")
    }

    @Test
    fun withoutConstraintsGeminiOrderIsKeptAndNothingIsFlagged() = runTest {
        val message = chatRepository().sendMessage("想食茶餐廳", TasteProfile()).getOrThrow()

        assertEquals(listOf("Transfer Cafe", "Unknown Cafe", "Direct Cafe"), message.restaurants.map { it.name })
        assertTrue(message.restaurants.all { it.meetsTransitConstraints == null })
        assertFalse("交通要求" in lastGeminiRequest)
    }

    // ---------- privacy: the home area never reaches Gemini ----------

    private val homeArea = MetroArea("area_maple", "Maple Ridge 附近", "Maple Ridge", CoreGeoPoint(49.2194, -122.5984))

    private fun TestScope.privacyRepository(gps: CoreGeoPoint?): ChatRepositoryImpl {
        val replyJson = """{"isOffTopic":false,"reply":"試下","restaurants":[
            {"name":"Metro Noodle","cuisine":"麵","district":"Burnaby","address":"4700 Kingsway, Burnaby, BC"}]}"""
        val engine = testMockEngine { request ->
            lastGeminiRequest = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
            val envelope = """{"candidates":[{"content":{"parts":[{"text":${JsonPrimitive(replyJson)}}]}}]}"""
            respond(envelope, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val dispatcher = StandardTestDispatcher(testScheduler)
        val resolver = TransitOriginResolver(
            FakeLocationProvider(gps),
            FakeTasteProfileRepository(TasteProfile(homeAreaId = homeArea.id)),
            FakeMetroAreaDirectory(listOf(homeArea)),
        )
        val planner = OfflineSkyTrainPlanner()
        val verifier = FakeAddressVerifier(mapOf("4700 Kingsway, Burnaby, BC" to GeoMatch(GeoPoint(49.2262, -123.0036), true)))
        return ChatRepositoryImpl(
            dao = dao,
            geminiApi = GeminiApi(createHttpClient(engine), GeminiConfig(apiKey = "k", model = "m", retryDelaysMillis = emptyList())),
            restaurantEnricher = RestaurantEnricherImpl(verifier, planner, dispatcher),
            transitPlanner = planner,
            json = json,
            clock = TestTime.clock,
            ioDispatcher = dispatcher,
            originResolver = resolver,
        )
    }

    private fun assertHomeAreaNotInPrompt() {
        assertTrue(lastGeminiRequest.isNotEmpty(), "Gemini was called")
        assertFalse("Maple Ridge" in lastGeminiRequest, "area name leaked into the Gemini request")
        assertFalse("49.2194" in lastGeminiRequest || "-122.5984" in lastGeminiRequest, "area coordinates leaked into the Gemini request")
    }

    @Test
    fun noGpsKeepsTheHomeAreaOutOfTheGeminiRequestButCardsStillUseIt() = runTest {
        val message = privacyRepository(gps = null).sendMessage("附近食咩", TasteProfile()).getOrThrow()

        assertHomeAreaNotInPrompt()
        assertEquals("Maple Ridge 附近", message.restaurants.single().transit?.originLabel)
        assertEquals("Maple Ridge 附近", savedCard(message.id, 0).transit?.originLabel, "the saved snapshot carries the label")
    }

    @Test
    fun gpsOutsideMetroVancouverIsNotSentAndFallsBackToTheHomeAreaForCards() = runTest {
        val mountainView = CoreGeoPoint(37.39, -122.08)

        val message = privacyRepository(gps = mountainView).sendMessage("附近食咩", TasteProfile()).getOrThrow()

        assertHomeAreaNotInPrompt()
        assertFalse("37.39" in lastGeminiRequest, "out-of-bounds GPS must not reach Gemini either")
        assertEquals("Maple Ridge 附近", message.restaurants.single().transit?.originLabel)
    }

    @Test
    fun inBoundsGpsLabelsTheCardAsCurrentLocation() = runTest {
        val message = privacyRepository(gps = CoreGeoPoint(49.2827, -123.1207)).sendMessage("附近食咩", TasteProfile()).getOrThrow()

        assertHomeAreaNotInPrompt()
        assertEquals("目前位置", message.restaurants.single().transit?.originLabel)
    }

    private fun savedCard(messageId: Long, index: Int) =
        dao.rows.value.first { it.id == messageId }.restaurantsToDomain(json)[index]

    private fun savedNames(id: Long) = dao.rows.value.first { it.id == id }.restaurantsToDomain(json).map { it.name }

    private companion object {
        val PLACES_BODY = """
            {"places":[{
              "formattedAddress":"1 Main St, Burnaby, BC V5H 1A1, Canada",
              "location":{"latitude":49.2795,"longitude":-122.7988},
              "rating":4.6, "userRatingCount":321, "priceLevel":"PRICE_LEVEL_MODERATE"
            }]}
        """.trimIndent()
    }
}
