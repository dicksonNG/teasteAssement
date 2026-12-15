package com.example.teasteassement.feature.booking.domain.model

/** Calendar failures with Cantonese copy for the UI. */
class CalendarError(val userMessage: String, cause: Throwable? = null) : Exception(userMessage, cause)
