package com.example.teasteassement.fakes

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.time.Clock
import kotlin.time.Instant

/** 📘 Never use the real clock in tests: freeze "now" so results are the same every run. */
object TestTime {
    val vancouver: TimeZone = TimeZone.of("America/Vancouver")

    /** Monday 14 Dec 2026, 10:00 in Vancouver. */
    val now: Instant = LocalDateTime(2026, 12, 14, 10, 0).toInstant(vancouver)

    val clock: Clock = object : Clock {
        override fun now(): Instant = this@TestTime.now
    }

    fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime(year, month, day, hour, minute).toInstant(vancouver).toEpochMilliseconds()
}
