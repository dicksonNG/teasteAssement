package com.example.teasteassement.feature.chat.data

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.fakes.TransitTestData
import com.example.teasteassement.feature.chat.data.remote.GeminiPromptFactory
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.transit.domain.model.StationProximity
import com.example.teasteassement.feature.transit.domain.model.TransitConstraints
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Teaching note: the system prompt is a plain string, so we assert on the sentences that matter for transit. */
class GeminiPromptTransitTest {

    private val here = GeoPoint(49.2258, -123.0039)
    private val station = StationProximity(TransitTestData.metrotown, walkMinutes = 3)

    @Test
    fun constraintLineAppearsOnlyWhenThereAreConstraints() {
        val without = GeminiPromptFactory.systemInstruction(TasteProfile())
        val with = GeminiPromptFactory.systemInstruction(TasteProfile(), transitConstraints = TransitConstraints(noTransfer = true))

        assertFalse("【交通要求】" in without)
        assertTrue("【交通要求】" in with)
    }

    @Test
    fun nearestStationIsMentionedWhenLocationIsKnown() {
        val prompt = GeminiPromptFactory.systemInstruction(TasteProfile(), userLocation = here, nearestStation = station)

        assertTrue("最近 Metrotown 站（Expo Line）" in prompt, prompt)
    }

    @Test
    fun nearestStationIsOmittedWithoutLocationOrStation() {
        val noLocation = GeminiPromptFactory.systemInstruction(TasteProfile(), userLocation = null, nearestStation = station)
        val noStation = GeminiPromptFactory.systemInstruction(TasteProfile(), userLocation = here, nearestStation = null)

        assertFalse("最近 Metrotown 站" in noLocation)
        assertFalse("最近 Metrotown 站" in noStation)
    }
}
