package com.example.teasteassement.feature.profile.domain

import com.example.teasteassement.feature.profile.domain.group.GroupTasteMerger
import com.example.teasteassement.feature.profile.domain.model.BudgetLevel
import com.example.teasteassement.feature.profile.domain.model.DietaryRestriction
import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 📘 Lesson 13b — testing business rules ("nobody gets served what they avoid") with plain data. */
class GroupTasteMergerTest {

    private val me = TasteProfile(
        dietaryRestrictions = setOf(DietaryRestriction.NO_PORK),
        spicyLevel = SpicyLevel.HOT,
        budgetLevel = BudgetLevel.UPSCALE, // up to $60
        preferredCuisines = listOf("日本菜", "粵菜", "川菜"),
        dynamicTags = listOf("唔食香菜", "鍾意坐得舒服"),
    )

    private fun friend(id: Long, card: ShareableTasteProfile) = FriendProfile(id, card.nickname, card, updatedAtMillis = 0)

    private val karen = friend(
        1,
        ShareableTasteProfile(
            nickname = "Karen",
            favoriteCuisines = listOf("粵菜", "日本菜"),
            maxSpiceLevel = SpicyLevel.NONE,
            dietaryRestrictions = setOf(DietaryRestriction.SEAFOOD_ALLERGY),
            dislikes = listOf("怕腥", "唔食香菜"),
            budgetPerPersonCad = 30,
        ),
    )
    private val ming = friend(
        2,
        ShareableTasteProfile(nickname = "阿明", favoriteCuisines = listOf("日本菜", "韓國菜"), maxSpiceLevel = SpicyLevel.MEDIUM),
    )

    @Test
    fun restrictionsAndDislikesAreTheUnionOfEveryone() {
        val group = GroupTasteMerger.merge(me, listOf(karen, ming))

        assertEquals(setOf(DietaryRestriction.NO_PORK, DietaryRestriction.SEAFOOD_ALLERGY), group.dietaryRestrictions)
        assertEquals(listOf("唔食香菜", "怕腥"), group.dislikes, "duplicates removed, positive tags never shared")
    }

    @Test
    fun spiceAndBudgetFollowTheMostCautiousDiner() {
        val group = GroupTasteMerger.merge(me, listOf(karen, ming))

        assertEquals(SpicyLevel.NONE, group.maxSpiceLevel)
        assertEquals(30, group.budgetPerPersonCad, "阿明 set no limit, so Karen's \$30 wins over my \$60")
    }

    @Test
    fun sharedCuisinesAreAttributed() {
        val group = GroupTasteMerger.merge(me, listOf(karen, ming))

        assertEquals(listOf("日本菜"), group.sharedCuisines)
        assertEquals("大家都鍾意：日本菜", group.cuisineSummary)
        assertEquals("日本菜" to listOf("我", "Karen", "阿明"), group.cuisineFans.first())
    }

    @Test
    fun noOverlapSaysWhoLikesWhat() {
        val noOverlap = friend(3, ShareableTasteProfile(nickname = "Leo", favoriteCuisines = listOf("墨西哥菜")))
        val group = GroupTasteMerger.merge(me.copy(preferredCuisines = listOf("粵菜")), listOf(noOverlap))

        assertEquals("冇一款菜系係全部人都鍾意；粵菜（我）；墨西哥菜（Leo）", group.cuisineSummary)
    }

    @Test
    fun nobodySettingABudgetMeansNoLimit() {
        val group = GroupTasteMerger.merge(me.copy(budgetLevel = BudgetLevel.FINE_DINING), listOf(ming))

        assertNull(group.budgetPerPersonCad)
        assertEquals(listOf("我", "阿明"), group.dinerNicknames)
        assertEquals(2, group.dinerCount)
    }
}
