package com.example.teasteassement.fakes

import com.example.teasteassement.feature.booking.domain.model.BookingCallState
import com.example.teasteassement.feature.booking.domain.model.BookingRequest
import com.example.teasteassement.feature.booking.domain.repository.VoiceBookingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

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
}
