package com.example.teasteassement.feature.transit

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.fakes.FakeClock
import com.example.teasteassement.fakes.FakeTransitPlanner
import com.example.teasteassement.fakes.TransitTestData
import com.example.teasteassement.feature.transit.data.CompositeTransitPlanner
import com.example.teasteassement.feature.transit.data.LiveTransitProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

/**
 * Teaching note: the composite planner is a cache + single-flight wrapper. We put a counting fake underneath
 * and a hand-moved [FakeClock] on top, so TTL behaviour is tested by advancing the clock, never by waiting.
 */
class CompositeTransitPlannerTest {

    private val origin = GeoPoint(49.2258, -123.0039)
    private val destination = GeoPoint(49.2857, -123.1118)

    private val offline = FakeTransitPlanner()
    private val clock = FakeClock()
    private val planner = CompositeTransitPlanner(offline, live = null, clock = clock)

    @Test
    fun secondCallWithinTtlIsServedFromCache() = runTest {
        val first = planner.estimate(origin, destination)
        clock.advanceBy(14.minutes)
        val second = planner.estimate(origin, destination)

        assertEquals(1, offline.calls)
        assertEquals(first, second)
    }

    @Test
    fun callAfterTtlRecomputes() = runTest {
        planner.estimate(origin, destination)
        clock.advanceBy(16.minutes)
        planner.estimate(origin, destination)

        assertEquals(2, offline.calls)
    }

    @Test
    fun nearbyOriginsShareOneCacheKey() = runTest {
        planner.estimate(GeoPoint(49.2258, -123.0039), destination)
        planner.estimate(GeoPoint(49.22601, -123.00391), destination) // rounds to the same 3 dp

        assertEquals(1, offline.calls)
    }

    @Test
    fun farOriginsOrDifferentDestinationsDoNotShareAKey() = runTest {
        planner.estimate(origin, destination)
        planner.estimate(GeoPoint(49.2300, -123.0039), destination)
        planner.estimate(origin, GeoPoint(49.2860, -123.1118)) // destination is rounded to 4 dp only

        assertEquals(3, offline.calls)
    }

    @Test
    fun arrivalTimesInDifferentQuarterHoursAreSeparateEntries() = runTest {
        val t = clock.now()
        planner.estimate(origin, destination, t)
        planner.estimate(origin, destination, t)
        planner.estimate(origin, destination, t + 30.minutes)

        assertEquals(2, offline.calls)
    }

    @Test
    fun noOptionResultIsCachedToo() = runTest {
        offline.result = null

        assertNull(planner.estimate(origin, destination))
        assertNull(planner.estimate(origin, destination))

        assertEquals(1, offline.calls, "a null result must not trigger a recompute")
    }

    @Test
    fun concurrentIdenticalCallsShareOneUnderlyingCall() = runTest {
        offline.onCall = { delay(1_000) }

        val results = List(5) { async { planner.estimate(origin, destination) } }.awaitAll()

        assertEquals(1, offline.calls)
        assertEquals(5, results.count { it == TransitTestData.estimate() })
    }

    @Test
    fun liveProviderIsPreferredAndFallsBackToOfflineWhenItHasNoAnswer() = runTest {
        var liveCalls = 0
        val liveEstimate = TransitTestData.estimate(total = 12)
        val live = LiveTransitProvider { _, _, _ -> liveCalls++; if (liveCalls == 1) liveEstimate else null }
        val composite = CompositeTransitPlanner(offline, live, clock)

        assertEquals(liveEstimate, composite.estimate(origin, destination))
        assertEquals(0, offline.calls)
        assertEquals(TransitTestData.estimate(), composite.estimate(origin, GeoPoint(49.30, -123.10)))
        assertEquals(1, offline.calls)
    }

    @Test
    fun liveCallsStopAfterTheSessionBudgetOf30() = runTest {
        var liveCalls = 0
        val composite = CompositeTransitPlanner(offline, LiveTransitProvider { _, _, _ -> liveCalls++; null }, clock)

        repeat(35) { composite.estimate(origin, GeoPoint(49.20 + it * 0.01, -123.10)) }

        assertEquals(30, liveCalls)
        assertEquals(35, offline.calls)
    }
}
