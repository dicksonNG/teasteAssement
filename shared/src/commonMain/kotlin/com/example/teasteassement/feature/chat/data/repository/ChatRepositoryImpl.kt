package com.example.teasteassement.feature.chat.data.repository

import com.example.teasteassement.feature.transit.domain.model.TransitConstraints
import com.example.teasteassement.feature.chat.data.remote.dto.ThinkingConfigDto
import com.example.teasteassement.feature.profile.domain.group.GroupDiningContext
import com.example.teasteassement.core.common.AppLog
import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.chat.data.local.ChatMessageDao
import com.example.teasteassement.feature.chat.data.enrichment.PlaceDetailEnricher
import com.example.teasteassement.feature.chat.data.local.ChatMessageEntity
import com.example.teasteassement.feature.chat.data.local.RestaurantCardJson
import com.example.teasteassement.feature.chat.data.local.toJson
import com.example.teasteassement.feature.transit.domain.TransitConstraintRanker
import com.example.teasteassement.feature.transit.domain.TransitOriginResolver
import com.example.teasteassement.feature.transit.domain.model.OriginChoice
import com.example.teasteassement.feature.transit.domain.model.ResolvedOrigin
import com.example.teasteassement.feature.transit.domain.repository.TransitPlanner
import kotlinx.serialization.builtins.ListSerializer
import com.example.teasteassement.feature.chat.data.local.restaurantsToDomain
import com.example.teasteassement.feature.chat.data.local.toDomain
import com.example.teasteassement.feature.chat.data.local.toEntity
import com.example.teasteassement.feature.chat.data.remote.GeminiApi
import com.example.teasteassement.feature.chat.data.remote.GeminiPromptFactory
import com.example.teasteassement.feature.chat.data.remote.GeminiResponseSchema
import com.example.teasteassement.feature.chat.data.remote.dto.AssistantReplyDto
import com.example.teasteassement.feature.chat.data.remote.dto.ContentDto
import com.example.teasteassement.feature.chat.data.remote.dto.GenerateContentRequest
import com.example.teasteassement.feature.chat.data.remote.dto.GenerateContentResponse
import com.example.teasteassement.feature.chat.data.remote.dto.GenerationConfigDto
import com.example.teasteassement.feature.chat.data.remote.dto.PartDto
import com.example.teasteassement.feature.chat.data.remote.dto.RestaurantSuggestionDto
import com.example.teasteassement.feature.chat.data.remote.mock.MockAssistantReplies
import com.example.teasteassement.feature.chat.domain.model.ChatError
import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.model.MessageAuthor
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.repository.ChatRepository
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.repository.RestaurantEnricher
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

class ChatRepositoryImpl(
    private val dao: ChatMessageDao,
    private val geminiApi: GeminiApi,
    private val restaurantEnricher: RestaurantEnricher,
    private val placeDetailEnricher: PlaceDetailEnricher? = null,
    private val transitPlanner: TransitPlanner? = null,
    private val json: Json,
    private val clock: Clock,
    private val ioDispatcher: CoroutineDispatcher,
    /** Prompt location (GPS only) and card origin (GPS, else home area). Null = no location features. */
    private val originResolver: TransitOriginResolver? = null,
    /** Non-null only in debug builds: sample replies when Gemini is busy/unreachable. */
    private val mockReplies: MockAssistantReplies? = null,
) : ChatRepository {

    override fun observeChatHistory(): Flow<List<ChatMessage>> =
        dao.observeAll()
            .map { entities -> entities.map { it.toDomain(json) } }
            .flowOn(ioDispatcher)

    override suspend fun sendMessage(
        text: String,
        profile: TasteProfile,
        isRetry: Boolean,
        group: GroupDiningContext?,
        transitConstraints: TransitConstraints,
    ): Result<ChatMessage> =
        withContext(ioDispatcher) {
            if (!geminiApi.hasApiKey) return@withContext Result.failure(ChatError.MissingApiKey)

            // Persist the user's message first so it shows immediately and survives failures.
            if (!isRetry) dao.insert(newMessage(MessageAuthor.USER, text).toEntity(json))

            suspendRunCatching {
                val history = dao.getRecent(CONTEXT_WINDOW)
                // Only in-bounds GPS may reach Gemini; the home area never does.
                val userLocation = promptLocationOrNull()
                val reply = fetchReply(text, history, profile, userLocation, group, transitConstraints)
                if (reply.isOffTopic) {
                    // Keep off-topic turns out of the chat and out of future AI context.
                    history.lastOrNull { it.author == MessageAuthor.USER.name }?.let { dao.deleteById(it.id) }
                    throw ChatError.OffTopic(reply.reply, isLocal = false)
                }
                // Cards measure from GPS, else the home area; distance and transit share this one origin.
                val origin = cardOriginOrNull()
                // Verify every suggestion in parallel before persisting (never throws).
                val enriched = coroutineScope {
                    reply.restaurants
                        .map { suggestion -> async { restaurantEnricher.enrich(suggestion.toDomain(), origin) } }
                        .awaitAll()
                }
                val restaurants = applyTransitConstraints(enriched, transitConstraints)
                val assistant = newMessage(
                    author = MessageAuthor.ASSISTANT,
                    text = reply.reply,
                    restaurants = restaurants,
                )
                val id = dao.insert(assistant.toEntity(json))
                assistant.copy(id = id)
            }.fold(
                onSuccess = { Result.success(it) },
                onFailure = {
                    AppLog.d("ChatRepository: sendMessage failed: $it")
                    Result.failure(it.toChatError())
                },
            )
        }

    override fun observeRestaurant(messageId: Long, index: Int): Flow<RestaurantCardInfo?> =
        dao.observeById(messageId)
            .map { entity -> entity?.restaurantsToDomain(json)?.getOrNull(index) }
            .flowOn(ioDispatcher)

    override suspend fun enrichRestaurantDetail(messageId: Long, index: Int): Result<Unit> =
        withContext(ioDispatcher) {
            try {
                val entity = dao.getById(messageId)
                    ?: return@withContext Result.failure(ChatError.InvalidResponse())
                val cards = entity.restaurantsToDomain(json)
                val card = cards.getOrNull(index)
                    ?: return@withContext Result.failure(ChatError.InvalidResponse())
                if (card.isPlaceDetailLoaded) return@withContext Result.success(Unit)

                // No Places key: nothing to fetch, not an error (the card simply has no place details).
                if (placeDetailEnricher?.isEnabled != true) return@withContext Result.success(Unit)
                val detailed = placeDetailEnricher.fetch(card)
                    ?: return@withContext Result.failure(ChatError.Network(IllegalStateException("Places unavailable")))
                // Keep card-level fields (distance, transit, constraint flag) the Places step doesn't own.
                val merged = detailed.copy(
                    distanceText = card.distanceText,
                    transit = card.transit,
                    meetsTransitConstraints = card.meetsTransitConstraints,
                    isPlaceDetailLoaded = true,
                )
                val updated = cards.toMutableList().also { it[index] = merged }
                dao.updateRestaurantsJson(
                    messageId,
                    json.encodeToString(ListSerializer(RestaurantCardJson.serializer()), updated.map { it.toJson() }),
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.d("ChatRepository: enrichRestaurantDetail failed: $e")
                Result.failure(e.toChatError())
            }
        }

    /** Adds the per-card "meets" flag and moves matching cards first. No-op without constraints. */
    private fun applyTransitConstraints(
        cards: List<RestaurantCardInfo>,
        constraints: TransitConstraints,
    ): List<RestaurantCardInfo> {
        if (constraints.isEmpty) return cards
        val flagged = cards.map { it.copy(meetsTransitConstraints = TransitConstraintRanker.meets(it.transit, constraints)) }
        return TransitConstraintRanker.rank(flagged, { it.transit }, constraints)
    }

    override suspend fun clearHistory() = withContext(ioDispatcher) { dao.clearAll() }

    /** Location is a nice-to-have: never wait long for it, never fail because of it. */
    private suspend fun promptLocationOrNull(): GeoPoint? = withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) {
        suspendRunCatching { originResolver?.promptLocation() }.getOrNull()
    }

    private suspend fun cardOriginOrNull(): ResolvedOrigin? = withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) {
        suspendRunCatching { originResolver?.resolve(OriginChoice.AUTO) }.getOrNull()
    }

    private fun buildRequest(
        history: List<ChatMessageEntity>,
        profile: TasteProfile,
        userLocation: GeoPoint?,
        group: GroupDiningContext?,
        transitConstraints: TransitConstraints,
    ) =
        GenerateContentRequest(
            systemInstruction = ContentDto(
                parts = listOf(PartDto(GeminiPromptFactory.systemInstruction(
                    profile = profile,
                    userLocation = userLocation,
                    group = group,
                    transitConstraints = transitConstraints,
                    nearestStation = userLocation?.let { transitPlanner?.nearestStation(it) },
                ))),
            ),
            contents = historyContents(history),
            generationConfig = GenerationConfigDto(
                responseMimeType = "application/json",
                responseSchema = GeminiResponseSchema.assistantReply,
                temperature = 0.7,
                // Restaurant chat doesn't need step-by-step reasoning; skipping it saves time and quota.
                thinkingConfig = ThinkingConfigDto(thinkingBudget = 0),
                // Caps the most expensive part of the bill (output costs 5x input).
                maxOutputTokens = MAX_OUTPUT_TOKENS,
            ),
        )

    /**
     * Sliding window sent to Gemini. Only text is sent; restaurant cards are never re-sent in full.
     * The most recent AI turn gets a one-line "names + districts" note so follow-ups like
     * 「第二間有冇泊車位？」 still work, while older turns stay plain text.
     */
    private fun historyContents(history: List<ChatMessageEntity>): List<ContentDto> {
        val lastAssistantId = history.lastOrNull { it.author != MessageAuthor.USER.name }?.id
        return history.map { entity ->
            val isUser = entity.author == MessageAuthor.USER.name
            val text = if (!isUser && entity.id == lastAssistantId) {
                val names = entity.toDomain(json).restaurants.joinToString("；") { "${it.name}（${it.district}）" }
                if (names.isEmpty()) entity.text else "${entity.text}\n［上次推介：$names］"
            } else {
                entity.text
            }
            ContentDto(role = if (isUser) ROLE_USER else ROLE_MODEL, parts = listOf(PartDto(text)))
        }
    }

    private suspend fun fetchReply(
        userText: String,
        history: List<ChatMessageEntity>,
        profile: TasteProfile,
        userLocation: GeoPoint?,
        group: GroupDiningContext?,
        transitConstraints: TransitConstraints,
    ): AssistantReplyDto = try {
        geminiApi.generateContent(buildRequest(history, profile, userLocation, group, transitConstraints)).parseReply()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Only capacity/connectivity failures fall back; config errors (bad key/model) still surface.
        val mock = mockReplies?.takeIf { e.toChatError().let { it is ChatError.Network || it is ChatError.QuotaExceeded } }
            ?: throw e
        AppLog.d("ChatRepository: Gemini unavailable (${e::class.simpleName}); serving DEBUG mock reply")
        mock.replyFor(userText)
    }

    private fun GenerateContentResponse.parseReply(): AssistantReplyDto {
        promptFeedback?.blockReason?.let { throw ChatError.Blocked(it) }
        val candidate = candidates.firstOrNull() ?: throw ChatError.InvalidResponse()
        val raw = candidate.content?.parts.orEmpty().mapNotNull { it.text }.joinToString("")
        if (raw.isBlank()) {
            throw candidate.finishReason?.let { ChatError.Blocked(it) } ?: ChatError.InvalidResponse()
        }
        return json.decodeFromString(AssistantReplyDto.serializer(), raw)
    }

    private fun newMessage(
        author: MessageAuthor,
        text: String,
        restaurants: List<RestaurantCardInfo> = emptyList(),
    ) = ChatMessage(
        id = 0,
        author = author,
        text = text,
        restaurants = restaurants,
        timestampMillis = clock.now().toEpochMilliseconds(),
    )

    private fun RestaurantSuggestionDto.toDomain() = RestaurantCardInfo(
        name = name,
        cuisine = cuisine,
        district = district,
        address = address,
        priceRange = priceRange,
        rating = rating,
        signatureDishes = signatureDishes.map(String::trim).filter(String::isNotEmpty),
        reviewSummary = reviewSummary,
        reason = reason,
    )

    private fun Throwable.toChatError(): ChatError = when (this) {
        is ChatError -> this
        is SerializationException -> ChatError.InvalidResponse(this)
        is ResponseException -> {
            val status = response.status.value
            // 429 = quota used up; 5xx = overloaded; other 4xx are config problems (bad key/model).
            when {
                status == 429 -> ChatError.QuotaExceeded(this)
                status >= 500 -> ChatError.Network(this, isServerBusy = true)
                else -> ChatError.Service(status, this)
            }
        }
        is HttpRequestTimeoutException -> ChatError.Network(this, isServerBusy = true)
        else -> ChatError.Network(this)
    }

    private companion object {
        /** Last 3 user/model turns: enough for follow-ups, without input tokens snowballing. */
        const val CONTEXT_WINDOW = 6
        const val MAX_OUTPUT_TOKENS = 1024
        const val LOCATION_TIMEOUT_MILLIS = 4_000L
        const val ROLE_USER = "user"
        const val ROLE_MODEL = "model"
    }
}
