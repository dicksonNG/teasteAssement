package com.example.teasteassement.feature.booking.domain.model

/** Phone helpers for North American (+1) numbers — all restaurants are in Metro Vancouver. */
object PhoneNumbers {

    /** "(604) 555-0123", "604.555.0123", "+1 604 555 0123" → "+16045550123"; anything else → null. */
    fun toE164NorthAmerica(raw: String): String? {
        val digits = raw.filter(Char::isDigit)
        return when {
            digits.length == 10 && digits[0] in '2'..'9' -> "+1$digits"
            digits.length == 11 && digits[0] == '1' && digits[1] in '2'..'9' -> "+$digits"
            else -> null
        }
    }

    /** "+16045550123" → "604-***-0123" so full numbers don't appear in transcripts. */
    fun mask(e164: String): String {
        val digits = e164.filter(Char::isDigit).takeLast(10)
        return if (digits.length == 10) "${digits.take(3)}-***-${digits.takeLast(4)}" else "***"
    }
}
