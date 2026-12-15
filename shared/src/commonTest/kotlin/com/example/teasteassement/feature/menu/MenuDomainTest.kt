package com.example.teasteassement.feature.menu

import com.example.teasteassement.feature.menu.domain.model.BillEstimate
import com.example.teasteassement.feature.menu.domain.model.MenuAnalysisError
import com.example.teasteassement.feature.menu.domain.model.MenuAnalysisResult
import com.example.teasteassement.feature.menu.domain.model.RecommendedDish
import com.example.teasteassement.feature.menu.domain.model.formatCad
import com.example.teasteassement.feature.menu.domain.model.toOrderListText
import com.example.teasteassement.feature.menu.domain.repository.MenuAnalysisRepository
import com.example.teasteassement.feature.menu.domain.usecase.AnalyzeMenuImageUseCase
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 📘 LESSON 11 — Don't trust an LLM with arithmetic
 *
 * The AI reads prices off the photo; Kotlin adds them up. These tests pin down the money
 * maths (rounded to cents) so a refactor can never make the bill silently wrong.
 */
class MenuDomainTest {

    private fun dish(name: String, price: Double?) =
        RecommendedDish(originalName = name, cantoneseName = "$name 中文", estimatedPriceCad = price, reason = "好食", dietaryTags = emptyList())

    @Test
    fun billAddsGstAndBothTipsOnThePreTaxSubtotal() {
        val bill = BillEstimate.fromSubtotal(61.0)

        assertEquals(61.0, bill.subtotalCad)
        assertEquals(3.05, bill.gstCad)        // 5%
        assertEquals(9.15, bill.tipLowCad)     // 15% of subtotal
        assertEquals(10.98, bill.tipHighCad)   // 18% of subtotal
        assertEquals(73.20, bill.totalLowCad)
        assertEquals(75.03, bill.totalHighCad)
        assertEquals("\$73.20 – \$75.03（已計 5% GST + 15–18% 小費）", bill.summary)
    }

    @Test
    fun moneyIsFormattedWithTwoDecimals() {
        assertEquals("\$7.50", formatCad(7.5))
        assertEquals("\$12.00", formatCad(12.0))
        assertEquals("\$0.99", formatCad(0.989))
    }

    @Test
    fun onlyPricedDishesCount() {
        val bill = BillEstimate.forDishes(listOf(dish("A", 18.5), dish("B", null), dish("C", 12.0)))
        assertEquals(30.5, bill!!.subtotalCad)
        assertNull(BillEstimate.forDishes(listOf(dish("A", null))), "no prices → no bill")
    }

    private class FakeMenuRepository(private val result: Result<MenuAnalysisResult>) : MenuAnalysisRepository {
        var calls = 0
        var lastPartySize = 0
        override suspend fun analyzeMenu(
            imageJpeg: ByteArray, diningPartySize: Int, extraPrompt: String?, tasteProfile: TasteProfile, restaurantName: String?,
        ): Result<MenuAnalysisResult> {
            calls++
            lastPartySize = diningPartySize
            return result
        }
    }

    private val aiResult = MenuAnalysisResult(
        restaurantOrCuisineGuess = "日式拉麵店",
        recommendedDishes = listOf(dish("Tonkotsu Ramen", 18.0), dish("Karaage", 9.5)),
        dishesToAvoidOrWarnings = listOf("擔擔麵有花生"),
        estimatedSubtotalCad = 999.0, // the AI's own (wrong) maths must be ignored
        estimatedTotalWithTaxAndTipCad = "about a million",
        orderingTipCantonese = "拉麵可以叫硬身啲",
    )

    @Test
    fun useCaseReplacesTheAiTotalWithRealArithmetic() = runTest {
        val result = AnalyzeMenuImageUseCase(FakeMenuRepository(Result.success(aiResult)))(byteArrayOf(1), 2, null, TasteProfile()).getOrThrow()

        assertEquals(27.5, result.estimatedSubtotalCad)
        assertEquals(BillEstimate.fromSubtotal(27.5).summary, result.estimatedTotalWithTaxAndTipCad)
    }

    @Test
    fun aiSubtotalIsOnlyAFallbackWhenNoDishHasAPrice() = runTest {
        val noPrices = aiResult.copy(recommendedDishes = listOf(dish("Omakase", null)), estimatedSubtotalCad = 80.0)
        val result = AnalyzeMenuImageUseCase(FakeMenuRepository(Result.success(noPrices)))(byteArrayOf(1), 2, null, TasteProfile()).getOrThrow()

        assertEquals(80.0, result.estimatedSubtotalCad)
    }

    @Test
    fun emptyImageNeverReachesTheAi() = runTest {
        val repository = FakeMenuRepository(Result.success(aiResult))

        val result = AnalyzeMenuImageUseCase(repository)(ByteArray(0), 2, null, TasteProfile())

        assertIs<MenuAnalysisError.InvalidImage>(result.exceptionOrNull())
        assertEquals(0, repository.calls)
    }

    @Test
    fun partySizeIsClamped() = runTest {
        val repository = FakeMenuRepository(Result.success(aiResult))
        AnalyzeMenuImageUseCase(repository)(byteArrayOf(1), 99, null, TasteProfile())
        assertEquals(20, repository.lastPartySize)
    }

    @Test
    fun orderListPutsMenuNamesFirstForTheServer() {
        val result = aiResult.copy(bill = BillEstimate.fromSubtotal(27.5))

        val text = result.toOrderListText(partySize = 2)

        assertTrue(text.startsWith("點菜清單 Order list（2 位 / party of 2）"), text)
        assertTrue("1. Tonkotsu Ramen（Tonkotsu Ramen 中文） – \$18.00" in text, text)
        assertTrue("2. Karaage（Karaage 中文） – \$9.50" in text, text)
        assertTrue("小計 Subtotal: \$27.50" in text, text)
    }
}
