package com.example.teasteassement.feature.booking

import com.example.teasteassement.core.network.createHttpClient
import com.example.teasteassement.fakes.FakeBookingRecordDao
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.testMockEngine
import com.example.teasteassement.feature.booking.data.remote.VapiConfig
import com.example.teasteassement.feature.booking.data.repository.VapiVoiceBookingRepositoryImpl
import com.example.teasteassement.feature.booking.domain.model.BookingCallState
import com.example.teasteassement.feature.booking.domain.model.BookingRequest
import com.example.teasteassement.feature.booking.domain.model.VoiceBookingError
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 📘 LESSON 8c — Testing a polling loop against a scripted fake Vapi server. */
class VapiVoiceBookingRepositoryImplTest {

    private val request = BookingRequest(
        restaurantName = "Demo Sushi",
        targetPhoneNumber = "+16045550123",
        partySize = 2,
        dateTimeText = "今晚 7:00",
        customerName = "陳生",
        customerCallbackPhone = "+17785550199",
        specialNotes = null,
    )
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val sentBodies = mutableListOf<String>()
    private val dao = FakeBookingRecordDao()
    private var getCount = 0

    private fun TestScope.repository(getResponses: List<String>, postStatus: HttpStatusCode = HttpStatusCode.Created) =
        VapiVoiceBookingRepositoryImpl(
            httpClient = createHttpClient(
                testMockEngine { req ->
                    assertEquals("Bearer test-key", req.headers[HttpHeaders.Authorization])
                    if (req.method == HttpMethod.Post) {
                        sentBodies += (req.body as TextContent).text
                        respond("""{"id":"call-123","status":"queued"}""", postStatus, json)
                    } else {
                        assertTrue(req.url.encodedPath.endsWith("/call/call-123"))
                        respond(getResponses[minOf(getCount++, getResponses.lastIndex)], HttpStatusCode.OK, json)
                    }
                },
            ),
            config = VapiConfig(apiKey = "test-key", phoneNumberId = "phone-1"),
            bookingRecordDao = dao,
            clock = TestTime.clock,
            timeZone = TestTime.vancouver,
        )

    @Test
    fun liveCallSendsAHonestBilingualAssistantToTheRightNumber() = runTest {
        val callId = repository(emptyList()).startCall(request)

        assertEquals("call-123", callId)
        val body = sentBodies.single()
        assertTrue("\"number\":\"+16045550123\"" in body)
        assertTrue("\"phoneNumberId\":\"phone-1\"" in body)
        assertTrue("AI assistant" in body, "the assistant must disclose it is an AI")
        assertTrue("Cantonese" in body && "Mandarin" in body)
        assertFalse("test-key" in body, "API key belongs in the header only")
    }

    @Test
    fun pollsEvery2500msUntilTheCallEnds() = runTest {
        val repo = repository(
            listOf(
                """{"id":"call-123","status":"ringing"}""",
                """{"id":"call-123","status":"in-progress","artifact":{"messages":[
                    {"role":"system","message":"prompt"},
                    {"role":"bot","message":"Hi, I'm an AI assistant…"},
                    {"role":"user","message":"Sure, what time?"}]}}""",
                """{"id":"call-123","status":"ended","endedReason":"assistant-ended-call",
                    "analysis":{"summary":"Booked for 7pm, 2 people.","successEvaluation":"true"}}""",
            ),
        )

        val states = repo.observeCall("call-123").toList()

        assertIs<BookingCallState.Dialing>(states[0])
        val live = assertIs<BookingCallState.InProgress>(states[1])
        assertEquals(listOf("AI: Hi, I'm an AI assistant…", "店員: Sure, what time?"), live.liveTranscriptLines)
        val done = assertIs<BookingCallState.Completed>(states[2])
        assertTrue(done.isConfirmed)
        assertEquals("Booked for 7pm, 2 people.", done.summary)
        assertEquals(5_000, currentTime, "two 2.5 s waits between three polls")
    }

    @Test
    fun confirmedBookingIsSavedToHistoryAutomatically() = runTest {
        val repo = repository(
            listOf(
                """{"id":"call-123","status":"ended","endedReason":"assistant-ended-call","transcript":"AI: Hi\nUser: OK",
                    "analysis":{"summary":"Booked for 7pm, 2 people.","successEvaluation":true}}""",
            ),
        )
        val callId = repo.startCall(request.copy(restaurantAddress = "2929 Barnet Hwy"))

        repo.observeCall(callId).toList()

        val saved = dao.rows.value.single()
        assertEquals("Demo Sushi", saved.restaurantName)
        assertEquals("2929 Barnet Hwy", saved.address)
        assertEquals("+16045550123", saved.phoneNumber)
        assertEquals("Booked for 7pm, 2 people.", saved.callSummary)
        assertEquals(TestTime.millis(2026, 12, 14, 19, 0), saved.scheduledEpochMillis, "今晚 7:00 parsed")
        assertEquals(TestTime.now.toEpochMilliseconds(), saved.createdAtMillis)
        assertFalse(saved.isSimulated)
    }

    @Test
    fun unconfirmedCallIsNotSaved() = runTest {
        val repo = repository(
            listOf("""{"id":"call-123","status":"ended","analysis":{"summary":"Fully booked.","successEvaluation":"false"}}"""),
        )
        val callId = repo.startCall(request)

        val last = repo.observeCall(callId).toList().last()

        assertIs<BookingCallState.Completed>(last)
        assertTrue(dao.rows.value.isEmpty())
    }

    @Test
    fun noAnswerBecomesAFriendlyFailure() = runTest {
        val repo = repository(listOf("""{"id":"call-123","status":"ended","endedReason":"customer-did-not-answer"}"""))

        val state = repo.observeCall("call-123").toList().single()

        assertEquals(BookingCallState.Failed("餐廳冇人聽電話，遲啲再試或者自己打過去啦。"), state)
    }

    @Test
    fun withoutKeysNothingIsSentAndStartFails() = runTest {
        val repo = VapiVoiceBookingRepositoryImpl(
            httpClient = createHttpClient(testMockEngine { error("must not call Vapi without keys") }),
            config = VapiConfig(apiKey = "", phoneNumberId = ""),
            bookingRecordDao = dao,
            clock = TestTime.clock,
        )

        assertFalse(repo.isLiveCallingConfigured)
        val error = assertFailsWith<VoiceBookingError.CallFailed> { repo.startCall(request) }
        assertTrue("VAPI_API_KEY" in error.userMessage)
    }

    @Test
    fun badApiKeyGivesACantoneseConfigError() = runTest {
        val error = assertFailsWith<VoiceBookingError.CallFailed> {
            repository(emptyList(), postStatus = HttpStatusCode.Unauthorized).startCall(request)
        }
        assertTrue("VAPI_API_KEY" in error.userMessage)
    }
}
