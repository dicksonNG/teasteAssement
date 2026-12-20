package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.feature.chat.data.remote.GeminiPromptFactory
import com.example.teasteassement.feature.chat.data.remote.GeminiResponseSchema
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Regression: the off-topic scope only listed food/restaurants/bookings, so Gemini could flag
 * follow-ups like 「第二間有冇泊車位？」 or 「多謝！」 as off-topic — and an off-topic verdict
 * deletes the user's question from the chat. These rules must stay in the prompt and schema.
 */
class OffTopicScopePromptTest {

    private val prompt = GeminiPromptFactory.systemInstruction(TasteProfile())

    @Test
    fun followUpsAboutRecommendedRestaurantsAreOnTopic() {
        assertTrue("泊車" in prompt, "parking follow-ups")
        assertTrue("交通" in prompt, "transit / directions follow-ups")
        assertTrue("營業時間" in prompt, "opening-hours follow-ups")
        assertTrue("之前對話" in prompt, "anything referring to earlier turns")
    }

    @Test
    fun greetingsAndThanksAreOnTopic() {
        assertTrue("多謝" in prompt)
        assertTrue("打招呼" in prompt)
    }

    @Test
    fun whenUnsureTheModelMustNotFlagOffTopic() {
        assertTrue("唔肯定嘅時候一律當係相關" in prompt)

        val description = GeminiResponseSchema.assistantReply.jsonObject["properties"]!!
            .jsonObject["isOffTopic"]!!.jsonObject["description"]!!.jsonPrimitive.content
        assertTrue("When unsure: false" in description)
        assertTrue("parking" in description)
    }
}
