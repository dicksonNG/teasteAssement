package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.feature.chat.data.remote.GeminiPromptFactory
import com.example.teasteassement.feature.profile.domain.group.GroupTasteMerger
import com.example.teasteassement.feature.profile.domain.model.DietaryRestriction
import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The merged 飯局 constraints must actually reach Gemini's system instruction. */
class GroupPromptTest {

    private val me = TasteProfile(spicyLevel = SpicyLevel.HOT, preferredCuisines = listOf("日本菜"))
    private val karen = FriendProfile(
        id = 1,
        nickname = "Karen",
        profile = ShareableTasteProfile(
            nickname = "Karen",
            favoriteCuisines = listOf("日本菜"),
            maxSpiceLevel = SpicyLevel.NONE,
            dietaryRestrictions = setOf(DietaryRestriction.SEAFOOD_ALLERGY),
            dislikes = listOf("怕腥"),
            budgetPerPersonCad = 25,
        ),
        updatedAtMillis = 0,
    )

    @Test
    fun groupModeAddsTheMergedTableToThePrompt() {
        val prompt = GeminiPromptFactory.systemInstruction(me, group = GroupTasteMerger.merge(me, listOf(karen)))

        assertTrue("【今次飯局：2 位一齊食（我、Karen）】" in prompt)
        assertTrue("海鮮敏感" in prompt)
        assertTrue("怕腥" in prompt)
        assertTrue("辣度上限（以最怕辣嗰位為準）：完全唔食得辣" in prompt)
        assertTrue("每位 CAD \$25 以內" in prompt)
        assertTrue("大家都鍾意：日本菜" in prompt)
    }

    @Test
    fun soloChatHasNoGroupSection() {
        assertFalse("今次飯局" in GeminiPromptFactory.systemInstruction(me))
    }
}
