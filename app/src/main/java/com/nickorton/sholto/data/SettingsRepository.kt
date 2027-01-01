package com.nickorton.sholto.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.nickorton.sholto.audio.Cue
import com.nickorton.sholto.engine.CalloutStyle
import com.nickorton.sholto.engine.GapDistribution
import com.nickorton.sholto.engine.Punch
import com.nickorton.sholto.engine.PunchConfig
import com.nickorton.sholto.engine.RoundConfig
import com.nickorton.sholto.engine.Stance
import com.nickorton.sholto.engine.Voice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.UUID

/**
 * Timer, punch-caller and combined settings and user presets, stored in Preferences DataStore so they
 * survive force-stop and reboot.
 *
 * Every write goes through a single [DataStore.edit], so it's atomic. Missing
 * keys read as the defaults, and everything read is pulled back inside
 * [TimerLimits], so an old or damaged file can't start an impossible session.
 */
class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val preferences: Flow<Preferences> =
        dataStore.data.catch { e ->
            // An unreadable file reads as defaults rather than crashing.
            if (e is IOException) emit(emptyPreferences()) else throw e
        }

    val settings: Flow<TimerSettings> = preferences.map(::readSettings).distinctUntilChanged()

    val callerSettings: Flow<CallerSettings> = preferences.map(::readCallerSettings).distinctUntilChanged()

    val finalPush: Flow<FinalPush> = preferences.map(::readFinalPush).distinctUntilChanged()

    /** The timer, caller and final-push settings a combined session uses. */
    val combinedSettings: Flow<CombinedSettings> =
        preferences
            .map { CombinedSettings(readSettings(it), readCallerSettings(it), readFinalPush(it)) }
            .distinctUntilChanged()

    val habitSettings: Flow<HabitSettings> = preferences.map(::readHabitSettings).distinctUntilChanged()

    /** Your own presets, oldest first. */
    val userPresets: Flow<List<Preset>> = preferences.map(::readPresets).distinctUntilChanged()

    suspend fun updateSettings(transform: (TimerSettings) -> TimerSettings) {
        dataStore.edit { prefs -> writeSettings(prefs, transform(readSettings(prefs)).sanitized()) }
    }

    suspend fun updateCallerSettings(transform: (CallerSettings) -> CallerSettings) {
        dataStore.edit { prefs -> writeCallerSettings(prefs, transform(readCallerSettings(prefs)).sanitized()) }
    }

    /** Switches to [preset]'s format, keeping everything else. */
    suspend fun applyPreset(preset: Preset) {
        updateSettings { it.copy(round = preset.applyTo(it.round)) }
    }

    /** Switches the punch caller to [preset], keeping stance, voice and session length. */
    suspend fun applyCallerPreset(preset: CallerPreset) {
        updateCallerSettings { it.copy(punch = preset.applyTo(it.punch)) }
    }

    suspend fun updateFinalPush(transform: (FinalPush) -> FinalPush) {
        dataStore.edit { prefs -> writeFinalPush(prefs, transform(readFinalPush(prefs)).sanitized()) }
    }

    suspend fun updateHabitSettings(transform: (HabitSettings) -> HabitSettings) {
        dataStore.edit { prefs -> writeHabitSettings(prefs, transform(readHabitSettings(prefs))) }
    }

    /** Switches to both halves of [preset] in one write. */
    suspend fun applyCombinedPreset(preset: CombinedPreset) {
        dataStore.edit { prefs ->
            val timer = readSettings(prefs)
            writeSettings(prefs, timer.copy(round = preset.timer.applyTo(timer.round)).sanitized())
            val caller = readCallerSettings(prefs)
            writeCallerSettings(prefs, caller.copy(punch = preset.caller.applyTo(caller.punch)).sanitized())
        }
    }

    /**
     * Saves the current format as a new preset named [name].
     *
     * @throws IllegalArgumentException if [Presets.nameError] rejects the name.
     */
    suspend fun savePreset(name: String): Preset {
        lateinit var saved: Preset
        dataStore.edit { prefs ->
            val presets = readPresets(prefs)
            requireValidName(name, presets, renamingId = null)
            saved = Preset.from(newId(), Presets.cleanName(name), readSettings(prefs).round)
            prefs[Keys.userPresets] = PresetCodec.encode(presets + saved)
        }
        return saved
    }

    /**
     * Renames your preset [id]. Does nothing if there's no such preset.
     *
     * @throws IllegalArgumentException if [Presets.nameError] rejects the name.
     */
    suspend fun renamePreset(
        id: String,
        name: String,
    ) {
        dataStore.edit { prefs ->
            val presets = readPresets(prefs)
            if (presets.none { it.id == id }) return@edit
            requireValidName(name, presets, renamingId = id)
            val clean = Presets.cleanName(name)
            prefs[Keys.userPresets] = PresetCodec.encode(presets.map { if (it.id == id) it.copy(name = clean) else it })
        }
    }

    /** Deletes your preset [id]. The current settings stay as they are. */
    suspend fun deletePreset(id: String) {
        dataStore.edit { prefs ->
            prefs[Keys.userPresets] = PresetCodec.encode(readPresets(prefs).filter { it.id != id })
        }
    }

    private fun requireValidName(
        name: String,
        presets: List<Preset>,
        renamingId: String?,
    ) {
        val error = Presets.nameError(name, presets, renamingId)
        require(error == null) { "Can't name a preset \"$name\": $error" }
    }

    private fun readSettings(prefs: Preferences): TimerSettings {
        val defaults = TimerSettings()
        val d = defaults.round
        // Lengths are clamped before RoundConfig checks them, and again
        // properly by sanitized().
        val roundLength = (prefs[Keys.roundLength] ?: d.roundLengthMs).coerceAtLeast(1L)
        val round =
            RoundConfig(
                roundLengthMs = roundLength,
                warningLengthMs = (prefs[Keys.warningLength] ?: d.warningLengthMs).coerceIn(0L, roundLength),
                restLengthMs = (prefs[Keys.restLength] ?: d.restLengthMs).coerceAtLeast(0L),
                rounds = prefs[Keys.rounds].let { if (it == null) d.rounds else it.takeIf { n -> n > 0 } },
                getReadyLengthMs = (prefs[Keys.getReadyLength] ?: d.getReadyLengthMs).coerceAtLeast(0L),
            )
        val muted = prefs[Keys.mutedSounds].orEmpty()
        return TimerSettings(
            round = round,
            tapBehavior = TapBehavior.entries.firstOrNull { it.name == prefs[Keys.tapBehavior] } ?: defaults.tapBehavior,
            // Muted cues are stored rather than enabled ones, so a cue added
            // in a later version starts out on.
            sounds = Cue.entries.filterTo(mutableSetOf()) { it.name !in muted },
            vibration = prefs[Keys.vibration] ?: defaults.vibration,
            keepScreenOn = prefs[Keys.keepScreenOn] ?: defaults.keepScreenOn,
        ).sanitized()
    }

    private fun writeSettings(
        prefs: MutablePreferences,
        settings: TimerSettings,
    ) {
        val r = settings.round
        prefs[Keys.roundLength] = r.roundLengthMs
        prefs[Keys.warningLength] = r.warningLengthMs
        prefs[Keys.restLength] = r.restLengthMs
        prefs[Keys.rounds] = r.rounds ?: UNLIMITED
        prefs[Keys.getReadyLength] = r.getReadyLengthMs
        prefs[Keys.tapBehavior] = settings.tapBehavior.name
        prefs[Keys.mutedSounds] = (Cue.entries - settings.sounds).mapTo(mutableSetOf()) { it.name }
        prefs[Keys.vibration] = settings.vibration
        prefs[Keys.keepScreenOn] = settings.keepScreenOn
    }

    private fun readPresets(prefs: Preferences): List<Preset> = PresetCodec.decode(prefs[Keys.userPresets].orEmpty())

    private fun readCallerSettings(prefs: Preferences): CallerSettings {
        val defaults = CallerSettings()
        val p = defaults.punch
        val timer = readSettings(prefs)
        val mean = (prefs[Keys.callerMeanGap] ?: p.meanGapMs).coerceAtLeast(1L)
        val min = (prefs[Keys.callerMinGap] ?: p.minGapMs).coerceIn(1L, mean)
        val max = (prefs[Keys.callerMaxGap] ?: p.maxGapMs).coerceAtLeast(mean)
        val stdDev = (prefs[Keys.callerStdDev] ?: p.stdDevMs).coerceAtLeast(1L)
        val disabled = prefs[Keys.callerDisabledPunches].orEmpty()
        val enabled =
            Punch.entries
                .filterTo(mutableSetOf()) { it.name !in disabled }
                .ifEmpty { Punch.entries.toSet() }
        val punch =
            PunchConfig(
                meanGapMs = mean,
                minGapMs = min,
                maxGapMs = max,
                distribution =
                    GapDistribution.entries.firstOrNull { it.name == prefs[Keys.callerDistribution] }
                        ?: p.distribution,
                stdDevMs = stdDev,
                enabled = enabled,
                avoidRepeats = prefs[Keys.callerAvoidRepeats] ?: p.avoidRepeats,
                weights = readWeights(prefs[Keys.callerWeights].orEmpty(), enabled),
                combos = prefs[Keys.callerCombos] ?: p.combos,
                maxComboLength = (prefs[Keys.callerMaxComboLength] ?: p.maxComboLength).coerceIn(2, PunchConfig.MAX_COMBO_LENGTH),
                comboLengthWeights = readLengthWeights(prefs[Keys.callerComboLengthWeights], prefs[Keys.callerMaxComboLength]),
                naturalOnly = prefs[Keys.callerNaturalOnly] ?: p.naturalOnly,
                allowDoubling = prefs[Keys.callerAllowDoubling] ?: p.allowDoubling,
            )
        return CallerSettings(
            punch = punch,
            stance = Stance.entries.firstOrNull { it.name == prefs[Keys.callerStance] } ?: defaults.stance,
            calloutStyle =
                CalloutStyle.entries.firstOrNull { it.name == prefs[Keys.callerCalloutStyle] }
                    ?: defaults.calloutStyle,
            speechRate = prefs[Keys.callerSpeechRate] ?: defaults.speechRate,
            voice = Voice.entries.firstOrNull { it.name == prefs[Keys.callerVoice] } ?: defaults.voice,
            sessionLengthMs = prefs[Keys.callerSessionLength]?.takeIf { it > 0L },
            tapBehavior = timer.tapBehavior,
            keepScreenOn = timer.keepScreenOn,
            finishSound = Cue.SessionDone in timer.sounds,
            finishVibration = timer.vibration,
        ).sanitized()
    }

    private fun writeCallerSettings(
        prefs: MutablePreferences,
        settings: CallerSettings,
    ) {
        val p = settings.punch
        prefs[Keys.callerMeanGap] = p.meanGapMs
        prefs[Keys.callerMinGap] = p.minGapMs
        prefs[Keys.callerMaxGap] = p.maxGapMs
        prefs[Keys.callerDistribution] = p.distribution.name
        prefs[Keys.callerStdDev] = p.stdDevMs
        prefs[Keys.callerDisabledPunches] = (Punch.entries - p.enabled).mapTo(mutableSetOf()) { it.name }
        prefs[Keys.callerAvoidRepeats] = p.avoidRepeats
        prefs[Keys.callerWeights] = p.weights.mapTo(mutableSetOf()) { (punch, w) -> "${punch.name}=$w" }
        prefs[Keys.callerCombos] = p.combos
        prefs[Keys.callerMaxComboLength] = p.maxComboLength
        prefs[Keys.callerComboLengthWeights] = p.comboLengthWeights.joinToString(",")
        prefs[Keys.callerNaturalOnly] = p.naturalOnly
        prefs[Keys.callerAllowDoubling] = p.allowDoubling
        prefs[Keys.callerStance] = settings.stance.name
        prefs[Keys.callerCalloutStyle] = settings.calloutStyle.name
        prefs[Keys.callerSpeechRate] = settings.speechRate
        prefs[Keys.callerVoice] = settings.voice.name
        prefs[Keys.callerSessionLength] = settings.sessionLengthMs ?: UNLIMITED_LENGTH
        prefs[Keys.tapBehavior] = settings.tapBehavior.name
        prefs[Keys.keepScreenOn] = settings.keepScreenOn
    }

    /**
     * Stored as `One=3` entries. Bad entries are skipped; if what's left
     * would leave no enabled punch callable, the defaults are used.
     */
    private fun readWeights(
        entries: Set<String>,
        enabled: Set<Punch>,
    ): Map<Punch, Int> {
        val weights =
            entries
                .mapNotNull { entry ->
                    val (name, value) = entry.split('=', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
                    val punch = Punch.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
                    val w = value.toIntOrNull() ?: return@mapNotNull null
                    punch to w.coerceIn(0, PunchConfig.MAX_WEIGHT)
                }.toMap()
        return if (enabled.any { (weights[it] ?: PunchConfig.DEFAULT_WEIGHT) > 0 }) weights else emptyMap()
    }

    /**
     * Stored as `50,30,15,5,3,2`. Anything that doesn't parse, or leaves no
     * length up to the max to draw, reads as the defaults.
     */
    private fun readLengthWeights(
        text: String?,
        storedMax: Int?,
    ): List<Int> {
        val defaults = PunchConfig.DEFAULT_COMBO_LENGTH_WEIGHTS
        val parsed =
            text
                ?.split(',')
                ?.map { it.trim().toIntOrNull()?.coerceIn(0, CallerLimits.MAX_LENGTH_WEIGHT) ?: return defaults }
                ?.takeIf { it.size == PunchConfig.MAX_COMBO_LENGTH }
                ?: return defaults
        val max = (storedMax ?: PunchConfig.DEFAULT_MAX_COMBO_LENGTH).coerceIn(2, PunchConfig.MAX_COMBO_LENGTH)
        return if (parsed.take(max).any { it > 0 }) parsed else defaults
    }

    private fun readFinalPush(prefs: Preferences): FinalPush {
        val defaults = FinalPush()
        return FinalPush(
            enabled = prefs[Keys.finalPushEnabled] ?: defaults.enabled,
            factor = prefs[Keys.finalPushFactor] ?: defaults.factor,
        ).sanitized()
    }

    private fun writeFinalPush(
        prefs: MutablePreferences,
        push: FinalPush,
    ) {
        prefs[Keys.finalPushEnabled] = push.enabled
        prefs[Keys.finalPushFactor] = push.factor
    }

    private fun readHabitSettings(prefs: Preferences): HabitSettings {
        val defaults = HabitSettings()
        val year = (prefs[Keys.habitGoalYear] ?: defaults.goalYear).coerceIn(2000, 2100)
        return HabitSettings(
            enabled = prefs[Keys.habitEnabled] ?: defaults.enabled,
            fileUri = prefs[Keys.habitFileUri]?.takeIf { it.isNotBlank() },
            goalYear = year,
        )
    }

    private fun writeHabitSettings(
        prefs: MutablePreferences,
        habit: HabitSettings,
    ) {
        prefs[Keys.habitEnabled] = habit.enabled
        if (habit.fileUri.isNullOrBlank()) {
            prefs.remove(Keys.habitFileUri)
        } else {
            prefs[Keys.habitFileUri] = habit.fileUri
        }
        prefs[Keys.habitGoalYear] = habit.goalYear.coerceIn(2000, 2100)
    }

    private object Keys {
        val roundLength = longPreferencesKey("round_length_ms")
        val warningLength = longPreferencesKey("warning_length_ms")
        val restLength = longPreferencesKey("rest_length_ms")
        val rounds = intPreferencesKey("rounds")
        val getReadyLength = longPreferencesKey("get_ready_length_ms")
        val tapBehavior = stringPreferencesKey("tap_behavior")
        val mutedSounds = stringSetPreferencesKey("muted_sounds")
        val vibration = booleanPreferencesKey("vibration")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val userPresets = stringPreferencesKey("user_presets")

        val callerMeanGap = longPreferencesKey("caller_mean_gap_ms")
        val callerMinGap = longPreferencesKey("caller_min_gap_ms")
        val callerMaxGap = longPreferencesKey("caller_max_gap_ms")
        val callerDistribution = stringPreferencesKey("caller_distribution")
        val callerStdDev = longPreferencesKey("caller_std_dev_ms")
        val callerDisabledPunches = stringSetPreferencesKey("caller_disabled_punches")
        val callerAvoidRepeats = booleanPreferencesKey("caller_avoid_repeats")
        val callerStance = stringPreferencesKey("caller_stance")
        val callerCalloutStyle = stringPreferencesKey("caller_callout_style")
        val callerSpeechRate = floatPreferencesKey("caller_speech_rate")
        val callerSessionLength = longPreferencesKey("caller_session_length_ms")
        val callerWeights = stringSetPreferencesKey("caller_weights")
        val callerVoice = stringPreferencesKey("caller_voice")
        val callerCombos = booleanPreferencesKey("caller_combos")
        val callerMaxComboLength = intPreferencesKey("caller_max_combo_length")
        val callerComboLengthWeights = stringPreferencesKey("caller_combo_length_weights")
        val callerNaturalOnly = booleanPreferencesKey("caller_natural_only")
        val callerAllowDoubling = booleanPreferencesKey("caller_allow_doubling")

        val finalPushEnabled = booleanPreferencesKey("final_push_enabled")
        val finalPushFactor = floatPreferencesKey("final_push_factor")

        val habitEnabled = booleanPreferencesKey("habit_enabled")
        val habitFileUri = stringPreferencesKey("habit_file_uri")
        val habitGoalYear = intPreferencesKey("habit_goal_year")
    }

    private companion object {
        /** Stored for unlimited rounds, since DataStore has no null. */
        const val UNLIMITED = 0
        const val UNLIMITED_LENGTH = 0L
    }
}

/**
 * Stores user presets as text, one per line:
 * `id <TAB> round ms <TAB> warning ms <TAB> rest ms <TAB> rounds <TAB> name`,
 * with rounds 0 for unlimited. Names are cleaned to one line, and tabs are
 * whitespace, so they can't break the format. Lines that don't parse, or
 * describe an impossible format, are skipped.
 */
internal object PresetCodec {
    private const val FIELDS = 6

    fun encode(presets: List<Preset>): String =
        presets.joinToString("\n") { p ->
            listOf(p.id, p.roundLengthMs, p.warningLengthMs, p.restLengthMs, p.rounds ?: 0, Presets.cleanName(p.name))
                .joinToString("\t")
        }

    fun decode(text: String): List<Preset> =
        text
            .lineSequence()
            .mapNotNull(::decodeLine)
            .distinctBy { it.id }
            .toList()

    private fun decodeLine(line: String): Preset? {
        val f = line.split('\t', limit = FIELDS)
        if (f.size != FIELDS || f[0].isEmpty() || f[5].isBlank()) return null
        val roundLength = f[1].toLongOrNull() ?: return null
        val warningLength = f[2].toLongOrNull() ?: return null
        val restLength = f[3].toLongOrNull() ?: return null
        val rounds = f[4].toIntOrNull() ?: return null
        val config =
            runCatching { RoundConfig(roundLength, warningLength, restLength, rounds.takeIf { it > 0 }) }
                .getOrNull()
                ?.let { TimerSettings(round = it).sanitized().round }
                ?: return null
        return Preset.from(id = f[0], name = Presets.cleanName(f[5]), config = config)
    }
}
