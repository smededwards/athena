package io.cerebrum.lucian

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DailyHealthTest {
    @Test fun endsPaginationForEmptyOrMissingTokens() {
        assertNull(nextHealthPageToken("previous", ""))
        assertNull(nextHealthPageToken("previous", null))
        assertEquals("next", nextHealthPageToken("previous", "next"))
        assertThrows(IllegalStateException::class.java) { nextHealthPageToken("same", "same") }
    }

    @Test fun clipsAndMergesOverlappingSessions() {
        val start = Instant.parse("2026-01-02T00:00:00Z")
        val end = start.plusSeconds(3600)
        val intervals = listOf(
            start.minusSeconds(600) to start.plusSeconds(1800),
            start.plusSeconds(1200) to start.plusSeconds(2400),
            start.plusSeconds(3000) to end.plusSeconds(600),
        )
        assertEquals(SleepCoverage(3000, true), sleepCoverage(intervals, start, end))
        assertEquals(SleepCoverage(0, false), sleepCoverage(emptyList(), start, end))
    }

    @Test fun respectsDaylightSavingDayBoundaries() {
        val zone = ZoneId.of("Europe/London")
        val date = LocalDate.of(2026, 3, 29)
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        assertEquals(SleepCoverage(23 * 3600L, false), sleepCoverage(listOf(start to end), start, end))
    }
}
