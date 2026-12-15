package com.example.teasteassement.feature.chat.domain

import com.example.teasteassement.feature.chat.domain.model.BookingOption
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.model.bookingOption
import com.example.teasteassement.feature.chat.domain.model.dialablePhoneNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * 📘 LESSON 7 — Testing a business rule (and its security edges)
 *
 * `bookingOption()` decides where "訂座" goes. Because it lives in the domain layer as a
 * pure function, it needs no fakes at all. Note the security cases: a link coming from
 * outside (Places, or a future AI field) must never become a `javascript:` or `intent:` URL.
 */
class BookingOptionTest {

    private val restaurant = RestaurantCardInfo(name = "Demo Sushi", cuisine = "日本菜", district = "Coquitlam")

    @Test
    fun officialWebsiteIsPreferred() {
        val option = restaurant.copy(websiteUri = "https://demosushi.ca/reserve").bookingOption()

        assertEquals(BookingOption.Website("https://demosushi.ca/reserve"), option)
    }

    @Test
    fun withoutWebsiteFallsBackToOpenTableSearch() {
        val option = restaurant.bookingOption()

        assertIs<BookingOption.OpenTableSearch>(option)
        assertEquals("https://www.opentable.ca/s?term=Demo%20Sushi%20Coquitlam", option.url)
    }

    @Test
    fun specialCharactersAreEncodedInTheSearchUrl() {
        val option = restaurant.copy(name = "Joe's & Co", district = "Burnaby (Metrotown)").bookingOption()

        assertEquals("https://www.opentable.ca/s?term=Joe%27s%20%26%20Co%20Burnaby%20%28Metrotown%29", option.url)
    }

    @Test
    fun unsafeOrBrokenWebsitesAreIgnored() {
        listOf("javascript:alert(1)", "intent://evil#Intent;end", "file:///etc/passwd", "https://", "   ", "").forEach { bad ->
            assertIs<BookingOption.OpenTableSearch>(restaurant.copy(websiteUri = bad).bookingOption(), "websiteUri = '$bad'")
        }
    }

    @Test
    fun phoneNumbersAreReducedToDialableDigits() {
        assertEquals("6045550123", restaurant.copy(phoneNumber = "(604) 555-0123").dialablePhoneNumber())
        assertEquals("+16045550123", restaurant.copy(phoneNumber = "+1 604-555-0123").dialablePhoneNumber())
    }

    @Test
    fun missingOrTooShortPhoneNumbersAreNotDialable() {
        assertNull(restaurant.dialablePhoneNumber())
        assertNull(restaurant.copy(phoneNumber = "12-34").dialablePhoneNumber())
        assertNull(restaurant.copy(phoneNumber = "call us!").dialablePhoneNumber())
    }
}
