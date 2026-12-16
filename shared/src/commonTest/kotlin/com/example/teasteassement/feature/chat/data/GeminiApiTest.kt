package com.example.teasteassement.feature.chat.data

import kotlin.test.assertFalse
import kotlin.test.assertTrue
import com.example.teasteassement.feature.chat.data.remote.dto.ThinkingConfigDto
import com.example.teasteassement.feature.chat.data.remote.dto.GenerationConfigDto
import com.example.teasteassement.core.network.AppJson
import com.example.teasteassement.core.network.createHttpClient
import com.example.teasteassement.fakes.testMockEngine
import com.example.teasteassement.feature.chat.data.remote.GeminiApi
import com.example.teasteassement.feature.chat.data.remote.GeminiConfig
import com.example.teasteassement.feature.chat.data.remote.dto.ContentDto
import com.example.teasteassement.feature.chat.data.remote.dto.GenerateContentRequest
import com.example.teasteassement.feature.chat.data.remote.dto.PartDto
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ResponseException
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * 📘 LESSON 5 — Fake servers & virtual time
 *
 * GeminiApi retries 503 after 1s then 2s (429 is not retried), then tries a fallback model.
 * Testing this against the real API would be slow and random. Instead:
 *  - A [MockEngine] returns a scripted list of status codes, one per request.
 *  - `runTest` uses VIRTUAL time: `delay(2000)` completes instantly, but
 *    `currentTime` still advances, so we can assert the back-off was correct.
 *  - `assertFailsWith<T> { }` checks that the right exception is thrown.
 */
class GeminiApiTest {

    private val request = GenerateContentRequest(contents = listOf(ContentDto(role = "user", parts = listOf(PartDto("hi")))))

    /** Requested model names, in order — our "spy" on the fake server. */
    private val calledModels = mutableListOf<String>()

    /** Builds a GeminiApi whose server answers with [statuses] in order (last one repeats). */
    private fun TestScope.geminiWithServer(vararg statuses: HttpStatusCode): GeminiApi {
        var call = 0
        val engine = testMockEngine { request ->
            calledModels += request.url.encodedPath.substringAfter("/models/").substringBefore(":")
            val status = statuses[minOf(call++, statuses.lastIndex)]
            respond(
                content = if (status == HttpStatusCode.OK) """{"candidates":[]}""" else """{"error":{}}""",
                status = status,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        return GeminiApi(
            httpClient = createHttpClient(engine),
            config = GeminiConfig(apiKey = "test", model = "primary", fallbackModel = "backup"),
        )
    }

    @Test
    fun successOnFirstTryMakesExactlyOneRequest() = runTest {
        geminiWithServer(HttpStatusCode.OK).generateContent(request)

        assertEquals(listOf("primary"), calledModels)
    }

    @Test
    fun retriesBusyServerWithBackoffThenSucceeds() = runTest {
        val gemini = geminiWithServer(HttpStatusCode.ServiceUnavailable, HttpStatusCode.ServiceUnavailable, HttpStatusCode.OK)

        gemini.generateContent(request)

        assertEquals(listOf("primary", "primary", "primary"), calledModels)
        assertEquals(3_000, currentTime, "waited 1s + 2s of virtual time")
    }

    /** Regression: retrying a 429 within seconds only burned more of a per-minute quota. */
    @Test
    fun quota429IsNotRetriedButTheFallbackModelIsTried() = runTest {
        geminiWithServer(HttpStatusCode.TooManyRequests, HttpStatusCode.OK).generateContent(request)

        assertEquals(listOf("primary", "backup"), calledModels)
        assertEquals(0, currentTime, "no back-off delay for a quota error")
    }

    @Test
    fun whenTheFallbackAlsoFailsTheQuotaErrorIsReported() = runTest {
        val gemini = geminiWithServer(HttpStatusCode.TooManyRequests, HttpStatusCode.NotFound)

        val error = assertFailsWith<ResponseException> { gemini.generateContent(request) }

        assertEquals(HttpStatusCode.TooManyRequests, error.response.status)
    }

    @Test
    fun defaultTimeoutsAllowForSlowFreeTierReplies() {
        val config = GeminiConfig(apiKey = "k", model = "m")
        // Measured 27–52 s per reply on a free-tier key; 30 s cut replies off just before they arrived.
        assertTrue(config.primaryTimeoutMillis >= 60_000)
    }

    @Test
    fun thinkingBudgetIsSentAndOmittedWhenUnset() {
        val schema = kotlinx.serialization.json.JsonObject(emptyMap())
        val off = AppJson.encodeToString(GenerationConfigDto.serializer(), GenerationConfigDto("application/json", schema, thinkingConfig = ThinkingConfigDto(0)))
        val default = AppJson.encodeToString(GenerationConfigDto.serializer(), GenerationConfigDto("application/json", schema))

        assertTrue("\"thinkingConfig\":{\"thinkingBudget\":0}" in off, off)
        assertFalse("thinkingConfig" in default, default)
    }

    @Test
    fun usesFallbackModelAfterRetriesAreExhausted() = runTest {
        // primary: 503, 503, 503 → backup: 200
        val gemini = geminiWithServer(
            HttpStatusCode.ServiceUnavailable, HttpStatusCode.ServiceUnavailable,
            HttpStatusCode.ServiceUnavailable, HttpStatusCode.OK,
        )

        gemini.generateContent(request)

        assertEquals(listOf("primary", "primary", "primary", "backup"), calledModels)
    }

    @Test
    fun whenFallbackAlsoFailsTheOriginal503IsReported() = runTest {
        // Exactly what happened on the emulator: primary busy, fallback 404.
        val gemini = geminiWithServer(
            HttpStatusCode.ServiceUnavailable, HttpStatusCode.ServiceUnavailable,
            HttpStatusCode.ServiceUnavailable, HttpStatusCode.NotFound,
        )

        val error = assertFailsWith<ResponseException> { gemini.generateContent(request) }

        assertEquals(HttpStatusCode.ServiceUnavailable, error.response.status)
    }

    @Test
    fun clientErrorsAreNotRetried() = runTest {
        // A 404 (wrong model / retired model) will never fix itself — fail fast.
        val gemini = geminiWithServer(HttpStatusCode.NotFound)

        assertFailsWith<ResponseException> { gemini.generateContent(request) }

        assertEquals(listOf("primary"), calledModels)
        assertEquals(0, currentTime, "no back-off delay for non-retryable errors")
    }
}
