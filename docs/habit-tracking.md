# Habit Tracking (CSV)

Sholto includes lightweight, manual-only daily habit tracking for your shadow-boxing goal. Your log lives in a single RFC 4180 CSV file that you choose via Android's Storage Access Framework (SAF), so you — or an AI agent like Gemini — can read, analyze, and edit it directly.

| Home strip | Calendar | Day Editor |
|:---:|:---:|:---:|
| ![Home habit strip](screenshots/home.jpg) | ![Habit calendar](screenshots/habit-calendar.jpg) | ![Day editor bottom sheet](screenshots/habit-editor.jpg) |

## Features

- **Manual-only:** Workouts are never auto-logged. Toggle **Today** right from the Home screen or tap any day on the calendar.
- **Edit past days:** Forgot to check off yesterday? Tap any past date to toggle it done/not done and add an optional note.
- **Streak indicator:** The flame icon on the Home strip turns **red** when your streak is active and stays muted when inactive. If today isn't checked yet, the current streak counts back from yesterday so it doesn't look broken before you train.
- **Year progress:** Tracks completed days against your goal year (`365`, or `366` in leap years).
- **Share straight to other apps:** Use the **Share** button in the footer card to send `sholto-habits.csv` to Gemini, Drive, email, or a notes app.

## Setup

1. Tap the **Shadow Boxing** strip on the Home screen (or open **Settings → Habit tracking**).
2. Tap **Create sholto-habits.csv** (or **Open existing CSV** if you already have one).
3. Choose an accessible folder — for example **`Documents/Sholto/`**, **Google Drive**, or a **Syncthing** folder.
4. Sholto persists read/write permission across restarts. Uninstalling the app never deletes your file.

## CSV format (`sholto-habits.csv`)

```csv
date,habit,done,note
2027-01-01,shadow-boxing,true,
2027-01-02,shadow-boxing,true,"20 min footwork, felt sharp"
2027-01-03,shadow-boxing,false,Rest day
2027-01-04,shadow-boxing,true,"Worked on ""slip and counter"" drills"
```

### Column specification

| Column | Required | Description |
|--------|----------|-------------|
| `date` | Yes | ISO-8601 local date (`YYYY-MM-DD`). |
| `habit` | Yes | Habit slug (`shadow-boxing` by default). |
| `done` | Yes | Written canonically as `true`/`false`. Reading also accepts `yes`/`no` and `1`/`0` (case-insensitive). |
| `note` | No | Optional free text, quoted per RFC 4180 when containing commas, newlines, or quotes (`""`). |

### Extensibility

- **Multiple habits:** The schema is keyed by `(date, habit)`. Adding another habit later (e.g. `jump-rope`) needs no migration:
  ```csv
  2027-01-05,shadow-boxing,true,
  2027-01-05,jump-rope,true,10 minutes
  ```
  Sholto only edits `shadow-boxing` rows and **preserves rows for all other habits untouched**.
- **Extra columns:** Columns are matched by header name (order doesn't matter). Any extra columns added by you or a script/agent are preserved on write.
- **Compact storage:** Absent rows count as not done. Toggling a day off removes the row if `note` is empty; rows with notes are kept with `done=false`.
- **Sort order:** Always written sorted by `date`, then `habit`.

## Safe external editing

You can edit `sholto-habits.csv` in a text editor, Google Sheets, or with an AI agent while using Sholto:

- Sholto re-reads the file whenever the app returns to the foreground (`ON_RESUME`) and performs a **read-modify-write** before every save.
- If a manual or agent edit introduces a syntax error (missing column, bad date, unclosed quote), Sholto displays an error banner and **refuses to overwrite** your file so no data is lost.

### Example prompt for Gemini / AI agents

> Here is my `sholto-habits.csv` shadow-boxing log. Summarize my consistency this month, highlight my longest streak and any missed days, and mention patterns from my notes. If I ask you to update a day, keep the `date,habit,done,note` header, ISO dates (`YYYY-MM-DD`), and RFC 4180 quoting.
