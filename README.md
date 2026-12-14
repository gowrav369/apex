# Apex — Open-Source Productivity Workspace & Accountability System

[![License: MIT](https://img.shields.io/badge/License-MIT-emerald.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%20(Kotlin%20%2B%20Jetpack%20Compose)-6366F1.svg)](#tech-stack)

**Apex** is a free, open-source, local-first Notion alternative for Android paired with a transparent productivity scoring engine, a daily task spreadsheet with completion circles, real-time accountability alerts, and an optional Gemini AI accountability coach.

---

## Core Modules

- **Today Dashboard** — Greeting, live Productivity Score (0–100, A–F) with transparent breakdown, Daily Task Spreadsheet with tap-to-complete circles, Live Next Action suggestion, Top-3 Priorities, Daily Habits checklist, mini Focus Timer, and Hourly Time-Block schedule.
- **Tasks (Spreadsheet, List, Kanban & Calendar)** — Responsive daily task spreadsheet with completion circles beside every task, inline quick-add rows, priorities (`P1–P4`), custom categories, due dates/times, estimates, subtasks, recurrence, goal linking, search, and filters.
- **Goals** — Yearly, Quarterly, Monthly, and Weekly goals with measurable targets, milestones, deadlines, linked tasks, automatic progress %, and On Track / At Risk / Behind status tracking.
- **Habits** — Daily and weekly habits with streak counters, best streak tracking, and an interactive 14-day completion calendar.
- **Focus Timer** — Adjustable Pomodoro presets (15m–90m), task attachment, session logging, and daily deep-focus target progress.
- **Notes & Daily Journal** — Markdown notes with folders, `#tags`, pinning, and search, plus a structured Morning Plan (Top 3 priorities + intention) and Evening Review (wins, failures, lessons, energy, mood) that contributes directly to your daily score.
- **Activity Log** — Automatically timestamps every workspace action (tasks, focus sessions, habits, notes, goals, reviews) into a searchable timeline used for analytics and coaching.
- **Transparent Productivity Score (0–100)**
  - `40%` Priority-weighted task completion
  - `25%` Deep focus minutes vs. daily target
  - `20%` Daily habits completed
  - `10%` Morning plan + Evening review completion
  - `+5%` Discipline bonus (zero overdue & zero postponed tasks)
  - Up to `-15` penalty for overdue tasks and repeated postponing
- **AI Judge / Coach (Gemini via Firebase AI Logic)** — Computes metrics locally and sends only a compact JSON telemetry summary (never private journal prose unless opted in under Settings). Supports **Judge My Day**, **Weekly Review**, and **Monthly Review** in *Gentle*, *Honest*, or *Brutal* strictness modes, with saved review history and automated end-of-day prompts.
- **Alerts Engine** — Minute-by-minute accountability checks (task due soon, overdue tasks, unfinished Top-3 priorities near EOD, habit streak at risk, goal at risk, focus target behind, work-hours inactivity, morning/evening journal reminders) delivered via in-app toast, Notification Center, and Android notifications.
- **Analytics** — Weekly (7d) and Monthly (30d) comparison KPIs with period-over-period `%` deltas, score trend line chart, tasks-per-day bar chart, focus-minutes area chart, time-per-category donut chart, 28-day GitHub-style activity heatmap, and peak productive hours breakdown.
- **Local-First Storage & JSON Backup** — All workspace data is stored locally via a single `StorageService` abstraction with one-click **Export / Import JSON** backup and restore, plus first-launch demo data with a **Clear Demo Data** option.
- **Notion-Style UX** — Collapsible navigation sidebar, dark mode by default with light mode toggle, and a `⌘K` Command Palette for instant navigation and task creation.

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material Design 3
- **Architecture:** MVVM (`ViewModel` + `StateFlow`) with single-source local persistence (`StorageService` + Gson)
- **AI Integration:** Firebase AI Logic (`Firebase.ai`) + Firebase App Check
- **Testing:** JUnit 4 + Robolectric

---

## Getting Started (Contributors & Self-Hosting)

1. **Clone the repository**
   ```bash
   git clone https://github.com/<your-username>/apex.git
   cd apex
   ```

2. **Open in Android Studio** (Ladybug / Meerkat or newer with JDK 17+).

3. **Configure Firebase AI Logic (Optional — only needed for AI Coach)**
   - The app runs 100% offline/local-first out of the box, with a graceful local fallback if AI is unavailable.
   - To enable live Gemini AI coaching on your own Firebase project, create a Firebase project in the [Firebase Console](https://console.firebase.google.com/), enable **Firebase AI Logic (Gemini Developer API)** and **App Check**, and replace `app/google-services.json` with your project's configuration file.
   - Do **not** commit personal API keys or private signing keystores.

4. **Build & Test**
   ```bash
   ./gradlew :app:assembleDebug
   ./gradlew :app:testDebugUnitTest
   ```

---

## Contributing

Contributions, bug reports, and feature ideas are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

## License

Apex is released under the [MIT License](LICENSE).
