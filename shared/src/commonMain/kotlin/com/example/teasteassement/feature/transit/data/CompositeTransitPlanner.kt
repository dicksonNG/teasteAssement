package com.example.teasteassement.feature.transit.data

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.domain.model.StationProximity
import com.example.teasteassement.feature.transit.domain.model.TransitOption
import com.example.teasteassement.feature.transit.domain.repository.TransitPlanner
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.round
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** A future online routing source (no implementation in M1). */
fun interface LiveTransitProvider {
    suspend fun plan(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant?): TransitOption?
}

/**
 * Prefers [live] routing (within a per-session call budget) and falls back to [offline].
 * Every result (ride, walk-only or unavailable) is cached in a 64-entry LRU for 15 minutes; concurrent identical
 * requests share one computation. Origin is rounded to 3 dp, destination to 4 dp, time to a 15-minute bucket.
 */
class CompositeTransitPlanner(
    private val offline: TransitPlanner,
    private val live: LiveTransitProvider? = null,
    private val clock: Clock = Clock.System,
) : TransitPlanner {

    private data class Key(val oLat: Long, val oLon: Long, val dLat: Long, val dLon: Long, val bucket: Long)
    private class Entry(val value: TransitOption, val expiresAt: Instant)

    private val cacheLock = Mutex()
    private val cache = LinkedHashMap<Key, Entry>()
    private val flightLocks = mutableMapOf<Key, Mutex>()
    private var liveCalls = 0

    override suspend fun plan(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant?): TransitOption {
        val key = Key(
            oLat = scaled(origin.latitude, 1_000), oLon = scaled(origin.longitude, 1_000),
            dLat = scaled(destination.latitude, 10_000), dLon = scaled(destination.longitude, 10_000),
            bucket = arriveBy?.let { it.toEpochMilliseconds() / BUCKET_MILLIS } ?: -1L,
        )
        return try {
            cached(key) ?: flightLock(key).withLock {
                cached(key) ?: compute(origin, destination, arriveBy).also { store(key, it) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NO_ROUTE
        }
    }

    override fun nearestStation(point: GeoPoint): StationProximity? = offline.nearestStation(point)

    /** Returns the cached option, or null when absent or expired. */
    private suspend fun cached(key: Key): TransitOption? = cacheLock.withLock {
        val entry = cache.remove(key) ?: return@withLock null
        if (entry.expiresAt <= clock.now()) return@withLock null
        cache[key] = entry // refresh LRU position
        entry.value
    }

    private suspend fun store(key: Key, value: TransitOption) = cacheLock.withLock {
        cache[key] = Entry(value, clock.now() + TTL)
        while (cache.size > MAX_ENTRIES) cache.remove(cache.keys.first())
    }

    private suspend fun flightLock(key: Key): Mutex = cacheLock.withLock { flightLocks.getOrPut(key) { Mutex() } }

    private suspend fun compute(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant?): TransitOption {
        val provider = live
        if (provider != null) {
            val allowed = cacheLock.withLock { if (liveCalls < SESSION_BUDGET) { liveCalls++; true } else false }
            if (allowed) {
                val result = try {
                    provider.plan(origin, destination, arriveBy)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (result != null) return result
            }
        }
        return offline.plan(origin, destination, arriveBy)
    }

    private fun scaled(value: Double, factor: Int): Long = round(value * factor).toLong()

    private companion object {
        val NO_ROUTE = TransitOption.Unavailable(TransitOption.Unavailable.Reason.NO_ROUTE)
        const val MAX_ENTRIES = 64
        const val SESSION_BUDGET = 30
        const val BUCKET_MILLIS = 15 * 60 * 1000L
        val TTL = 15.minutes
    }
}
