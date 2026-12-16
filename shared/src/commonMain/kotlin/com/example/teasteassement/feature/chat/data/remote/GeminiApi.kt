package com.example.teasteassement.feature.chat.data.remote

import com.example.teasteassement.core.common.AppLog
import com.example.teasteassement.feature.chat.data.remote.dto.GenerateContentRequest
import com.example.teasteassement.feature.chat.data.remote.dto.GenerateContentResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.delay
import kotlin.coroutines.cancellation.CancellationException

/**
 * Thin Ktor wrapper around Gemini's `generateContent` REST endpoint, hardened against
 * temporary capacity spikes:
 * 1. 503 responses are retried with backoff ([GeminiConfig.retryDelaysMillis], default 1s then 2s).
 *    429 (quota used up) is NOT retried: the quota window is a minute, so quick retries only burn more quota.
 * 2. Each primary attempt is capped at [GeminiConfig.primaryTimeoutMillis] (timeouts are not retried).
 *    Free-tier keys often take 30–50 s per answer, so the default is generous.
 * 3. If the primary model is still 503 after retries, is out of quota (429), or times out, one attempt is made with
 *    [GeminiConfig.fallbackModel]. If that also fails, the original error is rethrown so
 *    callers report "server busy" rather than a fallback-specific error.
 */
class GeminiApi(
    private val httpClient: HttpClient,
    private val config: GeminiConfig,
) {
    val hasApiKey: Boolean get() = config.apiKey.isNotBlank()

    suspend fun generateContent(request: GenerateContentRequest): GenerateContentResponse {
        val primaryError: Exception = try {
            return postWithRetries(config.model, request)
        } catch (e: ResponseException) {
            if (e.response.status != HttpStatusCode.ServiceUnavailable && e.response.status != HttpStatusCode.TooManyRequests) throw e
            e
        } catch (e: HttpRequestTimeoutException) {
            e
        }

        val fallback = config.fallbackModel
        if (fallback.isBlank() || fallback == config.model) throw primaryError

        AppLog.d("GeminiApi: ${config.model} unavailable (${primaryError::class.simpleName}); trying fallback $fallback")
        return try {
            post(fallback, request, config.fallbackTimeoutMillis)
        } catch (e: CancellationException) {
            throw e
        } catch (fallbackError: Exception) {
            AppLog.d("GeminiApi: fallback $fallback failed: ${fallbackError.message?.take(200)}")
            throw primaryError
        }
    }

    private suspend fun postWithRetries(model: String, request: GenerateContentRequest): GenerateContentResponse {
        var attempt = 0
        while (true) {
            try {
                return post(model, request, config.primaryTimeoutMillis)
            } catch (e: ResponseException) {
                val delayMillis = config.retryDelaysMillis.getOrNull(attempt)
                if (e.response.status !in RetryableStatuses || delayMillis == null) throw e
                attempt++
                AppLog.d("GeminiApi: $model returned ${e.response.status.value}; retry $attempt in ${delayMillis}ms")
                delay(delayMillis)
            }
        }
    }

    private suspend fun post(
        model: String,
        request: GenerateContentRequest,
        timeoutMillis: Long,
    ): GenerateContentResponse =
        httpClient.post("$BASE_URL/models/$model:generateContent") {
            timeout {
                requestTimeoutMillis = timeoutMillis
                socketTimeoutMillis = timeoutMillis
            }
            // Sent as a header (not a query param) so the key never appears in URLs/logs.
            header("x-goog-api-key", config.apiKey)
            setBody(request)
        }.body()

    private companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        val RetryableStatuses = setOf(HttpStatusCode.ServiceUnavailable)
    }
}

data class GeminiConfig(
    val apiKey: String,
    val model: String,
    /** Used once if [model] is still 503 after retries, out of quota, or times out. Blank disables fallback. */
    val fallbackModel: String = "",
    /**
     * Per-attempt timeout for [model]. Measured Dec 2026: gemini-3.8-flash on a free-tier key took
     * 27–52 s even for a two-word answer, so anything near 30 s cut off replies that were about to arrive.
     */
    val primaryTimeoutMillis: Long = 75_000,
    val fallbackTimeoutMillis: Long = 45_000,
    /** Delay before each retry; its size is the max retry count. */
    val retryDelaysMillis: List<Long> = listOf(1_000, 2_000),
)
