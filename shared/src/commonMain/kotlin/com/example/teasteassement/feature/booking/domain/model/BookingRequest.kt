package com.example.teasteassement.feature.booking.domain.model

/** Everything the AI needs to book a table by phone. Phone numbers are E.164 after validation. */
data class BookingRequest(
    val restaurantName: String,
    /** E.164, e.g. "+16045550123". */
    val targetPhoneNumber: String,
    val partySize: Int,
    /** Free text as the user chose it, e.g. "今晚 7:00". */
    val dateTimeText: String,
    val customerName: String,
    /** E.164 callback number the restaurant can use. */
    val customerCallbackPhone: String,
    val specialNotes: String?,
    /** For history and the calendar event location. */
    val restaurantAddress: String? = null,
)
