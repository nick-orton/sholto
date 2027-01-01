# Sholto — Technical Architecture

Technical design document for Sholto as built. For user-facing behavior, see [features.md](features.md).

---

## 1. Platform & Stack

- **Language:** Kotlin (`2.4.21`), Java 17 bytecode
- **UI:** Jetpack Compose + Material 3 (Compose BOM `2026.09.00`), single-activity architecture
- **SDKs:** `minSdk = 26` (Android 8.0), `compileSdk = 37`, `targetSdk = 37`
- **Build:** Gradle Kotlin DSL with version catalog (`gradle/libs.versions.toml`), R8 minify + resource shrinking in release builds
- **Formatting / lint:** Spotless + ktlint (`1.8.0`)
- **Persistence:** Jetpack DataStore Preferences (`1.3.0`) for settings and presets; SAF document CSV for habit logs
- **DI:** Manual dependency injection via `SholtoApplication` (no Hilt/Dagger)
- **Permissions:** `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `WAKE_LOCK`, `VIBRATE`. **No `INTERNET` permission.**

---

## 2. High-Level Architecture

```mermaid
flowchart TD
    subgraph UI["UI Layer (Jetpack Compose + ViewModels)"]
        Home["HomeScreen"]
        TimerUI["TimerScreen / DoneScreen"]
        CallerUI["CallerScreen"]
        CombinedUI["CombinedScreen"]
        HabitUI["HabitScreen + HabitViewModel"]
        SettingsUI["SettingsScreen + SettingsViewModel"]
    end

    subgraph Service["Foreground Service"]
        WS["WorkoutService"]
        TS["TimerSession"]
        CS["CallerSession"]
        KS["CombinedSession"]
        Conn["WorkoutServiceConnection"]
    end

    subgraph Engine["Pure Kotlin Engines (No Android deps)"]
        RE["RoundEngine + RoundTimeline"]
        PE["PunchEngine + CallScheduler"]
        HL["HabitLog + HabitCsvCodec + HabitStats"]
    end

    subgraph Audio["Audio & Haptics"]
        SP["SoundPlayer (SoundPool)"]
        Ann["Announcer (TTS) / VoicePackAnnouncer"]
        Hap["Haptics (Vibrator)"]
    end

    subgraph Data["Data & Storage"]
        SR["SettingsRepository (DataStore)"]
        HR["HabitRepository (SAF CSV)"]
    end

    TimerUI --> Conn
    CallerUI --> Conn
    CombinedUI --> Conn
    Conn <--> WS
    WS --> TS & CS & KS
    TS --> RE
    CS --> PE
    KS --> RE & PE
    WS --> SP & Ann & Hap
    WS --> SR

    SettingsUI --> SR
    HabitUI --> HR & SR
    Home --> HabitUI
    HR --> HL
```

---

## 3. Package Layout

```text
app/src/main/java/com/nickorton/sholto/
  MainActivity.kt              Single activity hosting SholtoApp + splash screen
  SholtoApplication.kt         Holds app-wide SettingsRepository & HabitRepository
  engine/                      Pure Kotlin timing & randomness (JVM unit-tested)
    Clock.kt                   Clock interface + monotonic elapsed-realtime impl
    RoundConfig.kt             Validated round configuration
    RoundEngine.kt             Drift-free phase state machine
    RoundTimeline.kt           Phase boundary math & lookup
    Punch.kt                   10-punch vocabulary + Orthodox/Southpaw names
    PunchConfig.kt             Distribution, weights, combo settings
    PunchEngine.kt             Seeded RNG gap & call/combo generator
    Combo.kt                   Combo model + natural-combo/doubling rules
    CallScheduler.kt           Schedules calls against phase changes & bell guard
  habit/                       Pure Kotlin habit model & CSV codec (JVM unit-tested)
    HabitEntry.kt              (date, habit, done, note, extras) + defaults
    HabitLog.kt                Immutable log operations preserving unknown habits
    HabitCsvCodec.kt           RFC 4180 header-driven CSV parser/encoder
    HabitStats.kt              Current/longest streak & year progress math
  audio/
    SoundPlayer.kt             SoundPool wrapper with audio focus & ducking
    Cue.kt                     Cue enum + cue planner for phase transitions
    Haptics.kt                 Vibrator / VibrationEffect wrapper
    Announcer.kt               Android TextToSpeech wrapper + VoiceRouter
    VoicePackAnnouncer.kt      SoundPool word-clip stitcher for bundled voice
    VoiceScript.kt             Converts punches/combos into spoken word tokens
  service/
    WorkoutService.kt          Foreground service (mediaPlayback) + wake lock
    WorkoutServiceConnection.kt Service binding & controller adapters
    TimerSession.kt            Owns RoundEngine + cues for Timer mode
    CallerSession.kt           Owns PunchEngine + announcer for Caller mode
    CombinedSession.kt         Coordinates RoundEngine + PunchEngine + Final Push
  data/
    TimerSettings.kt           TimerSettings, LengthRange, TimerLimits (5 s steps)
    CallerSettings.kt          CallerSettings, CallerLimits
    CombinedSettings.kt        FinalPush + combined settings holder
    Presets.kt                 Built-in Timer (incl. Tabata HIIT), Caller, Combined presets
    SettingsRepository.kt      DataStore Preferences persistence + PresetCodec
    HabitSettings.kt           HabitSettings (enabled, fileUri, goalYear)
    HabitRepository.kt         SAF ContentResolver read-modify-write + error states
  ui/
    SholtoApp.kt               Top-level state router (active session vs Home/Settings/Habits)
    home/HomeScreen.kt         Mode selector, active preset, habit strip, START
    timer/                     TimerScreen, DoneScreen, TimerViewModel, GloveGestures, PhaseStyle
    caller/                    CallerScreen, CallerViewModel
    combined/                  CombinedScreen, CombinedViewModel
    habit/                     HabitScreen, HabitViewModel
    settings/                  SettingsScreen, SettingsViewModel, GapPreview
    theme/                     Color (colorblind-safe palette), Theme, Type, SegmentLabel
```

---

## 4. Core Design Decisions

### 4.1 Drift-Free Timing
- `RoundEngine` never accumulates ticks. Every phase, remaining time, and progress value is derived from `Clock.now() - startTimeMs - totalPausedMs`.
- A `Clock` interface decouples timing from `SystemClock.elapsedRealtime()` so every state transition and edge case is tested deterministically on the JVM with `FakeClock`.
- `WorkoutService` drives audio cues and notifications from the same monotonic clock. UI screens observe `StateFlow` snapshots and redraw roughly every `100 ms`; dropped frames never affect timing.

### 4.2 Background Execution
- `WorkoutService` runs with `foregroundServiceType="mediaPlayback"` and holds a partial `WakeLock` while a session is active.
- Swiping the app from Recents keeps the service alive; the notification exposes **Pause / Resume** and **Stop** actions and reattaches the UI on tap.
- Incoming calls are detected via `AudioManager` mode (`MODE_RINGTONE`, `MODE_IN_CALL`, `MODE_IN_COMMUNICATION`) and automatically pause the active session.

### 4.3 Punch Engine & Bell Protection
- `PunchEngine` takes a seeded `kotlin.random.Random`, making all distribution and chi-squared weight tests deterministic.
- `CallScheduler` guards phase boundaries in Combined mode: a call is delayed past the bell if `callTime + estimatedSpeechMs` falls within `1 s` of a phase change, and dropped if it would land inside `Rest`.
- `VoiceScript` converts punches/combos into word tokens used by both `TextToSpeech` (via `Announcer`) and `VoicePackAnnouncer` (`SoundPool` clip stitching).

### 4.4 Audio Focus & Stream
- All bells/beeps and spoken callouts use `AudioAttributes.USAGE_MEDIA` so ringer/vibrate switches do not silence workout cues.
- Requests transient audio focus with ducking (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`) so external music lowers temporarily.

### 4.5 Settings Persistence (`SettingsRepository`)
- Stored in a single Preferences DataStore (`settings.preferences_pb`), updated atomically via `dataStore.edit`.
- Every value read from disk passes through `sanitized()` / `TimerLimits` / `CallerLimits` so corrupt or legacy data cannot produce an impossible session.
- User presets are encoded as tab-separated lines via `PresetCodec`; muted cues (not enabled cues) are stored so future cues default to enabled.

### 4.6 Habit CSV Storage (`HabitRepository` + `HabitCsvCodec`)
- Single source of truth at the user-chosen SAF document URI (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`), with persistable read/write permissions.
- `HabitCsvCodec` is pure Kotlin, RFC 4180 compliant, header-driven, and strips optional UTF-8 BOM. Unknown `habit` rows and extra columns are retained on write for forward compatibility and agent interoperability.
- `HabitRepository` serializes I/O behind a coroutine `Mutex`, performs **read-modify-write** on every edit, and exposes `HabitStorageState` (`Unlinked`, `Loaded`, `Error(isParseError)`). When `isParseError` is true, writes are refused so broken manual edits are never clobbered.
- `SholtoApp` triggers `habitViewModel.refresh()` on `Lifecycle.Event.ON_RESUME` so edits made outside the app appear immediately.

---

## 5. Testing Strategy

All unit tests run on the JVM (`./gradlew test`) without an emulator:

- **Engine:** `RoundEngine*Test` (phase order, pause/resume exactness, zero-length edge cases, 12-round simulation), `PunchEngine*Test` (bounded gaps, statistical mean, chi-squared weights, avoid-repeats), `ComboTest`, `CallSchedulerTest`, `ClockTest`.
- **Audio:** `CuePlannerTest`, `VoiceRouterTest`, `VoiceScriptTest`.
- **Service:** `TimerSessionTest`, `CallerSessionTest`, `CombinedSessionTest` (fake-clock verification of Rest silence, Final Push speedup, and bell guard).
- **Data & habit:** `TimerSettingsTest`, `CallerSettingsTest`, `PresetsTest`, `SettingsRepositoryTest` (round-trip persistence & clamping), `HabitCsvCodecTest` (RFC 4180 quoting, unknown habits/columns, tolerant booleans, error rejection), `HabitStatsTest` (streaks, past-day reconnection, year boundaries, leap years).
- **UI logic:** `TimeFormatTest`, `GapPreviewTest`, `TimerViewModelTest`, `TimerViewModelCueTest`.

Manual and device verification results (drift check, colorblind palette separation, TalkBack, screen sizes) are recorded in [verification.md](verification.md).

---

## 6. Build, CI & Release

- **CI (`.github/workflows/`):** Runs `./gradlew spotlessCheck assembleDebug test` on every PR and push to `main`/`develop`, uploading the debug APK as an artifact.
- **Release:** R8 minification and resource shrinking enabled; signing reads `keystore.properties` (local, gitignored) or `SHOLTO_*` environment variables (CI secrets). See [../RELEASING.md](../RELEASING.md).
- **Branching:** Gitflow (`main`, `develop`, `feature/*`, `hotfix/*`). See [../AGENTS.md](../AGENTS.md).
