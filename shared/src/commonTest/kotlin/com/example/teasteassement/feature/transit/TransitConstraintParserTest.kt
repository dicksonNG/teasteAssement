package com.example.teasteassement.feature.transit

import com.example.teasteassement.feature.transit.domain.TransitConstraintParser
import com.example.teasteassement.feature.transit.domain.model.TransitConstraints
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Teaching note: the parser runs on the user's raw chat text, so test both what it must catch and,
 * just as important, ordinary sentences it must leave alone (false positives would silently re-rank results).
 */
class TransitConstraintParserTest {

    private fun parse(text: String) = TransitConstraintParser.parse(text)

    @Test
    fun nearSkyTrainPhrasesAreRecognised() {
        listOf("要近 SkyTrain 站嘅日本菜", "近skytrain有咩好食", "想食近站嘅火鍋").forEach {
            assertTrue(parse(it).nearSkyTrain, it)
        }
    }

    @Test
    fun noTransferPhrasesAreRecognised() {
        listOf("唔好轉車嘅拉麵", "唔使轉車搭到嘅餐廳").forEach {
            assertTrue(parse(it).noTransfer, it)
        }
    }

    @Test
    fun minutesWithinRangeAreParsed() {
        assertEquals(30, parse("30 分鐘內搭到嘅茶餐廳").maxMinutes)
        assertEquals(45, parse("45分鐘內").maxMinutes)
    }

    @Test
    fun outOfRangeMinutesAreIgnored() {
        listOf("3 分鐘內", "200 分鐘內", "0 分鐘內").forEach {
            assertEquals(null, parse(it).maxMinutes, it)
        }
    }

    @Test
    fun severalConstraintsCombine() {
        assertEquals(
            TransitConstraints(nearSkyTrain = true, noTransfer = true, maxMinutes = 30),
            parse("要近 SkyTrain 站，唔好轉車，30 分鐘內"),
        )
    }

    @Test
    fun unrelatedSentencesGiveNoConstraints() {
        listOf(
            "想食拉麵",
            "Richmond 有咩好食？",
            "第二間有冇泊車位？",
            "我想轉換口味，食啲清淡嘅", // 轉 in another sense
            "轉個話題，有冇甜品店推介",
            "幫我轉個地方",
        ).forEach {
            assertTrue(parse(it).isEmpty, "should be empty: $it -> ${parse(it)}")
        }
    }
}
