package com.example.teasteassement.feature.booking.domain.repository

import com.example.teasteassement.feature.booking.domain.model.BookingCallState
import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.model.BookingRequest
import kotlinx.coroutines.flow.Flow

interface VoiceBookingRepository {
    /** True when Vapi keys are set; otherwise no call can be placed and the feature is hidden. */
    val isLiveCallingConfigured: Boolean

    /**
     * Places a real phone call and returns its id.
     * @throws com.example.teasteassement.feature.booking.domain.model.VoiceBookingError.CallFailed
     */
    suspend fun startCall(request: BookingRequest): String

    /**
     * Emits call progress until the call reaches Completed or Failed, then completes.
     * A confirmed booking is saved to history automatically before Completed is emitted.
     */
    fun observeCall(callId: String): Flow<BookingCallState>

    /** @return the new record's id. */
    suspend fun saveBookingRecord(record: BookingRecord): Long

    /** Saved bookings, upcoming/most recent first. */
    fun observeBookingHistory(): Flow<List<BookingRecord>>

    suspend fun deleteBookingRecord(id: Long)
}
