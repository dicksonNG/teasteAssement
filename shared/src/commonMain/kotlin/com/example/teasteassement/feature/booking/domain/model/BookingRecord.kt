package com.example.teasteassement.feature.booking.domain.model

/** A confirmed reservation saved after a successful AI booking call. */
data class BookingRecord(
    val id: Long = 0,
    val restaurantName: String,
    val address: String?,
    /** E.164 number the AI called. */
    val phoneNumber: String,
    val partySize: Int,
    /** What the user picked, e.g. "聽晚 7:30". */
    val dateTimeText: String,
    /** Best-effort parse of [dateTimeText]; null when it couldn't be understood. */
    val scheduledEpochMillis: Long?,
    val customerName: String,
    val specialNotes: String?,
    val callSummary: String,
    val transcript: String?,
    /** Always false today: only real (Vapi) calls are saved. Kept for a future simulator. */
    val isSimulated: Boolean = false,
    val createdAtMillis: Long,
)
