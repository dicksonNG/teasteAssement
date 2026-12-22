package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.core.network.AppJson
import com.example.teasteassement.feature.chat.data.local.ChatMessageEntity
import com.example.teasteassement.feature.chat.data.local.toDomain
import com.example.teasteassement.feature.chat.data.local.toEntity
import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.model.HintMode
import com.example.teasteassement.feature.chat.domain.model.MessageAuthor
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.model.TransitHint
import com.example.teasteassement.feature.transit.domain.model.EstimateSource
import com.example.teasteassement.feature.transit.domain.model.TransitLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/**
 * Teaching note: Milestone 1 added card fields (transit, meetsTransitConstraints, isPlaceDetailLoaded) WITHOUT a
 * Room migration, so rows written by the previous app version must still decode. We hand-write an old row,
 * exactly as the old app stored it, and check the new fields get their defaults.
 */
class RestaurantCardJsonCompatTest {

    @Test
    fun rowWithoutTransitFieldsDecodesWithDefaults() {
        val oldRow = ChatMessageEntity(
            id = 1, author = "ASSISTANT", text = "舊訊息", timestampMillis = 0,
            restaurantsJson = """[{"name":"Old Place","cuisine":"港式","district":"Richmond","isOpenNow":true,"distanceText":"3 km"}]""",
        )

        val card = oldRow.toDomain(AppJson).restaurants.single()

        assertEquals("Old Place", card.name)
        assertEquals(true, card.isOpenNow)
        assertEquals("3 km", card.distanceText)
        assertNull(card.transit)
        assertNull(card.meetsTransitConstraints)
        assertFalse(card.isPlaceDetailLoaded)
    }

    @Test
    fun newFieldsRoundTrip() {
        val card = RestaurantCardInfo(
            name = "Demo", cuisine = "日本菜", district = "Burnaby",
            transit = TransitHint(
                text = "SkyTrain 約 32 分鐘，轉 1 次車", stationText = "近 Metrotown 站 · 行 6 分鐘", totalMinutes = 32,
                transfers = 1, lines = listOf(TransitLine.CANADA, TransitLine.EXPO), source = EstimateSource.OFFLINE_SKYTRAIN,
            ),
            meetsTransitConstraints = false,
            isPlaceDetailLoaded = true,
        )
        val message = ChatMessage(3, MessageAuthor.ASSISTANT, "hi", listOf(card), 5)

        assertEquals(message, message.toEntity(AppJson).toDomain(AppJson))
    }

    @Test
    fun unknownFutureLineNamesAreSkippedInsteadOfCrashing() {
        val row = ChatMessageEntity(
            id = 1, author = "ASSISTANT", text = "x", timestampMillis = 0,
            restaurantsJson = """[{"name":"A","cuisine":"c","district":"d",
                "transit":{"text":"t","totalMinutes":20,"lines":["EXPO","HYPERLOOP"],"source":"TELEPORT"}}]""",
        )

        val hint = row.toDomain(AppJson).restaurants.single().transit!!

        assertEquals(listOf(TransitLine.EXPO), hint.lines)
        assertEquals(EstimateSource.OFFLINE_SKYTRAIN, hint.source)
    }

    @Test
    fun oldTransitHintWithoutModeOrOriginLabelDecodesAsRideWithNoLabel() {
        // M1 rows have no `mode` / `originLabel`; M1.1 must keep reading them (no Room migration).
        val row = ChatMessageEntity(
            id = 1, author = "ASSISTANT", text = "x", timestampMillis = 0,
            restaurantsJson = """[{"name":"A","cuisine":"c","district":"d",
                "transit":{"text":"SkyTrain 約 20 分鐘","totalMinutes":20,"lines":["EXPO"],"source":"OFFLINE_SKYTRAIN"}}]""",
        )

        val hint = row.toDomain(AppJson).restaurants.single().transit!!

        assertEquals(HintMode.RIDE, hint.mode)
        assertNull(hint.originLabel)
    }

    @Test
    fun modeAndOriginLabelRoundTrip() {
        HintMode.entries.forEach { mode ->
            val card = RestaurantCardInfo(
                name = "Demo", cuisine = "c", district = "d",
                transit = TransitHint(
                    text = "t", stationText = null, totalMinutes = 8, transfers = 0, lines = emptyList(),
                    source = EstimateSource.OFFLINE_SKYTRAIN, mode = mode, originLabel = "Metrotown 站",
                ),
            )
            val message = ChatMessage(1, MessageAuthor.ASSISTANT, "hi", listOf(card), 0)

            assertEquals(message, message.toEntity(AppJson).toDomain(AppJson), "mode $mode")
        }
    }
}
