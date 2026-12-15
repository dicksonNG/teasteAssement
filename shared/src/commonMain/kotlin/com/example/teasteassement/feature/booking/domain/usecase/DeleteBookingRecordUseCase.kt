package com.example.teasteassement.feature.booking.domain.usecase

import com.example.teasteassement.feature.booking.domain.repository.VoiceBookingRepository

class DeleteBookingRecordUseCase(private val repository: VoiceBookingRepository) {
    suspend operator fun invoke(id: Long) = repository.deleteBookingRecord(id)
}
