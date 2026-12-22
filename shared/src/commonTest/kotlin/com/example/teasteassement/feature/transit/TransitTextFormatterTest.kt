package com.example.teasteassement.feature.transit

import com.example.teasteassement.feature.transit.domain.model.TransitOption
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.TransitTestData
import com.example.teasteassement.feature.transit.domain.TransitTextFormatter
import com.example.teasteassement.feature.transit.domain.model.StationProximity
import com.example.teasteassement.feature.transit.domain.model.TransitLine
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Teaching note: user-facing copy is part of the contract (the spec quotes the exact Cantonese), so we assert
 * exact strings. If a wording change is intended, this test is the one place to update.
 */
class TransitTextFormatterTest {

    private fun at(hour: Int, minute: Int) = LocalDateTime(2026, 12, 14, hour, minute).toInstant(TestTime.vancouver)

    @Test
    fun cardTextWithoutTransfer() {
        assertEquals("SkyTrain 約 25 分鐘，唔使轉車", TransitTextFormatter.cardText(TransitTestData.estimate(total = 25)))
    }

    @Test
    fun cardTextWithOneTransfer() {
        assertEquals("SkyTrain 約 32 分鐘，轉 1 次車", TransitTextFormatter.cardText(TransitTestData.estimate(total = 32, transfers = 1)))
    }

    @Test
    fun stationTextShowsNameAndWalkMinutes() {
        val text = TransitTextFormatter.stationText(StationProximity(TransitTestData.metrotown, walkMinutes = 6))

        assertEquals("近 Metrotown 站 · 行 6 分鐘", text)
    }

    @Test
    fun departureTextPadsMinutesAndNamesTheLine() {
        val text = TransitTextFormatter.departureText(at(6, 5), TransitOption.Ride(TransitTestData.estimate(total = 35)), TestTime.vancouver)

        assertEquals("6:05 出門搭 Expo Line（約 35 分鐘）", text)
    }

    @Test
    fun departureTextJoinsLinesOfATransferTrip() {
        val estimate = TransitTestData.estimate(total = 40, transfers = 1, lines = listOf(TransitLine.CANADA, TransitLine.EXPO))

        assertEquals(
            "17:15 出門搭 Canada Line 轉 Expo Line（約 40 分鐘）",
            TransitTextFormatter.departureText(at(17, 15), TransitOption.Ride(estimate), TestTime.vancouver),
        )
    }

    @Test
    fun departureTextFallsBackToGenericNameWithoutLines() {
        val text = TransitTextFormatter.departureText(at(9, 0), TransitOption.Ride(TransitTestData.estimate(lines = emptyList())), TestTime.vancouver)

        assertTrue(text.startsWith("9:00 出門搭 SkyTrain（"), text)
    }

    @Test
    fun noTextContainsEmojis() {
        val texts = listOf(
            TransitTextFormatter.cardText(TransitTestData.estimate()),
            TransitTextFormatter.stationText(StationProximity(TransitTestData.metrotown, 6)),
            TransitTextFormatter.departureText(at(6, 25), TransitOption.Ride(TransitTestData.estimate()), TestTime.vancouver),
        )
        texts.forEach { text ->
            // Emoji live in supplementary planes (surrogate pairs) or the misc-symbols blocks.
            assertTrue(text.none { it.isSurrogate() || it.code in 0x2600..0x27BF }, "emoji in: $text")
        }
    }
}
