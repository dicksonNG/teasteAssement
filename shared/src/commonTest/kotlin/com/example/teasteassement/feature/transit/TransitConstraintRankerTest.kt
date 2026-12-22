package com.example.teasteassement.feature.transit

import com.example.teasteassement.fakes.TransitTestData.hint
import com.example.teasteassement.feature.chat.domain.model.HintMode
import com.example.teasteassement.feature.chat.domain.model.TransitHint
import com.example.teasteassement.feature.transit.domain.TransitConstraintRanker
import com.example.teasteassement.feature.transit.domain.model.TransitConstraints
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Teaching note: ranking must be stable (ties keep Gemini's order) and must never drop a result, only reorder.
 * We rank plain (name, hint) pairs so the test needs no restaurant fixtures.
 */
class TransitConstraintRankerTest {

    private data class Item(val name: String, val hint: TransitHint?)

    private val noTransfer = TransitConstraints(noTransfer = true)

    private fun rank(items: List<Item>, constraints: TransitConstraints) =
        TransitConstraintRanker.rank(items, { it.hint }, constraints).map { it.name }

    @Test
    fun satisfiedThenUnknownThenNotSatisfied() {
        val items = listOf(
            Item("transfer", hint(transfers = 1)),
            Item("unknown", null),
            Item("direct", hint(transfers = 0)),
        )

        assertEquals(listOf("direct", "unknown", "transfer"), rank(items, noTransfer))
    }

    @Test
    fun orderIsStableWithinEachGroup() {
        val items = listOf(
            Item("t1", hint(transfers = 1)), Item("d1", hint()), Item("t2", hint(transfers = 2)),
            Item("d2", hint()), Item("u1", null), Item("u2", null),
        )

        assertEquals(listOf("d1", "d2", "u1", "u2", "t1", "t2"), rank(items, noTransfer))
    }

    @Test
    fun neverDropsItems() {
        val items = List(6) { Item("i$it", if (it % 2 == 0) hint(transfers = 1) else null) }

        assertEquals(items.map { it.name }.sorted(), rank(items, noTransfer).sorted())
    }

    @Test
    fun emptyConstraintsKeepTheOriginalOrder() {
        val items = listOf(Item("b", hint(transfers = 1)), Item("a", hint()), Item("c", null))

        assertEquals(listOf("b", "a", "c"), rank(items, TransitConstraints()))
    }

    @Test
    fun meetsChecksEveryRequestedConstraint() {
        assertNull(TransitConstraintRanker.meets(null, noTransfer), "no hint = unknown")
        assertEquals(true, TransitConstraintRanker.meets(hint(), noTransfer))
        assertEquals(false, TransitConstraintRanker.meets(hint(transfers = 1), noTransfer))
        assertEquals(false, TransitConstraintRanker.meets(hint(stationText = null), TransitConstraints(nearSkyTrain = true)))
        assertEquals(true, TransitConstraintRanker.meets(hint(total = 30), TransitConstraints(maxMinutes = 30)))
        assertEquals(false, TransitConstraintRanker.meets(hint(total = 31), TransitConstraints(maxMinutes = 30)))
        assertTrue(TransitConstraintRanker.meets(hint(), TransitConstraints()) == true)
    }

    @Test
    fun stationOnlyHintsAreUnknownForMaxMinutesAndRankAfterSatisfiedOnes() {
        // REGRESSION (M1.1 2a): a station-only hint's totalMinutes is the walk to the station, not the trip, so
        // "within 30 min" must not treat it as 5 minutes.
        val stationOnly = hint(total = 5).copy(mode = HintMode.STATION_ONLY)
        val within30 = TransitConstraints(maxMinutes = 30)

        assertNull(TransitConstraintRanker.meets(stationOnly, within30))
        val items = listOf(
            Item("slow", hint(total = 50)),
            Item("stationOnly", stationOnly),
            Item("fast", hint(total = 20)),
        )
        assertEquals(listOf("fast", "stationOnly", "slow"), rank(items, within30))
    }

    @Test
    fun stationOnlyHintStillCountsForOtherConstraints() {
        val stationOnly = hint(total = 5, transfers = 0).copy(mode = HintMode.STATION_ONLY)

        assertEquals(true, TransitConstraintRanker.meets(stationOnly, TransitConstraints(nearSkyTrain = true)))
        assertEquals(true, TransitConstraintRanker.meets(stationOnly, TransitConstraints(noTransfer = true)))
    }
}
