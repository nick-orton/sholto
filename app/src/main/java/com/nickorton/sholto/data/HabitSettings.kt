package com.nickorton.sholto.data

import java.time.LocalDate

/**
 * Persisted preferences for daily habit tracking.
 *
 * @property enabled Whether the habit strip is shown on Home.
 * @property fileUri SAF document URI string pointing to the user's CSV file, or null if unlinked.
 * @property goalYear Calendar year for the daily goal progress bar.
 */
data class HabitSettings(
    val enabled: Boolean = true,
    val fileUri: String? = null,
    val goalYear: Int = LocalDate.now().year,
)
