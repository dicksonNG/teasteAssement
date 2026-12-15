package com.example.teasteassement.feature.chat.domain.model

import com.example.teasteassement.core.common.encodeUrlQueryComponent

/**
 * How the user can reserve a table. Always resolves to something that works,
 * so the user never lands on a broken / 404 link:
 * - [Website] when Google Places gave us an official http(s) site
 * - [OpenTableSearch] otherwise: a search page that always exists
 */
sealed interface BookingOption {
    val url: String

    data class Website(override val url: String) : BookingOption
    data class OpenTableSearch(override val url: String) : BookingOption
}

/** Picks the best booking link for this restaurant. Pure function, no I/O. */
fun RestaurantCardInfo.bookingOption(): BookingOption {
    val website = websiteUri?.trim()?.takeIf(::isSafeWebUrl)
    if (website != null) return BookingOption.Website(website)

    val term = "${name.encodeUrlQueryComponent()}%20${district.encodeUrlQueryComponent()}"
    return BookingOption.OpenTableSearch("https://www.opentable.ca/s?term=$term")
}

/**
 * A phone number reduced to what a `tel:` URI may contain (digits and a leading '+'),
 * or `null` if it is too short to be a real number.
 */
fun RestaurantCardInfo.dialablePhoneNumber(): String? {
    val raw = phoneNumber?.trim().orEmpty()
    val digits = raw.filter(Char::isDigit)
    if (digits.length < MIN_PHONE_DIGITS) return null
    return if (raw.startsWith("+")) "+$digits" else digits
}

/** Only plain web links: blocks `javascript:`, `intent:`, `file:` and other schemes. */
private fun isSafeWebUrl(url: String): Boolean {
    val lower = url.lowercase()
    return (lower.startsWith("https://") || lower.startsWith("http://")) && lower.length > "https://".length
}

private const val MIN_PHONE_DIGITS = 7
