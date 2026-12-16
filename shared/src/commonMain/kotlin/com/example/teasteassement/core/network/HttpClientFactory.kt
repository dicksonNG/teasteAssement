package com.example.teasteassement.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.logging.SIMPLE
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

val AppJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
    isLenient = true
}

/** Builds the shared [HttpClient]; the platform supplies the [engine] (OkHttp / Darwin). */
/**
 * @param enableLogging debug builds only: logs method, URL and status (INFO never logs headers,
 *   so API keys stay out of logs). Release builds log nothing.
 */
fun createHttpClient(engine: HttpClientEngine, json: Json = AppJson, enableLogging: Boolean = false): HttpClient =
    HttpClient(engine) {
        expectSuccess = true
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout) {
            requestTimeoutMillis = 90_000 // Gemini overrides per request (see GeminiConfig)
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 90_000
        }
        if (enableLogging) install(Logging) {
            // SIMPLE prints to stdout (logcat / Xcode console); the default SLF4J
            // logger has no provider on Android. INFO excludes headers, so the
            // API key never reaches logs.
            logger = Logger.SIMPLE
            level = LogLevel.INFO
        }
        defaultRequest { contentType(ContentType.Application.Json) }
    }
