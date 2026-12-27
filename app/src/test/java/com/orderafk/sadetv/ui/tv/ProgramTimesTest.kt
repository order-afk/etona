package com.orderafk.sadetv.ui.tv

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgramTimesTest {
    private val istanbul = ZoneId.of("Europe/Istanbul")
    private fun at(text: String) = Instant.parse(text).toEpochMilli()

    @Test
    fun time_usesTheZoneAndTwentyFourHours() {
        assertEquals("20.00", programTime(at("2026-12-27T17:00:00Z"), istanbul))
        assertEquals("00.40", programTime(at("2026-12-27T21:40:00Z"), istanbul))
        assertEquals("20:00", programTime(at("2026-12-27T17:00:00Z"), istanbul, turkish = false))
    }

    @Test
    fun fraction_staysBetweenZeroAndOne() {
        assertEquals(0.4f, programFraction(start = 0, stop = 100, now = 40))
        assertEquals(0f, programFraction(start = 50, stop = 100, now = 10))
        assertEquals(1f, programFraction(start = 0, stop = 100, now = 500))
        assertEquals(0f, programFraction(start = 100, stop = 100, now = 100))
        assertEquals(0f, programFraction(start = 100, stop = 50, now = 70))
    }
}
