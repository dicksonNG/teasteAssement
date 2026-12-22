package com.example.teasteassement.feature.transit.data

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.domain.model.StationProximity
import com.example.teasteassement.feature.transit.domain.model.TransitEstimate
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
    suspend fun estimate(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant?): TransitEstimate?
}

/**
 * Prefers [live] routing (within a per-session call budget) and falls back to [offline].
 * Results (including "no option") are cached in a 64-entry LRU for 15 minutes; concurrent identical
 * requests share one computation. Origin is rounded to 3 dp, destination to 4 dp, time to a 15-minute bucket.
 */
class CompositeTransitPlanner(
    private val offline: TransitPlanner,
    private val live: LiveTransitProvider? = null,
    private val clock: Clock = Clock.System,
) : TransitPlanner {

    private data class Key(val oLat: Long, val oLon: Long, val dLat: Long, val dLon: Long, val bucket: Long)
    private class Entry(val value: TransitEstimate?, val expiresAt: Instant)

    private val cacheLock = Mutex()
    private val cache = LinkedHashMap<Key, Entry>()
    private val flightLocks = mutableMapOf<Key, Mutex>()
    private var liveCalls = 0

    override suspend fun estimate(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant?): TransitEstimate? {
        val key = Key(
            oLat = scaled(origin.latitude, 1_000), oLon = scaled(origin.longitude, 1_000),
            dLat = scaled(destination.latitude, 10_000), dLon = scaled(destination.longitude, 10_000),
            bucket = arriveBy?.let { it.toEpochMilliseconds() / BUCKET_MILLIS } ?: -1L,
        )
        return try {
            val hit = cached(key) ?: flightLock(key).withLock {
                cached(key) ?: Hit(compute(origin, destination, arriveBy)).also { store(key, it.value) }
            }
            hit.value
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    override fun nearestStation(point: GeoPoint): StationProximity? = offline.nearestStation(point)

    private class Hit(val value: TransitEstimate?)

    /** Returns [Hit] when cached (value may be null), else null. */
    private suspend fun cached(key: Key): Hit? = cacheLock.withLock {
        val entry = cache.remove(key) ?: return@withLock null
        if (entry.expiresAt <= clock.now()) return@withLock null
        cache[key] = entry // refresh LRU position
        Hit(entry.value)
    }

    private suspend fun store(key: Key, value: TransitEstimate?) = cacheLock.withLock {
        cache[key] = Entry(value, clock.now() + TTL)
        while (cache.size > MAX_ENTRIES) cache.remove(cache.keys.first())
    }

    private suspend fun flightLock(key: Key): Mutex = cacheLock.withLock { flightLocks.getOrPut(key) { Mutex() } }

    private suspend fun compute(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant?): TransitEstimate? {
        val provider = live
        if (provider != null) {
            val allowed = cacheLock.withLock { if (liveCalls < SESSION_BUDGET) { liveCalls++; true } else false }
            if (allowed) {
                val result = try {
                    provider.estimate(origin, destination, arriveBy)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (result != null) return result
            }
        }
        return offline.estimate(origin, destination, arriveBy)
    }

    private fun scaled(value: Double, factor: Int): Long = round(value * factor).toLong()

    private companion object {
        const val MAX_ENTRIES = 64
        const val SESSION_BUDGET = 30
        const val BUCKET_MILLIS = 15 * 60 * 1000L
        val TTL = 15.minutes
    }
}
