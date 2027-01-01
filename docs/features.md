# Sholto — Features

Complete enumeration of functionality currently implemented in Sholto.

---

## 1. Round Timer

- **Phases:** `Get ready` (optional) → `Work` → `Warning` → `Rest` → repeats → `Done`.
  - Last round skips `Rest` and goes straight to `Done`.
  - Zero-length phases (`Get ready = 0`, `Warning = 0`, `Rest = 0`) are skipped cleanly.
  - Work length is always derived as `round length − warning length`, so the two can never disagree.
- **Full-screen visual design:** Edge-to-edge phase color with icon, label, round counter (`ROUND 3 / 12` or `ROUND 3` when unlimited), oversized tabular countdown (`MM:SS`), and bottom round progress bar.
  - `Get ready`: Grey `#37474F` (`GET READY`)
  - `Work`: Teal green `#00796B` (`▶ WORK`)
  - `Warning`: Yellow `#F2C200` (`⚠ 30 SEC`, dark text `#1A1A1A`)
  - `Rest`: Red `#D32F2F` (`❚❚ REST`)
- **Colorblind-safe palette:** Every phase pair separates by OKLab ΔE ≥ 10 under protan, deutan, and tritan simulation (Machado 2009, severity 1.0), and color is always paired with an icon and text label.
- **Duration settings & limits:**

| Setting | Default | Range | Step |
|---------|---------|-------|------|
| Round length | `3:00` | `0:20` – `10:00` | `5 s` |
| Warning length | `0:30` | `0:00` – round length | `5 s` |
| Rest length | `1:00` | `0:00` – `5:00` | `5 s` |
| Number of rounds | Unlimited | `1` – `99` or Unlimited | `1` |
| Get-ready countdown | `0:10` | `0:00` – `0:30` | `5 s` |

- **Built-in timer presets** (get-ready stays as you set it):
  - **Pro:** `3:00 × 12`, `1:00` rest, `0:30` warning
  - **Amateur:** `3:00 × 3`, `1:00` rest, `0:30` warning
  - **Women's pro:** `2:00 × 10`, `1:00` rest, `0:30` warning
  - **HIIT (Tabata):** `0:20 × 8`, `0:10` rest, no warning
- **Custom presets:** Save current format as a named preset, rename, and delete. Validates blank, length (`≤ 30`), `"Custom"`, and duplicate names (case-insensitive).

---

## 2. Punch Caller

- **Punch vocabulary (10-punch default pool):**

| Call | Orthodox | Southpaw | Body variant |
|------|----------|----------|--------------|
| `1` | Jab | Jab | `1B` |
| `2` | Cross / straight right | Cross / straight left | `2B` |
| `3` | Lead hook (left) | Lead hook (right) | `3B` |
| `4` | Rear hook (right) | Rear hook (left) | `4B` |
| `5` | Lead uppercut | Lead uppercut | — |
| `6` | Rear uppercut | Rear uppercut | — |

- **Running screen:** Oversized centered callout with brief flash (`150 ms`) and 1 s fade so repeated calls stay distinct, plus call counter and elapsed/remaining clock.
- **Gap timing distributions:**
  - **Exponential** (default — unpredictable Poisson process)
  - **Uniform**
  - **Normal** (with configurable std-dev)
  - **Fixed** (metronome pace)
  - All samples clamped to `[minGap, maxGap]`.
- **Live gap preview chart:** Visualizes the selected gap distribution in Settings as mean, min, max, and std-dev change.
- **Per-punch controls:** Enable/disable individual punches and adjust relative weight (`0–5`).
- **Avoid repeats:** Never calls the same punch or combo twice in a row.
- **Combos:**
  - Toggle singles-only vs. multi-punch combos (`max length 2–6`).
  - Per-length weights (default `50 / 30 / 15 / 5`).
  - Displayed as `1 · 2 · 3B`, spoken as one phrase (`"one two three body"`).
  - **Natural combos only:** Alternates lead/rear hands.
  - **Allow doubling up:** Lets the lead hand throw twice in a row (e.g. `1 · 1 · 2`, `1 · 3`).
  - Next gap starts after estimated combo speech duration + ~`0.4 s` per punch.
- **Voice & callout options:**
  - Callout style: **Numbers**, **Names**, or **Both**.
  - Stance: **Orthodox** or **Southpaw** (mirrors punch names, keeps numbers standard).
  - Voice: **System TTS** (default) or **Bundled voice pack** (when clips are installed under `app/src/main/assets/voice/`).
  - Speech rate: `0.8×` – `2.0×` (default `1.2×`).
  - Session length: **Until stopped** or fixed duration (`0:30` – `30:00`).
- **Built-in difficulty presets:**
  - **Beginner:** mean `4.0 s`, min `2.0 s`, Uniform, punches `1–4`, singles only
  - **Intermediate:** mean `3.0 s`, min `1.0 s`, Exponential, full pool, combos up to `3`
  - **Advanced:** mean `1.8 s`, min `0.6 s`, Exponential, full pool, combos up to `4`

---

## 3. Combined Mode

- Runs the Punch Caller *inside* the Round Timer using the Timer and Punch Caller settings.
- Calls happen **only** during `Work` and `Warning` phases and pause during `Rest`.
- **Final push (configurable):** Multiplies the mean gap during `Warning` (default `0.6×`, range `0.3×` – `0.9×`) so calls come faster at the end of each round.
- **Bell protection:** Prevents calls from overlapping a phase change — any call (including its estimated speech length) landing within `1 s` of a bell waits until after the bell; calls landing in `Rest` are dropped.
- **Screen:** Full-screen phase color, call counter and round counter at top, countdown above, oversized punch call centered, bottom progress bar.
- **Built-in combined presets:**
  - **Amateur + Beginner**
  - **Pro + Intermediate**
  - **HIIT + Advanced**

---

## 4. Glove-Friendly Controls & Session Behavior

- **Tap behavior:** Configurable — **Pause** (default, shows big **Resume** and **End session** buttons) or **Stop immediately**.
- **Long-press anywhere (~1 s):** Ends the session immediately.
- **Back button during session:** Pauses first (prevents accidental exit); pressing Back again while paused ends the session.
- **Summary (`Done`) screen:** Rounds completed, calls made (Caller/Combined), total time, **Again** and **Home** buttons.
- **Keep screen on:** Optional `FLAG_KEEP_SCREEN_ON` while a session runs (default on).
- **Orientation:** Supports both portrait and landscape on phones and tablets.

---

## 5. Audio & Haptics

| Event | Sound |
|-------|-------|
| Round start (→ Work) | Single bell ring |
| Warning (→ Warning) | Wood-block clack ×3 |
| Round end (→ Rest) | Triple bell ring |
| Last 3 s of Get ready or Rest | Short beep each second |
| Session done | Long bell |

- Every cue can be toggled on/off independently.
- Optional vibration on phase changes.
- Plays on `USAGE_MEDIA` so bells still ring when the phone is on vibrate.
- Requests transient audio focus with ducking so music lowers briefly instead of stopping.
- Sounds are synthesized in-repo (`tools/sounds/generate_sounds.py`).

---

## 6. Background & Reliability

- **Foreground service (`WorkoutService`):** Owns the running session engine, audio, haptics, and wake lock so sessions stay accurate with the screen off or app backgrounded.
- **Ongoing notification:** Displays phase, round, and time left with **Pause / Resume** and **Stop** actions.
- **Swipe away from Recents:** Session stays alive in the foreground service; tapping the notification reattaches the UI.
- **Auto-pause on calls:** Automatically pauses when audio mode becomes `MODE_RINGTONE`, `MODE_IN_CALL`, or `MODE_IN_COMMUNICATION`.
- **Drift-free timing:** Computes phase boundaries from a single monotonic session start timestamp + accumulated pause duration.

---

## 7. Daily Habit Tracking (CSV)

- **Manual-only:** Never auto-logs workouts.
- **Home screen strip:** Shows current streak, quick **Today / Today ✓** toggle, and calendar icon.
  - Flame icon tints **red (`#D32F2F`)** when the CSV is linked and the streak is active (`> 0`), and muted when inactive/unlinked.
- **Habit Calendar screen:**
  - Summary stat cards: **Current streak**, **Longest streak**, and **`<year>` goal** (`done / 365` or `366`).
  - Year progress bar with percentage.
  - Interactive Sunday-first month calendar grid (teal filled circle + checkmark for done, white ring for today, dimmed/disabled future days).
  - **Day Editor bottom sheet:** Tap today or any past day to toggle **Done / Not done** and add/edit an optional note.
  - **Storage footer card:** Linked filename, last-saved status, **Change**, and **Share** button (for sending straight to Gemini or other apps).
- **CSV storage (`sholto-habits.csv`):**
  - Chosen via Android Storage Access Framework (SAF) — works with `Documents/Sholto/`, Google Drive, or Syncthing.
  - RFC 4180 format: `date,habit,done,note` sorted by `date`, then `habit`.
  - Extensible: keyed by `(date, habit)`; rows for other habits and extra columns are preserved untouched on write.
  - Tolerant boolean parsing (`true/false`, `yes/no`, `1/0`).
  - Re-reads on `ON_RESUME` and performs read-modify-write on every save; refuses to overwrite malformed CSV files.
- **Settings:** Show/hide on Home, configurable goal year, create/open/change/disconnect CSV file.

See [habit-tracking.md](habit-tracking.md) for the full CSV guide and agent prompt.

---

## 8. Accessibility & Privacy

- Color + icon + text label on all phase screens.
- TalkBack labels on interactive controls, icons, calendar day cells, and gesture surfaces.
- Respects system font scale on non-running screens.
- **Offline and private:** No `INTERNET` permission, no accounts, no analytics, no data collection. See [../PRIVACY.md](../PRIVACY.md).
