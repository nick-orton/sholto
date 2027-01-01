package com.nickorton.sholto.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nickorton.sholto.data.CallerPreset
import com.nickorton.sholto.data.CallerPresets
import com.nickorton.sholto.data.CallerSettings
import com.nickorton.sholto.data.CombinedPreset
import com.nickorton.sholto.data.CombinedPresets
import com.nickorton.sholto.data.FinalPush
import com.nickorton.sholto.data.HabitSettings
import com.nickorton.sholto.data.Preset
import com.nickorton.sholto.data.PresetNameError
import com.nickorton.sholto.data.Presets
import com.nickorton.sholto.data.SettingsRepository
import com.nickorton.sholto.data.TimerSettings
import com.nickorton.sholto.data.combinedName
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * What the settings screen and Home show.
 *
 * @property activePreset The timer preset the settings match, or null for Custom.
 * @property activeCallerPreset The caller difficulty preset the settings match, or null for Custom.
 * @property finalPush Combined mode's faster calls during Warning.
 * @property voicePackInstalled Recorded clips are bundled, so the bundled voice can be chosen.
 */
data class SettingsUiState(
    val settings: TimerSettings,
    val userPresets: List<Preset>,
    val activePreset: Preset?,
    val callerSettings: CallerSettings = CallerSettings(),
    val activeCallerPreset: CallerPreset? = CallerPresets.active(callerSettings.punch),
    val finalPush: FinalPush = FinalPush(),
    val voicePackInstalled: Boolean = false,
    val habitSettings: HabitSettings = HabitSettings(),
) {
    val builtInPresets: List<Preset> get() = Presets.builtIn

    val activePresetName: String get() = activePreset?.name ?: Presets.CUSTOM_NAME

    val callerPresets: List<CallerPreset> get() = CallerPresets.builtIn

    val activeCallerPresetName: String get() = activeCallerPreset?.name ?: Presets.CUSTOM_NAME

    val combinedPresets: List<CombinedPreset> get() = CombinedPresets.builtIn

    val activeCombinedPreset: CombinedPreset?
        get() = CombinedPresets.active(settings.round, callerSettings.punch)

    /** What Home calls the combined setup, e.g. `Pro + Intermediate` or `Custom + Advanced`. */
    val combinedName: String get() = combinedName(activePresetName, activeCallerPresetName)
}

/**
 * Edits the timer and punch-caller settings and presets. Every change is saved
 * right away, so there's no Save button to forget.
 */
class SettingsViewModel(
    private val repository: SettingsRepository,
    private val voicePackInstalled: Boolean = false,
) : ViewModel() {
    /** Null until the saved settings have been read. */
    val uiState: StateFlow<SettingsUiState?> =
        combine(
            repository.settings,
            repository.userPresets,
            repository.callerSettings,
            repository.finalPush,
            repository.habitSettings,
        ) { settings, presets, callerSettings, finalPush, habitSettings ->
            SettingsUiState(
                settings = settings,
                userPresets = presets,
                activePreset = Presets.active(settings.round, presets),
                callerSettings = callerSettings,
                activeCallerPreset = CallerPresets.active(callerSettings.punch),
                finalPush = finalPush,
                voicePackInstalled = voicePackInstalled,
                habitSettings = habitSettings,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun update(transform: (TimerSettings) -> TimerSettings) {
        viewModelScope.launch { repository.updateSettings(transform) }
    }

    fun updateCaller(transform: (CallerSettings) -> CallerSettings) {
        viewModelScope.launch { repository.updateCallerSettings(transform) }
    }

    fun updateFinalPush(transform: (FinalPush) -> FinalPush) {
        viewModelScope.launch { repository.updateFinalPush(transform) }
    }

    fun updateHabitSettings(transform: (HabitSettings) -> HabitSettings) {
        viewModelScope.launch { repository.updateHabitSettings(transform) }
    }

    fun applyCombinedPreset(preset: CombinedPreset) {
        viewModelScope.launch { repository.applyCombinedPreset(preset) }
    }

    fun applyPreset(preset: Preset) {
        viewModelScope.launch { repository.applyPreset(preset) }
    }

    fun applyCallerPreset(preset: CallerPreset) {
        viewModelScope.launch { repository.applyCallerPreset(preset) }
    }

    /** Why [name] can't be used, or null if it can. */
    fun nameError(
        name: String,
        renamingId: String? = null,
    ): PresetNameError? = Presets.nameError(name, uiState.value?.userPresets.orEmpty(), renamingId)

    /** Saves the current format as a preset. An invalid name does nothing. */
    fun savePreset(name: String) {
        if (nameError(name) != null) return
        launchIgnoringBadName { repository.savePreset(name) }
    }

    fun renamePreset(
        id: String,
        name: String,
    ) {
        if (nameError(name, renamingId = id) != null) return
        launchIgnoringBadName { repository.renamePreset(id, name) }
    }

    fun deletePreset(id: String) {
        viewModelScope.launch { repository.deletePreset(id) }
    }

    /**
     * The name was checked just before, but another edit could still take it
     * first. Losing that race shouldn't crash the app.
     */
    private fun launchIgnoringBadName(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (_: IllegalArgumentException) {
                // Nothing was saved, and the dialog is already closed.
            }
        }
    }
}
