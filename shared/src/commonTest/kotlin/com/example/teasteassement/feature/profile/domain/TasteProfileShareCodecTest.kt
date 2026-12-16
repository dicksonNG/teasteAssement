package com.example.teasteassement.feature.profile.domain

import com.example.teasteassement.feature.profile.domain.model.BudgetLevel
import com.example.teasteassement.feature.profile.domain.model.DietaryRestriction
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.profile.domain.share.TasteProfileShareCodec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 📘 Lesson 13 — Round-trip and "hostile input" tests for a codec.
 *
 * A codec has two promises: decode(encode(x)) == x, and decode(anything else) never crashes.
 * Links come from other people, so the second promise matters as much as the first.
 */
class TasteProfileShareCodecTest {

    private val karen = ShareableTasteProfile(
        nickname = "Karen 🍜",
        favoriteCuisines = listOf("粵菜", "日本菜"),
        maxSpiceLevel = SpicyLevel.NONE,
        dietaryRestrictions = setOf(DietaryRestriction.SEAFOOD_ALLERGY, DietaryRestriction.NO_BEEF),
        dislikes = listOf("唔食香菜"),
        budgetPerPersonCad = 30,
    )

    @Test
    fun roundTripKeepsEveryField() {
        assertEquals(karen, TasteProfileShareCodec.decode(TasteProfileShareCodec.encode(karen)))
    }

    @Test
    fun linksAreUrlSafeAndDeterministic() {
        val link = TasteProfileShareCodec.toLink(karen)
        val reordered = karen.copy(dietaryRestrictions = linkedSetOf(DietaryRestriction.NO_BEEF, DietaryRestriction.SEAFOOD_ALLERGY))

        assertTrue(link.startsWith("vancitydine://profile?p="))
        assertTrue(link.removePrefix(TasteProfileShareCodec.LINK_PREFIX).all { it.isLetterOrDigit() || it == '-' || it == '_' })
        assertEquals(link, TasteProfileShareCodec.toLink(reordered), "set order must not change the link")
    }

    @Test
    fun extractsTheCardFromAWholeChatMessage() {
        val message = "🍜 Karen 嘅食物口味卡\n🌶️ 食辣：唔辣\n\n撳呢條 link：${TasteProfileShareCodec.toLink(karen)} 😋"

        assertEquals(karen, TasteProfileShareCodec.extract(message))
    }

    @Test
    fun extractsABareToken() {
        assertEquals(karen, TasteProfileShareCodec.extract("  ${TasteProfileShareCodec.encode(karen)}\n"))
    }

    @Test
    fun noBudgetLimitSurvivesTheRoundTrip() {
        val noLimit = karen.copy(budgetPerPersonCad = null)
        assertNull(TasteProfileShareCodec.decode(TasteProfileShareCodec.encode(noLimit))!!.budgetPerPersonCad)
    }

    @Test
    fun garbageNeverCrashesAndDecodesToNull() {
        val inputs = listOf("", "hello", "vancitydine://profile?p=", "vancitydine://profile?p=!!!!", "a".repeat(10_000), "🍜🍜🍜🍜🍜🍜🍜🍜")
        inputs.forEach { assertNull(TasteProfileShareCodec.extract(it), "input: ${it.take(30)}") }
    }

    @OptIn(ExperimentalEncodingApi::class)
    @Test
    fun malformedPayloadsAreRejected() {
        fun token(payload: String) = Base64.UrlSafe.encode(payload.encodeToByteArray()).trimEnd('=')
        val rs = '\u001E'
        assertNull(TasteProfileShareCodec.decode(token("v9${rs}Karen${rs}${rs}NONE${rs}${rs}${rs}")), "unknown version")
        assertNull(TasteProfileShareCodec.decode(token("v1${rs}${rs}${rs}NONE${rs}${rs}${rs}")), "blank nickname")
        assertNull(TasteProfileShareCodec.decode(token("v1${rs}Karen${rs}${rs}LAVA${rs}${rs}${rs}")), "unknown spice")
        assertNull(TasteProfileShareCodec.decode(token("v1${rs}Karen${rs}${rs}NONE${rs}${rs}${rs}-5")), "negative budget")
    }

    @OptIn(ExperimentalEncodingApi::class)
    @Test
    fun unknownDietsFromANewerAppAreIgnored() {
        val payload = "v1\u001EKaren\u001E\u001ENONE\u001EVEGAN\u001FKETO_2030\u001E\u001E\u001Eextra-field"
        val decoded = TasteProfileShareCodec.decode(Base64.UrlSafe.encode(payload.encodeToByteArray()).trimEnd('='))

        assertEquals(setOf(DietaryRestriction.VEGAN), decoded?.dietaryRestrictions)
    }

    @Test
    fun separatorCharactersInUserTextCannotCorruptTheCard() {
        val sneaky = karen.copy(nickname = "Ka\u001Eren", dislikes = listOf("a\u001Fb"))
        val decoded = TasteProfileShareCodec.decode(TasteProfileShareCodec.encode(sneaky))!!

        assertEquals("Karen", decoded.nickname)
        assertEquals(listOf("ab"), decoded.dislikes)
    }

    @Test
    fun myCardSharesOnlyDislikeTagsAndTheBudgetCap() {
        val me = TasteProfile(
            spicyLevel = SpicyLevel.HOT,
            budgetLevel = BudgetLevel.MODERATE,
            dynamicTags = listOf("唔食香菜", "鍾意坐得舒服", "怕腥"),
        )

        val card = ShareableTasteProfile.from(me, nickname = "阿明")

        assertEquals(listOf("唔食香菜", "怕腥"), card.dislikes)
        assertEquals(30, card.budgetPerPersonCad)
        assertEquals(SpicyLevel.HOT, card.maxSpiceLevel)
    }
}
