package com.nickorton.sholto.habit

import java.time.LocalDate

/**
 * In-memory view of a habit CSV file.
 *
 * Edits operate on a single [habit] slug while preserving rows for every other
 * habit and any [extraColumns] added externally.
 */
data class HabitLog(
    val entries: List<HabitEntry> = emptyList(),
    val extraColumns: List<String> = emptyList(),
) {
    /** Returns the entry for [date] and [habit], or null if no row exists. */
    fun entryFor(
        date: LocalDate,
        habit: String = DEFAULT_HABIT_SLUG,
    ): HabitEntry? = entries.firstOrNull { it.date == date && it.habit == habit }

    /** Whether [date] is marked done for [habit]. Absent rows count as not done. */
    fun isDone(
        date: LocalDate,
        habit: String = DEFAULT_HABIT_SLUG,
    ): Boolean = entryFor(date, habit)?.done == true

    /** All dates marked done for [habit]. */
    fun doneDates(habit: String = DEFAULT_HABIT_SLUG): Set<LocalDate> =
        entries
            .asSequence()
            .filter { it.habit == habit && it.done }
            .mapTo(mutableSetOf()) { it.date }

    /**
     * Returns an updated [HabitLog] with ([date], [habit]) set to [done] and [note].
     *
     * When [done] is false and [note] is blank, the row is removed to keep the
     * CSV compact. Existing [HabitEntry.extras] on that row are preserved.
     */
    fun withEntry(
        date: LocalDate,
        done: Boolean,
        note: String,
        habit: String = DEFAULT_HABIT_SLUG,
    ): HabitLog {
        val cleanNote = note.trim()
        val existing = entryFor(date, habit)
        val remaining = entries.filterNot { it.date == date && it.habit == habit }
        val updated =
            if (!done && cleanNote.isEmpty()) {
                remaining
            } else {
                remaining +
                    HabitEntry(
                        date = date,
                        habit = habit,
                        done = done,
                        note = cleanNote,
                        extras = existing?.extras.orEmpty(),
                    )
            }
        return copy(entries = updated.sortedWith(compareBy({ it.date }, { it.habit })))
    }

    /** Entries sorted chronologically by date, then alphabetically by habit slug. */
    fun sortedEntries(): List<HabitEntry> = entries.sortedWith(compareBy({ it.date }, { it.habit }))
}
