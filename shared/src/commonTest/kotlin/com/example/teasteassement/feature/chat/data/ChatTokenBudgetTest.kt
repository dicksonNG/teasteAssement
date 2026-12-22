package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.feature.transit.domain.model.OriginKind
import com.example.teasteassement.feature.transit.domain.model.ResolvedOrigin
import com.example.teasteassement.core.network.AppJson
import com.example.teasteassement.core.network.createHttpClient
import com.example.teasteassement.fakes.FakeChatMessageDao
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.testMockEngine
import com.example.teasteassement.feature.chat.data.local.ChatMessageEntity
import com.example.teasteassement.feature.chat.data.remote.GeminiApi
import com.example.teasteassement.feature.chat.data.remote.GeminiConfig
import com.example.teasteassement.feature.chat.data.repository.ChatRepositoryImpl
import com.example.teasteassement.feature.chat.domain.model.ChatError
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.repository.RestaurantEnricher
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * 📘 Lesson 14b — Asserting on what we SEND, not just what we get back.
 * Token cost is decided by the request body, so the test captures it from the fake server.
 */
class ChatTokenBudgetTest {

    private val dao = FakeChatMessageDao()
    private var lastRequestBody: JsonObject? = null

    private val noOpEnricher = object : RestaurantEnricher {
        override suspend fun enrich(restaurant: RestaurantCardInfo, origin: ResolvedOrigin?) = restaurant
    }

    private fun TestScope.repository(replyJson: String): ChatRepositoryImpl {
        val engine = testMockEngine { request ->
            lastRequestBody = AppJson.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()).jsonObject
            val envelope = """{"candidates":[{"content":{"parts":[{"text":${JsonPrimitive(replyJson)}}]}}]}"""
            respond(envelope, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        return ChatRepositoryImpl(
            dao = dao,
            geminiApi = GeminiApi(createHttpClient(engine), GeminiConfig(apiKey = "k", model = "m", retryDelaysMillis = emptyList())),
            restaurantEnricher = noOpEnricher,
            json = AppJson,
            clock = TestTime.clock,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
    }

    private suspend fun seed(count: Int) = repeat(count) { i ->
        val author = if (i % 2 == 0) "USER" else "ASSISTANT"
        dao.insert(ChatMessageEntity(author = author, text = "msg $i", restaurantsJson = "[]", timestampMillis = i.toLong()))
    }

    private val onTopicReply = """{"isOffTopic":false,"reply":"試下呢間","restaurants":[]}"""

    @Test
    fun onlyTheLastSixMessagesAreSent() = runTest {
        seed(30)

        repository(onTopicReply).sendMessage("Richmond 有咩好食？", TasteProfile())

        val contents = lastRequestBody!!["contents"]!!.jsonArray
        assertEquals(6, contents.size, "30 stored messages, but only 6 go to Gemini")
        assertEquals("Richmond 有咩好食？", contents.last().jsonObject["parts"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content)
    }

    @Test
    fun outputIsCappedAndThinkingIsOff() = runTest {
        repository(onTopicReply).sendMessage("想食拉麵", TasteProfile())

        val config = lastRequestBody!!["generationConfig"]!!.jsonObject
        assertEquals(1024, config["maxOutputTokens"]!!.jsonPrimitive.int)
        assertEquals(0, config["thinkingConfig"]!!.jsonObject["thinkingBudget"]!!.jsonPrimitive.int)
        val required = config["responseSchema"]!!.jsonObject["required"] as JsonArray
        assertTrue(JsonPrimitive("isOffTopic") in required)
    }

    @Test
    fun onlyTheLatestAiTurnCarriesACompactRestaurantNote() = runTest {
        val cards = """[{"name":"Old Place","cuisine":"粵菜","district":"Burnaby"}]"""
        val newer = """[{"name":"Kinton Ramen","cuisine":"拉麵","district":"Richmond","signatureDishes":["Pork Shoyu"],"reason":"long text"}]"""
        dao.insert(ChatMessageEntity(author = "ASSISTANT", text = "舊推介", restaurantsJson = cards, timestampMillis = 1))
        dao.insert(ChatMessageEntity(author = "ASSISTANT", text = "新推介", restaurantsJson = newer, timestampMillis = 2))

        repository(onTopicReply).sendMessage("第一間有冇泊車位？", TasteProfile())

        val texts = lastRequestBody!!["contents"]!!.jsonArray.map { it.jsonObject["parts"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content }
        assertEquals("舊推介", texts[0], "older turns: text only")
        assertEquals("新推介\n［上次推介：Kinton Ramen（Richmond）］", texts[1], "names + districts, no dishes/reasons")
    }

    @Test
    fun anOffTopicReplyIsNotStoredAndRemovesTheQuestion() = runTest {
        val repo = repository("""{"isOffTopic":true,"reply":"我淨係識搵餐廳，想食咩？","restaurants":[]}""")

        val error = repo.sendMessage("今日天氣點？", TasteProfile()).exceptionOrNull()

        val offTopic = assertIs<ChatError.OffTopic>(error)
        assertEquals("我淨係識搵餐廳，想食咩？", offTopic.userMessage)
        assertTrue(dao.rows.value.isEmpty(), "neither the question nor the refusal stays in the chat")
    }
}
