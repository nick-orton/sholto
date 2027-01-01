package com.nickorton.sholto.ui.habit

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nickorton.sholto.data.HabitRepository
import com.nickorton.sholto.data.HabitSettings
import com.nickorton.sholto.data.HabitStorageState
import com.nickorton.sholto.data.SettingsRepository
import com.nickorton.sholto.habit.DEFAULT_HABIT_SLUG
import com.nickorton.sholto.habit.HabitEntry
import com.nickorton.sholto.habit.HabitLog
import com.nickorton.sholto.habit.HabitStats
import com.nickorton.sholto.habit.computeHabitStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Combined state for the Home habit strip and the Habit calendar screen. */
data class HabitUiState(
    val settings: HabitSettings = HabitSettings(),
    val storage: HabitStorageState = HabitStorageState.Unlinked,
    val today: LocalDate = LocalDate.now(),
) {
    val log: HabitLog
        get() = (storage as? HabitStorageState.Loaded)?.log ?: HabitLog()

    val isLinked: Boolean
        get() = storage !is HabitStorageState.Unlinked

    val todayDone: Boolean
        get() = log.isDone(today, DEFAULT_HABIT_SLUG)

    val stats: HabitStats
        get() = computeHabitStats(log.doneDates(DEFAULT_HABIT_SLUG), today = today, goalYear = settings.goalYear)

    val linkedFileName: String?
        get() =
            when (storage) {
                is HabitStorageState.Loaded -> storage.fileName
                is HabitStorageState.Error -> storage.fileName
                HabitStorageState.Unlinked -> null
            }

    val linkedFileUri: Uri?
        get() =
            when (storage) {
                is HabitStorageState.Loaded -> storage.fileUri
                is HabitStorageState.Error -> storage.fileUri
                HabitStorageState.Unlinked -> null
            }

    fun entryFor(date: LocalDate): HabitEntry? = log.entryFor(date, DEFAULT_HABIT_SLUG)
}

/** Coordinates [HabitRepository] and [SettingsRepository] for habit UI screens. */
class HabitViewModel(
    private val settingsRepository: SettingsRepository,
    private val habitRepository: HabitRepository,
) : ViewModel() {
    private val today = MutableStateFlow(LocalDate.now())

    val uiState: StateFlow<HabitUiState> =
        combine(
            settingsRepository.habitSettings,
            habitRepository.state,
            today,
        ) { settings, storage, date ->
            HabitUiState(settings = settings, storage = storage, today = date)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, HabitUiState())

    init {
        settingsRepository.habitSettings
            .map { it.fileUri }
            .distinctUntilChanged()
            .onEach { uri -> habitRepository.loadFromUri(uri) }
            .launchIn(viewModelScope)
    }

    /** Re-reads the linked CSV and refreshes today's date (e.g. when returning to foreground). */
    fun refresh() {
        today.value = LocalDate.now()
        val uri = uiState.value.settings.fileUri
        viewModelScope.launch { habitRepository.loadFromUri(uri) }
    }

    fun createAndLink(uri: Uri) {
        viewModelScope.launch { habitRepository.createAndLink(uri) }
    }

    fun openAndLink(uri: Uri) {
        viewModelScope.launch { habitRepository.openAndLink(uri) }
    }

    fun unlink() {
        viewModelScope.launch { habitRepository.unlink() }
    }

    fun toggleToday() {
        val current = uiState.value
        val existing = current.entryFor(current.today)
        viewModelScope.launch {
            habitRepository.updateEntry(
                date = current.today,
                done = !(existing?.done == true),
                note = existing?.note.orEmpty(),
            )
        }
    }

    fun saveDay(
        date: LocalDate,
        done: Boolean,
        note: String,
    ) {
        viewModelScope.launch {
            habitRepository.updateEntry(date = date, done = done, note = note)
        }
    }

    fun updateSettings(transform: (HabitSettings) -> HabitSettings) {
        viewModelScope.launch { settingsRepository.updateHabitSettings(transform) }
    }
}
