package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.core.network.AppJson
import com.example.teasteassement.feature.chat.data.local.ChatMessageEntity
import com.example.teasteassement.feature.chat.data.local.toDomain
import com.example.teasteassement.feature.chat.data.remote.dto.RestaurantSuggestionDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 📘 Lesson 12b — JSON edge cases for restaurant cards, on both sides:
 *  - what Gemini sends (RestaurantSuggestionDto), and
 *  - what Room has stored from older app versions (RestaurantCardJson inside ChatMessageEntity).
 */
class RestaurantJsonEdgeCasesTest {

    private fun suggestion(json: String) = AppJson.decodeFromString(RestaurantSuggestionDto.serializer(), json)

    @Test
    fun geminiSuggestionWithOnlyRequiredFieldsParses() {
        val dto = suggestion("""{ "name": "Sakura Ramen", "cuisine": "日本菜", "district": "Coquitlam" }""")

        assertEquals("Sakura Ramen", dto.name)
        assertNull(dto.address)
        assertNull(dto.rating)
        assertTrue(dto.signatureDishes.isEmpty())
    }

    @Test
    fun explicitNullsAndUnknownFieldsAreTolerated() {
        val dto = suggestion(
            """{ "name": "A", "cuisine": "B", "district": "C", "rating": null, "priceRange": null,
                 "openNow": true, "website": "https://example.com" }""",
        )

        assertNull(dto.rating)
        assertNull(dto.priceRange)
    }

    @Test
    fun storedCardWithOnlyTheOriginalFieldsLoadsWithSafeDefaults() {
        // A row written by the very first app version: no address, coordinates, hours, phone…
        val entity = ChatMessageEntity(
            id = 1,
            author = "ASSISTANT",
            text = "試下呢間",
            restaurantsJson = """[{ "name": "Old Place", "cuisine": "粵菜", "district": "Richmond" }]""",
            timestampMillis = 0,
        )

        val card = entity.toDomain(AppJson).restaurants.single()

        assertEquals("Old Place", card.name)
        assertFalse(card.isAddressVerified)
        assertNull(card.latitude)
        assertNull(card.isOpenNow)
        assertNull(card.phoneNumber)
        assertTrue(card.weeklyHours.isEmpty())
        assertTrue(card.photoUrls.isEmpty())
    }

    @Test
    fun emptyOrNullJsonColumnGivesNoCards() {
        for (raw in listOf("", "null", "[]", "{}")) {
            val entity = ChatMessageEntity(id = 1, author = "ASSISTANT", text = "", restaurantsJson = raw, timestampMillis = 0)
            assertTrue(entity.toDomain(AppJson).restaurants.isEmpty(), "restaurantsJson = '$raw'")
        }
    }
}
