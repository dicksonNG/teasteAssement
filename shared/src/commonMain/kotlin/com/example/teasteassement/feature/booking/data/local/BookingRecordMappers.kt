package com.example.teasteassement.feature.booking.data.local

import com.example.teasteassement.feature.booking.domain.model.BookingRecord

internal fun BookingRecordEntity.toDomain() = BookingRecord(
    id = id,
    restaurantName = restaurantName,
    address = address,
    phoneNumber = phoneNumber,
    partySize = partySize,
    dateTimeText = dateTimeText,
    scheduledEpochMillis = scheduledEpochMillis,
    customerName = customerName,
    specialNotes = specialNotes,
    callSummary = callSummary,
    transcript = transcript,
    isSimulated = isSimulated,
    createdAtMillis = createdAtMillis,
)

internal fun BookingRecord.toEntity() = BookingRecordEntity(
    id = id,
    restaurantName = restaurantName,
    address = address,
    phoneNumber = phoneNumber,
    partySize = partySize,
    dateTimeText = dateTimeText,
    scheduledEpochMillis = scheduledEpochMillis,
    customerName = customerName,
    specialNotes = specialNotes,
    callSummary = callSummary,
    transcript = transcript,
    isSimulated = isSimulated,
    createdAtMillis = createdAtMillis,
)
