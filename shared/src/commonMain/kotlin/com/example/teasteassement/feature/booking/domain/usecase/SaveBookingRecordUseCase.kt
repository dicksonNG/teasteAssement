package com.example.teasteassement.feature.booking.domain.usecase

import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.repository.VoiceBookingRepository

class SaveBookingRecordUseCase(private val repository: VoiceBookingRepository) {
    suspend operator fun invoke(record: BookingRecord): Long = repository.saveBookingRecord(record)
}
