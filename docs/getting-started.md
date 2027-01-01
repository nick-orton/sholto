# Getting Started with Sholto

Sholto is an offline, glove-friendly Android app for solo boxing training: heavy bag, shadowboxing, and pad work without a coach.

## Workout modes

Switch modes at the top of the **Home** screen before starting:

| Mode | What it does |
|------|--------------|
| **Timer** | Full-screen, color-coded round and rest timer with bell, warning clack, and countdown beep cues. |
| **Punch Caller** | Calls out random punch numbers (or names) and combos at unpredictable intervals using TTS or a bundled voice pack. |
| **Combined** | Runs the Punch Caller inside the Round Timer — calls stop during Rest, speed up during the warning (**Final push**), and never overlap the bell. |

| Home | Round Timer (Work) | Combined Mode (Warning) |
|:---:|:---:|:---:|
| ![Home screen](screenshots/home.jpg) | ![Round timer work phase](screenshots/timer-work.jpg) | ![Combined mode warning phase](screenshots/combined-mode.jpg) |

## Phase colors & accessibility

Every phase is readable from 3–4 m away and uses a **color + icon + label**, tuned for red-green colorblind separation (OKLab ΔE ≥ 10 across protan, deutan, and tritan simulation):

| Phase | Color | Label | Meaning |
|-------|-------|-------|---------|
| Get ready | Grey `#37474F` | `GET READY` | Countdown before round 1 |
| Work | Teal green `#00796B` | `▶ WORK` | Main work period |
| Warning | Yellow `#F2C200` | `⚠ 30 SEC` | Final seconds of the round |
| Rest | Red `#D32F2F` | `❚❚ REST` | Recovery between rounds |

## Glove-friendly controls

- **Tap anywhere** while a session is running to **pause** (configurable in Settings to stop immediately).
- **Hold anywhere (~1 s)** to **end** the session right away.
- **Background safe:** Sessions keep running with the screen off via a foreground service with ongoing notification controls (**Pause / Resume / Stop**).
- **Auto-pause on calls:** Incoming phone or VoIP calls pause the session automatically until you resume.

## Built-in presets

### Round Timer presets
Format durations step in **5-second** increments (round length minimum `0:20`, rest `0:00–5:00`, warning `0:00–round length`, get-ready `0:00–0:30`).

| Preset | Format | Rest | Warning |
|--------|--------|------|---------|
| **Pro** | 3:00 × 12 | 1:00 | 0:30 |
| **Amateur** | 3:00 × 3 | 1:00 | 0:30 |
| **Women's pro** | 2:00 × 10 | 1:00 | 0:30 |
| **HIIT (Tabata)** | 0:20 × 8 | 0:10 | Off |

You can also save, rename, and delete your own custom timer presets.

### Punch Caller difficulty presets

| Preset | Mean gap | Min gap | Distribution | Pool | Combos |
|--------|----------|---------|--------------|------|--------|
| **Beginner** | 4.0 s | 2.0 s | Uniform | `1–4` | Singles only |
| **Intermediate** | 3.0 s | 1.0 s | Exponential | Full 10-punch pool | Up to 3 |
| **Advanced** | 1.8 s | 0.6 s | Exponential | Full 10-punch pool | Up to 4 |

### Combined presets
- **Amateur + Beginner**
- **Pro + Intermediate**
- **HIIT + Advanced**

## Punch numbering

Standard numbering for **Orthodox** (mirrors left/right punch names automatically in **Southpaw**):

| Call | Punch | Body variant |
|------|-------|--------------|
| `1` | Jab | `1B` |
| `2` | Cross / straight right | `2B` |
| `3` | Lead hook | `3B` |
| `4` | Rear hook | `4B` |
| `5` | Lead uppercut | — |
| `6` | Rear uppercut | — |

## Audio & music ducking

Timer bells and spoken callouts use `USAGE_MEDIA` so they still play when your phone is on vibrate, and request transient audio focus with ducking so background music lowers briefly instead of stopping.

See [habit-tracking.md](habit-tracking.md) for daily CSV habit tracking, [features.md](features.md) for the full feature list, or [architecture.md](architecture.md) for technical design details.
