package com.example.teasteassement.feature.booking.data.repository

import com.example.teasteassement.feature.booking.data.local.BookingRecordDao
import com.example.teasteassement.feature.booking.data.local.toDomain
import com.example.teasteassement.feature.booking.data.local.toEntity
import com.example.teasteassement.feature.booking.data.remote.VapiCall
import com.example.teasteassement.feature.booking.data.remote.VapiConfig
import com.example.teasteassement.feature.booking.data.remote.VapiPromptFactory
import com.example.teasteassement.feature.booking.data.remote.toCallState
import com.example.teasteassement.feature.booking.domain.model.BookingCallState
import com.example.teasteassement.feature.booking.domain.model.BookingDateTimeParser
import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.model.BookingRequest
import com.example.teasteassement.feature.booking.domain.model.VoiceBookingError
import com.example.teasteassement.feature.booking.domain.repository.VoiceBookingRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.TimeZone
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

/**
 * Places a real call: POST /call, then polls GET /call/{id} every [pollIntervalMillis]
 * until the call ends. Without Vapi keys nothing can be dialled and [startCall] fails.
 *
 * The key is sent only as a Bearer header (never in a URL), so it stays out of logs.
 *
 * When a call ends with a confirmed booking, a [BookingRecord] is saved to Room before
 * Completed is emitted, so history and "add to calendar" work even if the screen closed.
 */
class VapiVoiceBookingRepositoryImpl(
    private val httpClient: HttpClient,
    private val config: VapiConfig,
    private val bookingRecordDao: BookingRecordDao,
    private val clock: Clock,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
    private val pollIntervalMillis: Long = 2_500,
    private val maxTrackingMillis: Long = 15 * 60_000,
) : VoiceBookingRepository {

    override val isLiveCallingConfigured: Boolean get() = config.isConfigured

    /** Requests of calls started in this process, needed to build the history record. */
    private val pendingRequests = mutableMapOf<String, BookingRequest>()

    override suspend fun startCall(request: BookingRequest): String {
        if (!config.isConfigured) {
            throw VoiceBookingError.CallFailed("未設定 Vapi（VAPI_API_KEY / VAPI_PHONE_NUMBER_ID），AI 未能打電話。")
        }
        return try {
            httpClient.post("$BASE_URL/call") {
                bearerAuth(config.apiKey)
                setBody(VapiPromptFactory.createCallRequest(request, config.phoneNumberId))
            }.body<VapiCall>().id.also { callId -> pendingRequests[callId] = request }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ResponseException) {
            throw VoiceBookingError.CallFailed(httpErrorMessage(e.response.status.value), e)
        } catch (e: Exception) {
            throw VoiceBookingError.CallFailed("網絡好似有問題，未能叫 AI 打出去。", e)
        }
    }

    override fun observeCall(callId: String): Flow<BookingCallState> = flow {
        var elapsed = 0L
        var consecutiveErrors = 0
        while (true) {
            val call = try {
                httpClient.get("$BASE_URL/call/$callId") { bearerAuth(config.apiKey) }.body<VapiCall>()
                    .also { consecutiveErrors = 0 }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (++consecutiveErrors >= MAX_CONSECUTIVE_ERRORS) {
                    emit(BookingCallState.Failed("同 AI 通話服務失去聯絡，通話可能仍然進行緊，請去 Vapi Dashboard 睇結果。"))
                    return@flow
                }
                null
            }
            if (call != null) {
                val state = call.toCallState()
                emit(state)
                if (state is BookingCallState.Completed || state is BookingCallState.Failed) return@flow
            }
            if (elapsed >= maxTrackingMillis) {
                emit(BookingCallState.Failed("通話太耐，已經停止追蹤；請去 Vapi Dashboard 睇結果。"))
                return@flow
            }
            delay(pollIntervalMillis)
            elapsed += pollIntervalMillis
        }
    }.distinctUntilChanged()
        .onEach { state ->
            if (state is BookingCallState.Completed && state.isConfirmed) {
                pendingRequests.remove(callId)?.let { request -> saveBookingRecord(request.toRecord(state)) }
            }
        }

    override suspend fun saveBookingRecord(record: BookingRecord): Long = bookingRecordDao.insert(record.toEntity())

    override fun observeBookingHistory(): Flow<List<BookingRecord>> =
        bookingRecordDao.observeAllOrderedByDate().map { entities -> entities.map { it.toDomain() } }

    override suspend fun deleteBookingRecord(id: Long) = bookingRecordDao.deleteById(id)

    private fun BookingRequest.toRecord(result: BookingCallState.Completed): BookingRecord {
        val now = clock.now()
        return BookingRecord(
            restaurantName = restaurantName,
            address = restaurantAddress,
            phoneNumber = targetPhoneNumber,
            partySize = partySize,
            dateTimeText = dateTimeText,
            scheduledEpochMillis = BookingDateTimeParser.parse(dateTimeText, now, timeZone),
            customerName = customerName,
            specialNotes = specialNotes,
            callSummary = result.summary,
            transcript = result.transcript,
            isSimulated = false,
            createdAtMillis = now.toEpochMilliseconds(),
        )
    }

    private fun httpErrorMessage(status: Int): String = when (status) {
        401, 403 -> "Vapi API Key 無效或者冇權限，請檢查 VAPI_API_KEY。"
        400, 422 -> "Vapi 拒絕咗通話請求（$status），請檢查 VAPI_PHONE_NUMBER_ID 同餐廳電話。"
        402 -> "Vapi 戶口餘額不足，未能打出去。"
        429 -> "Vapi 而家太多請求，請過一陣再試。"
        else -> "Vapi 服務出錯（$status），請再試。"
    }

    private companion object {
        const val BASE_URL = "https://api.vapi.ai"
        const val MAX_CONSECUTIVE_ERRORS = 3
    }
}
