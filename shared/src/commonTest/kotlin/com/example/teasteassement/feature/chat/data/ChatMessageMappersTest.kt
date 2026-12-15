package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.core.network.AppJson
import com.example.teasteassement.feature.chat.data.local.ChatMessageEntity
import com.example.teasteassement.feature.chat.data.local.toDomain
import com.example.teasteassement.feature.chat.data.local.toEntity
import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.model.MessageAuthor
import com.example.teasteassement.feature.chat.domain.model.PlaceReview
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 📘 LESSON 3 — Round-trip & backward-compatibility tests for mappers
 *
 * 1. Round trip: domain → entity → domain must give back the same object.
 *    If someone adds a field and forgets to map it, this test fails.
 * 2. Backward compatibility: users have chat rows saved by OLDER app versions.
 *    Those JSON blobs lack the new fields, and they must still load.
 * 3. Defensive: corrupt data must not crash the chat screen.
 */
class ChatMessageMappersTest {

    private val fullRestaurant = RestaurantCardInfo(
        name = "Demo Sushi",
        cuisine = "日本菜",
        district = "Coquitlam",
        address = "2929 Barnet Hwy, Coquitlam, BC",
        priceRange = "\$25–\$45 CAD",
        rating = 4.5,
        signatureDishes = listOf("三文魚刺身", "海膽手卷"),
        reviewSummary = "魚生新鮮",
        reason = "你鍾意日本菜",
        latitude = 49.2795,
        longitude = -122.7988,
        isAddressVerified = true,
        photoUrls = listOf("https://example.com/1.jpg"),
        googleRating = 4.6,
        googleRatingCount = 321,
        googlePriceLevel = 2,
        websiteUri = "https://demosushi.ca",
        phoneNumber = "(604) 555-0123",
        reviews = listOf(PlaceReview("Alex", 5, "Great!", "1 個月前")),
    )

    @Test
    fun roundTripKeepsEveryField() {
        val original = ChatMessage(
            id = 7,
            author = MessageAuthor.ASSISTANT,
            text = "試下呢間",
            restaurants = listOf(fullRestaurant),
            timestampMillis = 1_700_000_000_000,
        )

        val restored = original.toEntity(AppJson).toDomain(AppJson)

        // data classes compare every property, so one assertEquals covers all fields.
        assertEquals(original, restored)
    }

    @Test
    fun rowsFromOlderAppVersionsStillLoad() {
        // This is exactly what version 1 of the app wrote: no dishes, no coordinates, …
        val legacyEntity = ChatMessageEntity(
            id = 1,
            author = "ASSISTANT",
            text = "舊訊息",
            restaurantsJson = """[{"name":"Old Place","cuisine":"港式","district":"Richmond","priceRange":"$15-30"}]""",
            timestampMillis = 0,
        )

        val restaurant = legacyEntity.toDomain(AppJson).restaurants.single()

        assertEquals("Old Place", restaurant.name)
        assertEquals(emptyList(), restaurant.signatureDishes)
        assertFalse(restaurant.isAddressVerified)
        assertFalse(restaurant.hasCoordinates)
    }

    @Test
    fun corruptRestaurantJsonGivesEmptyListInsteadOfCrashing() {
        val corrupt = ChatMessageEntity(1, "ASSISTANT", "text", restaurantsJson = "{not json", timestampMillis = 0)

        val message = corrupt.toDomain(AppJson)

        assertTrue(message.restaurants.isEmpty())
        assertEquals("text", message.text)
    }

    @Test
    fun unknownAuthorFallsBackToAssistant() {
        val entity = ChatMessageEntity(1, "ROBOT_FROM_THE_FUTURE", "hi", "[]", 0)

        assertEquals(MessageAuthor.ASSISTANT, entity.toDomain(AppJson).author)
    }
}
