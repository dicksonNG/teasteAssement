package com.example.teasteassement.feature.chat.domain

import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.TestTime.millis
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.OpeningHoursFormatter
import com.example.teasteassement.feature.chat.domain.model.calculateDistanceKm
import com.example.teasteassement.feature.chat.domain.model.formatDistanceAndDriveTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * 📘 LESSON 10 — Testing math with tolerances, and formatting with fixed inputs
 *
 * Floating-point results are never compared with exact equality: assert a sensible range.
 * Text formatting is tested with exact strings, because that's what the user reads.
 */
class DistanceAndOpeningHoursTest {

    private val coquitlamCentre = GeoPoint(49.2795, -122.7988)
    private val waterfrontStation = GeoPoint(49.2856, -123.1115)

    @Test
    fun haversineDistanceCoquitlamToDowntownIsAbout23Km() {
        val km = calculateDistanceKm(coquitlamCentre, waterfrontStation)
        assertTrue(km in 22.0..23.5, "was $km km")
    }

    @Test
    fun distanceIsSymmetricAndZeroForTheSamePoint() {
        assertEquals(calculateDistanceKm(coquitlamCentre, waterfrontStation), calculateDistanceKm(waterfrontStation, coquitlamCentre), 1e-9)
        assertEquals(0.0, calculateDistanceKm(coquitlamCentre, coquitlamCentre), 1e-9)
    }

    @Test
    fun distanceTextUsesMetresAndWalkingUnder1Km() {
        assertEquals("2.4 km · 開車約 5 分鐘", formatDistanceAndDriveTime(2.4))
        assertEquals("850 m · 行路約 11 分鐘", formatDistanceAndDriveTime(0.85))
        assertEquals("40 m · 行路約 1 分鐘", formatDistanceAndDriveTime(0.04), "regression: was 「開車約 1 分鐘」")
        assertEquals("22.7 km · 開車約 46 分鐘", formatDistanceAndDriveTime(22.71))
    }

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int) =
        Instant.fromEpochMilliseconds(millis(year, month, day, hour, minute))

    private fun status(open: Boolean, close: Instant? = null, openAt: Instant? = null) =
        OpeningHoursFormatter.statusText(open, close, openAt, TestTime.now, TestTime.vancouver)

    @Test
    fun openingStatusTextInCantonese() {
        assertEquals("營業中 · 22:30 打烊", status(open = true, close = at(2026, 12, 14, 22, 30)))
        assertEquals("營業中", status(open = true))
        assertEquals("休息中 · 11:30 開門", status(open = false, openAt = at(2026, 12, 14, 11, 30)))
        assertEquals("休息中 · 星期二 11:30 開門", status(open = false, openAt = at(2026, 12, 15, 11, 30)))
        assertEquals("休息中", status(open = false))
    }

    @Test
    fun openStatusIsOnlyTrustedForAnHour() {
        val now = TestTime.now.toEpochMilliseconds()
        assertTrue(OpeningHoursFormatter.isFresh(now - 10 * 60_000, now))
        assertFalse(OpeningHoursFormatter.isFresh(now - 2 * 60 * 60_000, now), "2 hours old")
        assertFalse(OpeningHoursFormatter.isFresh(null, now))
    }
}
