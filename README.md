# Sholto

An offline, glove-friendly Android boxing-training app: a color-coded **round timer**, a random **punch caller**, **combined mode**, and **CSV-backed daily habit tracking**.

> Named after John Sholto Douglas, 9th Marquess of Queensberry, whose name is attached to the Queensberry Rules that gave modern boxing its three-minute rounds.

---

## Screenshots

| Home | Round Timer (Work) | Combined Mode (Warning) | Habit Calendar |
|:---:|:---:|:---:|:---:|
| ![Home screen](docs/screenshots/home.jpg) | ![Round timer work phase](docs/screenshots/timer-work.jpg) | ![Combined mode warning phase](docs/screenshots/combined-mode.jpg) | ![Habit calendar](docs/screenshots/habit-calendar.jpg) |

---

## Features

- **Round Timer:** Full-screen, colorblind-safe phase colors (teal work, yellow warning, red rest, grey get-ready) readable across the room. Format lengths step in **5 s** increments (round min `0:20`). Includes **Pro**, **Amateur**, **Women's pro**, **HIIT (Tabata: 0:20 × 8, 0:10 rest)**, and custom user presets.
- **Punch Caller:** Calls out random punches (`1–6`, `1B–4B`) and natural combos at unpredictable intervals (Exponential, Uniform, Normal, or Fixed distributions) with per-punch weights, Orthodox/Southpaw naming, TTS or bundled voice clips, and a live gap preview chart.
- **Combined Mode:** Runs the Punch Caller inside the Round Timer — calls pause during Rest, speed up during the warning (**Final push**), and never talk over the bell.
- **Habit Tracking (CSV):** Manual-only daily shadow-boxing tracker stored in a human- and agent-readable RFC 4180 CSV (`date,habit,done,note`) via Android's Storage Access Framework. Edit past days, add notes, see streaks (red flame when active!), and share directly with Gemini or other tools.
- **Glove-friendly & reliable:** Tap anywhere to pause, hold to end. Drift-free clock, foreground service with wake lock and notification controls, audio ducking for music, and auto-pause on incoming calls.
- **Offline & private:** Zero internet permission, no accounts, no analytics.

---

## Documentation

- [Getting Started](docs/getting-started.md) — workout modes, presets, punch numbering, gestures, and phase colors.
- [Habit Tracking (CSV)](docs/habit-tracking.md) — setup, CSV schema, safe external editing, and agent/Gemini tips.
- [Features](docs/features.md) — full enumeration of all app functionality.
- [Architecture](docs/architecture.md) — technical design doc of the software.
- [Verification](docs/verification.md) — drift, colorblind, accessibility, and screen-size checks.
- [Releasing](RELEASING.md) — signing, versioning, and publishing a release APK on GitHub.
- [Privacy](PRIVACY.md) — no network access and no data collected.

---

## Requirements

- JDK 21 (17 or newer works)
- Android SDK with platform `android-37` and build-tools 37. Point Gradle at it with `ANDROID_HOME` or a `local.properties` file containing `sdk.dir=/path/to/sdk`.
- Android Studio is optional. The Gradle wrapper is checked in.

## Build

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Test and lint

```bash
./gradlew test
./gradlew spotlessCheck
```

Fix formatting automatically with `./gradlew spotlessApply`.

## Install on a phone

1. On the phone, turn on **Developer options** and **USB debugging**.
2. Connect it over USB and check that `adb devices` lists it.
3. Build and install:

```bash
./gradlew installDebug
```

Or install a built APK directly (for example one downloaded from a CI run's `sholto-debug-apk` artifact):

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Sounds

The timer sounds in `app/src/main/res/raw` (bells, wood-block clacks, and beeps) are original: they are synthesized from sine waves and noise by [`tools/sounds/generate_sounds.py`](tools/sounds/generate_sounds.py), so no third-party credit or license applies. To change one, edit the script and run it again (needs Python 3 and `ffmpeg`):

```bash
python3 tools/sounds/generate_sounds.py
```

## Bundled voice

The punch caller can use recorded clips instead of text-to-speech. The clips aren't in the repository yet; [tools/voice/README.md](tools/voice/README.md) lists the words to record and how to turn recordings into clips.

## CI

GitHub Actions runs `spotlessCheck`, `assembleDebug`, and `test` on every pull request and on pushes to `main` and `develop`. The debug APK is uploaded as a build artifact.
