package com.example.teasteassement.feature.booking.domain.usecase

import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.repository.VoiceBookingRepository
import kotlinx.coroutines.flow.Flow

class ObserveBookingHistoryUseCase(private val repository: VoiceBookingRepository) {
    operator fun invoke(): Flow<List<BookingRecord>> = repository.observeBookingHistory()
}
