package io.cerebrum.lucian

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowUpsTest {
    private val day = LocalDate.of(2026, 12, 27)

    @Test fun alternateCalendarDaysAndDeduplication() {
        assertFalse(suggestionDay(day.minusDays(1)))
        assertTrue(suggestionDay(day))
        assertFalse(suggestionDay(day.plusDays(1)))
        assertTrue(suggestionDay(day.plusDays(2)))
        assertFalse(shouldCheck(day, true, day.toString()))
        assertFalse(shouldCheck(day, false, null))
        assertTrue(shouldCheck(day, true, null))
    }

    @Test fun schedulesAtLocalTenAcrossDaylightSaving() {
        val zone = ZoneId.of("Europe/London")
        val now = LocalDate.of(2026, 3, 28).atTime(11, 0).atZone(zone)
        val next = nextFollowUpTime(now)
        assertEquals(LocalDate.of(2026, 3, 29), next.toLocalDate())
        assertEquals(10, next.hour)
        assertEquals(22 * 3600L, java.time.Duration.between(now, next).seconds)
    }

    @Test fun selectsConfirmedGapsAndAvoidsRepeatsAndOutstanding() {
        val a = CheckInPerson("A", day.minusDays(30), 10, "")
        val b = CheckInPerson("B", day.minusDays(20), 5, "")
        val unknown = CheckInPerson("C", null, null, "")
        assertEquals(a, selectPerson(listOf(a, b, unknown), day, null))
        assertEquals(b, selectPerson(listOf(a, b), day, "A"))
        assertEquals(b, selectPerson(listOf(a, b), day, null, setOf("A")))
        assertEquals(unknown, selectPerson(listOf(unknown), day, null))
        assertNull(selectPerson(emptyList(), day, null))
        assertNull(selectPerson(listOf(a), day, null, setOf("A")))
    }

    @Test fun prioritisesOverdueIntervalsThenPriority() {
        val high = CheckInPerson("A", null, null, "", "High")
        val low = CheckInPerson("B", null, null, "", "Low")
        val overdue = CheckInPerson("C", day.minusDays(15), 14, "", "Low")
        val dueToday = CheckInPerson("D", day.minusDays(14), 14, "", "Medium")
        assertEquals(high, selectPerson(listOf(low, high, dueToday), day, null))
        assertEquals(overdue, selectPerson(listOf(high, overdue, dueToday), day, null))
        assertEquals(high, selectPerson(listOf(high, overdue), day, "C"))
    }

    @Test fun rejectsStaleSourcesAndUnknownDates() {
        val now = Instant.parse("2026-12-27T10:00:00Z")
        assertTrue(freshSource(now.minusSeconds(60), now))
        assertFalse(freshSource(now.minusSeconds(3601), now))
        assertFalse(freshSource(now.plusSeconds(1), now))
        assertNull(contactDate(""))
        assertNull(contactDate("31/02/2026"))
        assertEquals(day, contactDate("27/12/2026"))
        assertEquals(day, contactDate("2026-12-27"))
    }
}
