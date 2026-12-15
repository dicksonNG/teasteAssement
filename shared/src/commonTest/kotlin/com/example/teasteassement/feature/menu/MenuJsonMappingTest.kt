package com.example.teasteassement.feature.menu

import com.example.teasteassement.core.network.AppJson
import com.example.teasteassement.feature.menu.data.remote.MenuAnalysisDto
import com.example.teasteassement.feature.menu.data.remote.toDomain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 📘 Lesson 12 — JSON edge cases (what happens when the AI's JSON is "almost right").
 *
 * Even with a responseSchema, a model can omit fields, add extra ones, send 0 or negative
 * prices, or pad strings with spaces. These tests decode REAL JSON text with the app's own
 * [AppJson] config, then map to the domain — so they test the whole parsing path, not just
 * the mapper. Each test name says which "almost right" case it protects against.
 */
class MenuJsonMappingTest {

    private fun parse(json: String) = AppJson.decodeFromString(MenuAnalysisDto.serializer(), json).toDomain()

    @Test
    fun missingOptionalFieldsFallBackToSafeDefaults() {
        val result = parse("""{ "recommendedDishes": [ { "originalName": "Edamame" } ] }""")

        assertTrue(result.isMenu, "isMenu defaults to true")
        assertEquals("", result.restaurantOrCuisineGuess)
        assertEquals(1, result.recommendedDishes.size)
        assertNull(result.recommendedDishes.single().estimatedPriceCad)
        assertTrue(result.dishesToAvoidOrWarnings.isEmpty())
        assertNull(result.estimatedSubtotalCad)
    }

    @Test
    fun unknownFieldsFromANewerModelAreIgnored() {
        val result = parse("""{ "isMenu": true, "confidence": 0.93, "currency": "CAD", "recommendedDishes": [] }""")

        assertTrue(result.isMenu)
        assertTrue(result.recommendedDishes.isEmpty())
    }

    @Test
    fun blankDishNamesAreDroppedAndStringsTrimmed() {
        val result = parse(
            """
            { "recommendedDishes": [
                { "originalName": "   ", "cantoneseName": "鬼菜" },
                { "originalName": "  Pork Gyoza ", "cantoneseName": " 豬肉餃子 ",
                  "dietaryTags": [" 豬肉 ", "", "  "], "reason": " 啱分享 " }
              ],
              "dishesToAvoidOrWarnings": ["  ", " Tan Tan Salad 有花生 "],
              "orderingTipCantonese": "  記得講少辣  " }
            """,
        )

        val dish = result.recommendedDishes.single()
        assertEquals("Pork Gyoza", dish.originalName)
        assertEquals("豬肉餃子", dish.cantoneseName)
        assertEquals("啱分享", dish.reason)
        assertEquals(listOf("豬肉"), dish.dietaryTags)
        assertEquals(listOf("Tan Tan Salad 有花生"), result.dishesToAvoidOrWarnings)
        assertEquals("記得講少辣", result.orderingTipCantonese)
    }

    @Test
    fun zeroAndNegativePricesBecomeUnknownInsteadOfFreeFood() {
        val result = parse(
            """
            { "recommendedDishes": [
                { "originalName": "Green Tea", "estimatedPriceCad": 0 },
                { "originalName": "Mystery", "estimatedPriceCad": -5.5 },
                { "originalName": "Tonkotsu Ramen", "estimatedPriceCad": 17.5 }
              ],
              "estimatedSubtotalCad": -1 }
            """,
        )

        assertEquals(listOf(null, null, 17.5), result.recommendedDishes.map { it.estimatedPriceCad })
        assertNull(result.estimatedSubtotalCad, "a negative AI subtotal must not produce a \$0 bill")
    }

    @Test
    fun aPhotoThatIsNotAMenuIsReportedAsSuch() {
        val result = parse("""{ "isMenu": false, "orderingTipCantonese": "呢張相唔似餐牌喎" }""")

        assertFalse(result.isMenu)
        assertTrue(result.recommendedDishes.isEmpty())
    }

    @Test
    fun theAiTotalIsNeverTrustedAtTheMappingStage() {
        // The DTO has no total field on purpose; the use case computes it in Kotlin.
        val result = parse("""{ "estimatedTotalWithTaxAndTipCad": "$999", "recommendedDishes": [] }""")

        assertNull(result.estimatedTotalWithTaxAndTipCad)
    }
}
