package com.example.teasteassement.feature.booking.domain.usecase

import com.example.teasteassement.feature.booking.domain.model.BookingCallState
import com.example.teasteassement.feature.booking.domain.repository.VoiceBookingRepository
import kotlinx.coroutines.flow.Flow

class ObserveBookingCallUseCase(
    private val repository: VoiceBookingRepository,
) {
    operator fun invoke(callId: String): Flow<BookingCallState> = repository.observeCall(callId)
}
