package com.nickorton.sholto.habit

import java.time.LocalDate

/** Default habit slug tracked by the UI today; rows with other slugs are preserved untouched. */
const val DEFAULT_HABIT_SLUG = "shadow-boxing"

/** Default filename suggested when creating a new habit log through the SAF picker. */
const val DEFAULT_HABIT_FILENAME = "sholto-habits.csv"

/**
 * One row of the habit CSV, keyed by ([date], [habit]).
 *
 * @property extras Values for any columns beyond `date`, `habit`, `done`, `note`
 *   so edits made by scripts or agents are preserved when saving.
 */
data class HabitEntry(
    val date: LocalDate,
    val habit: String,
    val done: Boolean,
    val note: String = "",
    val extras: Map<String, String> = emptyMap(),
)
