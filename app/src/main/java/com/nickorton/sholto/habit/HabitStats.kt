package com.nickorton.sholto.habit

import java.time.LocalDate
import java.time.Year

/**
 * Summary statistics for the active habit.
 *
 * @property currentStreak Consecutive completed days ending today (or yesterday if today isn't marked yet).
 * @property longestStreak Longest consecutive run across all recorded dates up to today.
 * @property yearDone Total completed days in [goalYear].
 * @property yearDays Number of days in [goalYear] (365, or 366 for leap years).
 */
data class HabitStats(
    val currentStreak: Int,
    val longestStreak: Int,
    val yearDone: Int,
    val yearDays: Int,
    val goalYear: Int,
) {
    val yearProgress: Float
        get() = if (yearDays <= 0) 0f else (yearDone.toFloat() / yearDays).coerceIn(0f, 1f)

    val yearPercent: Double
        get() = if (yearDays <= 0) 0.0 else (yearDone.toDouble() / yearDays * 100.0).coerceIn(0.0, 100.0)
}

/** Pure streak and goal-progress calculator for a set of completed dates. */
fun computeHabitStats(
    doneDates: Set<LocalDate>,
    today: LocalDate,
    goalYear: Int = today.year,
): HabitStats {
    val validDates = doneDates.filter { !it.isAfter(today) }.toSet()

    // Count back from today if done; otherwise start from yesterday so the
    // streak doesn't appear broken before today's session.
    var cursor = if (today in validDates) today else today.minusDays(1)
    var currentStreak = 0
    while (cursor in validDates) {
        currentStreak++
        cursor = cursor.minusDays(1)
    }

    var longestStreak = 0
    var run = 0
    var previous: LocalDate? = null
    for (date in validDates.sorted()) {
        run = if (previous != null && date == previous.plusDays(1)) run + 1 else 1
        if (run > longestStreak) longestStreak = run
        previous = date
    }

    val yearDone = doneDates.count { it.year == goalYear }
    val yearDays = Year.of(goalYear).length()
    return HabitStats(
        currentStreak = currentStreak,
        longestStreak = longestStreak,
        yearDone = yearDone,
        yearDays = yearDays,
        goalYear = goalYear,
    )
}
