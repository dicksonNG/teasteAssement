package com.example.teasteassement.fakes

import com.example.teasteassement.feature.booking.domain.model.BookingCallState
import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.model.BookingRequest
import com.example.teasteassement.feature.booking.domain.repository.VoiceBookingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update

class FakeVoiceBookingRepository(
    override var isLiveCallingConfigured: Boolean = true,
    var scriptedStates: List<BookingCallState> = listOf(
        BookingCallState.Completed(isConfirmed = true, summary = "OK", transcript = null),
    ),
) : VoiceBookingRepository {
    val startedRequests = mutableListOf<BookingRequest>()

    override suspend fun startCall(request: BookingRequest): String {
        startedRequests += request
        return "call-${startedRequests.size}"
    }

    override fun observeCall(callId: String): Flow<BookingCallState> = flowOf(*scriptedStates.toTypedArray())

    val history = MutableStateFlow<List<BookingRecord>>(emptyList())

    override suspend fun saveBookingRecord(record: BookingRecord): Long {
        val id = history.value.size + 1L
        history.update { it + record.copy(id = id) }
        return id
    }

    override fun observeBookingHistory(): Flow<List<BookingRecord>> = history

    override suspend fun deleteBookingRecord(id: Long) {
        history.update { list -> list.filterNot { it.id == id } }
    }
}
