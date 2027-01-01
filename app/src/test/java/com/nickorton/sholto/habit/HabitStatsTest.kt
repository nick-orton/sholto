package com.nickorton.sholto.habit

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HabitStatsTest {
    @Test
    fun `empty set yields zero stats`() {
        val stats = computeHabitStats(emptySet(), today = LocalDate.of(2027, 1, 14), goalYear = 2027)
        assertEquals(0, stats.currentStreak)
        assertEquals(0, stats.longestStreak)
        assertEquals(0, stats.yearDone)
        assertEquals(365, stats.yearDays)
        assertEquals(0f, stats.yearProgress, 0.0001f)
    }

    @Test
    fun `current streak counts back from yesterday when today is unmarked`() {
        val dates =
            setOf(
                LocalDate.of(2027, 1, 11),
                LocalDate.of(2027, 1, 12),
                LocalDate.of(2027, 1, 13),
            )
        val stats = computeHabitStats(dates, today = LocalDate.of(2027, 1, 14), goalYear = 2027)
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
        assertEquals(3, stats.yearDone)
    }

    @Test
    fun `editing a past day reconnects streak`() {
        val broken =
            setOf(
                LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 1, 2),
                LocalDate.of(2027, 1, 4),
                LocalDate.of(2027, 1, 5),
            )
        val before = computeHabitStats(broken, today = LocalDate.of(2027, 1, 5), goalYear = 2027)
        assertEquals(2, before.currentStreak)
        assertEquals(2, before.longestStreak)

        val fixed = broken + LocalDate.of(2027, 1, 3)
        val after = computeHabitStats(fixed, today = LocalDate.of(2027, 1, 5), goalYear = 2027)
        assertEquals(5, after.currentStreak)
        assertEquals(5, after.longestStreak)
        assertEquals(5, after.yearDone)
    }

    @Test
    fun `streak crosses year boundary and leap year has 366 days`() {
        val dates =
            setOf(
                LocalDate.of(2027, 12, 30),
                LocalDate.of(2027, 12, 31),
                LocalDate.of(2028, 1, 1),
                LocalDate.of(2028, 1, 2),
            )
        val stats = computeHabitStats(dates, today = LocalDate.of(2028, 1, 2), goalYear = 2028)
        assertEquals(4, stats.currentStreak)
        assertEquals(4, stats.longestStreak)
        assertEquals(2, stats.yearDone)
        assertEquals(366, stats.yearDays)
    }
}
