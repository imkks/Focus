# Subagent Report (`ab04f57f`): Regain Focus, C68, Streak & Onboarding UI/Interaction Blueprint

**Subagent Role:** Regain Focus, C68 & Streak UI Mapper (`ab04f57f-e04c-4fe2-8f15-29ec83de1feb`)  
*(Note: Inspection stopped on request before reading deep internal Compose styling of `cs.1/d.e` pre-session body beyond its signature/sheets, `V5/e` individual schedule-card row sub-composable, and internal `gd.1/*` Compose tree beyond `gd/O` ViewModel and `ld/p0` Study Stats.)*

---

## Key UI/Interaction Nuances: Regain APK vs Focus (`/Users/krish/Developer/Regain/Focus/`)

| Area | Regain APK (Decompiled) | Focus (`Focus/` Kotlin/Compose) | Key UI/UX Gaps & Differences |
|---|---|---|---|
| **1. Active Focus Overlay (`FTOverlayActivity`)** | **`FTOverlayActivity`** (`V9/G0.f` -> `f6/o` portrait, `f6/f` landscape, `d6/L.a/b`) IS the dedicated full-screen Focus Timer Sanctuary; **`f_t_blocked_app_screen`** (`k4/j`) is a separate blocked-app overlay. Supports Portrait/Landscape orientation switching (`arrow_in_simple`), tap-to-show/hide controls (`ftoverlayportrait_show_controls` / `ftoverlaylandscape_show_controls` + `ft_landscape_controls_alpha`), `instrument_sans_bold` (`tnum`) timer, Rega ambient prompt (`raw/ft_rega_prompts.json`), `"Saving your session..."` state, and `Take a break` CTA. | **`FTOverlayActivity.kt`** is ONLY the blocked-app lock overlay (`"$shortAppName is blocked during focus"` + `Back to Focus`); active timer renders inside main-tab `FocusTimerScreen.kt` (`ActiveSanctuaryView`). Fixed portrait layout with persistent top pills, 276dp canvas dial ring, audio slider dock, and bottom dock. | Focus lacks: (1) landscape sanctuary mode + tap-to-hide ambient immersion; (2) scheduled end time display (`ZenModeUIModel.getSessionEndAtString()`); (3) separated blocked-app break hint (`'You can use the app during break'`) + `'Watch allowed channels'` CTA; (4) animated remote/Lottie/video themes with `themeHazeColors` (`overlay_color_rega`, `overlay_color_other`). |
| **2. Pre-Session Timer Setup & Friction** | Dual wheel picker (`lh/f.s`, `"%02d"`) with min-duration bounds (break 1–20m, long break 1–30m), Stopwatch `"0 -> ->"` + `drawable/infinity`, `raw/focus_pomodoro` Lottie, `Ultra Focus` toggle cards with `assets/c68/*.svg` icons & `'Students\' favorite feature'` + `ultra_heart.svg`, **Strict Mode swipe confirmation sheet** (`z6/j`: `'Turn on Strict Mode'` swipe pill + exam commitment headline + `'Maybe Later'`), and **End-Early friction modal** (`Ca/j1`: `'Giving up early?'` + `giving_up_early` art + `'Try Strict mode / No cheating till timer ends.'` banner + `'Stay focused'` vs `'Stop focusing'`). | Simple `StepperRow` (`+/- 5m`, `+/- 1m`, `+/- 1` round) inside `QuickFocusSetupView`, direct `NocturnalSwitch` toggles (no swipe commitment sheet), and inline `HoldToStopButton` (1400ms hold-to-give-up) + `"Finish"` button. Theme & Music pickers use basic `AlertDialog` `FlowRow` chips. | Focus replaces wheel pickers with steppers, replaces swipe-to-commit Strict sheet with an instant switch, replaces `'Giving up early?'` + `'Try Strict mode'` banner with a hold-to-stop pill, and removes Pro gates (per `UI_UX_STITCH_PLAN.md` intentional policy). |
| **3. Focus Ongoing Notification** | `FocusTimerNotificationService` (`ts/C0.smali` h/g/p) uses custom **RemoteViews** (`ft_notification_collapsed`, `ft_notification_expanded`) with native Android `Chronometer` (tick-free hardware countdown/countup) + `btn_play_pause` action button (hidden during `BREAK`), `'Break time is active'` / `'%1$s is active'` / `'%1$s yet to start'` / `'Timer paused'`. Plus `FTOverlayService` floating bubble (`'Focus session ongoing'`). | `FocusTimerNotificationService.kt` uses a standard `NotificationCompat.Builder` text notification polling every 1000ms (`"${mode.name} · $phaseLabel"`, `"Remaining/Elapsed..."`) with single Pause/Resume action. No floating bubble service. | Regain avoids 1Hz IPC notification churn via RemoteViews `Chronometer` and explicitly hides Play/Pause during Break state. |
| **4. After-Focus & Study Stamp Capture** | Banded progress copy (`W3/G`: `started`, 5% increments 5..95 with exam copy at 20/40/50/60/75, `100`, `over`), **14-step pitched SoundPool chime** (`W3/l0`: `after_focus_pip_00..13.m4a` + `study_ring_start_pop` / `land_chime` / `land_chime_full`) synced to ring fill + `raw/confetti`, plus `Productive` vs `Distracting` app breakdown during session, dedicated full-screen Stamp editor (`Vd/C.o`: retake/borderless toggle/filters/`MAX_CAPTION_LENGTH = 160`) into `'My Stamps'` book (`kd/U0` cover color/name settings). | `AfterFocusCelebrationModal` renders `RegaMascotVector(CHEERING)`, banded `AfterSessionResult` copy, Goal % / Total Focus cards, Progress bar, `#tag`, notes field, and inline 4-shape chips + `Take Photo`/`Pick Gallery` (`ORIGINAL` filter, `borderless=false` in modal; full filter/borderless options in Growth -> `StampsTab`). | Focus omits SoundPool `after_focus_pip_*` audio choreography, omits post-session `Productive` vs `Distracting` app breakdown, and separates Stamp styling/filters into `GrowthHostScreen`. |
| **5. C68 Schedules & Full-Screen Alarm** | **Schedule List (`V5/e`):** `drawable/c68_planner_glow` purple aura backdrop, horizontal `c68_schedule_scroll` cards, `'Suggested schedules'`. **Schedule Editor (`V6/r.c`, `le/n`, `zf/*`):** full-screen/sheet editor with `Name + Emoji + Color` BS, `FTUserTag` chip, `From -> c68_time_connector -> To` wheel pickers (past/same-time warnings), `Date` vs `Repeat` (`M-S` `c68_day_`), `Breaks` (`%1$d min · %2$d breaks`), per-schedule `Blocked apps`, `Alarm Reminder` toggle + `Change` + `Preview`, `Ultra focus` + strict lock duration choices (`4h/2d/5d/7d`) + showcase video pager (`Ca/c1`: `c68_feature_*.mp4`), `Description` (`/100`). **Full-screen Alarm (`C68AlarmActivity` `at/c.b`):** 6 character MP4 themes + `'Slide to Start timer'` swipe track (`V9/L.e`) vs `Snooze` / `Skip Session`. | **Schedule List (`SchedulesScreen.kt`):** vertical `LazyColumn` below `"Need focus right now?"` card; each `BentoCard` shows `streakCount`, `Strict` badge, switch, dotted `From -> To` canvas line, `M T W T F S S` circles, `Delete`, `Start now`. **Editor (`CreateScheduleDialog`):** simple `AlertDialog` with text fields for Hour/Min/Dur/Days (`"1,2,3,4,5"`), Strict & Block Launcher switches. | Focus has C68's dotted connector and weekday pills in the card list, but lacks: horizontal `c68_planner_glow` showcase/suggested templates, Name+Emoji+Color sheet, Break config, per-schedule app chooser, Alarm theme selector/preview (`Keep Going`, `Doggy`, `Naruto`, `Rocky`, `Study`, `I Always Win`), and full-screen `C68AlarmActivity` video + swipe-to-start UX. |
| **6. Study Goal, Streaks & Widgets** | **Goal Slider (`hd/a`):** dedicated full-screen slider (`60–720` min, `#83D65C` accent, `36sp/44sp` `instrument_sans_bold`). **Study Stats (`ld/p0`):** `Day \| Week \| Month` modes, `'Todays summary'`, `'Week goal %1$s'`, `'Daily avg'`, `'Sessions'` list, `'Tags'` breakdown, `'Edit Goal'`, `'Share progress'`, `'Add calendar to home'`. **Streaks (`md/W` + `Vd/G`):** calendar chips `'Streak'` / `'Goal'`, weekly/monthly freeze count strings (`'No freezes used in %1$s'`), `'Repair with a 30 min session'` (`Repair ends today/tomorrow/%1$s`), interactive day detail sheet (`Today counts` / `Not yet today` / `Streak day` / `Freeze used` / `Repaired` / `Missed`), `sound_manifest.json` multi-tier haptic waveforms (`kinetic`/`energy`/`playful`/`week-day1..7`), **10 tiered milestone notification themes (`3..1000`)** with custom deep gradients & `rega_milestone_*` panels, **Canvas/Bitmap `RegaGoalWidgetReceiverV1`** (`Pg/e`, `Pg/o`: 14 copy states + 11 Rega artwork bitmaps), small/medium `streak_widget_*.xml` RemoteViews, and Glance `StudyCalendarWidgetV1`. | **Home + `GrowthHostScreen.kt`:** Home has `StudyGoalRing` with `+15m/-15m` dialog & upcoming schedule strip. `StreaksTab` shows hero card (`currentStreak`, `Best`, 64dp `RegaMascotVector`), freezes badge, repair badge, `-15m/+15m` Daily Study Goal stepper, **14-day circle strip** (not full month `Streak \| Goal` calendar), and dynamic launcher icon controls. `FocusWidgets.kt` uses a single generic XML `widget_focus_card.xml` (`title`/`metric`/`subtitle`/`ProgressBar`). | Focus implements Regain's exact 14-state widget state machine (`StudyGoalWidgetStateEngine.kt`) and 732-row `AICoach.db` + 2-freeze/3-day-repair streak math, while visually simplifying Regain's bitmap Rega widget, month `Streak \| Goal` calendar, Study Stats `Day/Week/Month` dashboard, Goal slider, `sound_manifest.json` haptics, and 10 milestone notification themes (`3..1000`). |

---

## Pillar 1: Focus Timer & Sanctuary (`feature_focus_timer`, `FTOverlayActivity`, `ft_notification_*`)

### 1. Pre-Session Setup (`f_t_start_screen`, `cs.1/d.smali`, `lh.1/f.smali`, `FocusTimerConfig.smali`)
- **Modes (`Q3/EnumC1733p.java:22-25`):** `TIMER` (`'Timer'`), `STOPWATCH` (`'Stopwatch'`), `POMODORO` (`'Pomodoro'`).
  - Pomodoro phase enums (`Q3/s0.java`): `FOCUS` (`'Focus Time'`, `0x7f130c23`), `SHORT_BREAK` (`'Short Break'`, `0x7f130c26`), `LONG_BREAK` (`'Long Break'`, `0x7f130c25`).
- **Config Defaults (`FocusTimerConfig.smali:305-525`):** `id=1`, `defaultFocusDuration = 1,500,000 ms` (`25m`), `lastSelectedMusic = NO_SOUND`, `lastSelectedMode` (ordinal 1), `lastTimerBreakDurationInMillis = 300,000 ms` (`5m`), `lastTimerBreaksAllowedCount = 1`, `lastStopwatchBreakDurationInMillis = 300,000 ms` (`5m`), `lastStopwatchBreaksAllowedCount = 1`, all 6 Ultra toggles `false`, `lastPomodoroFocusDurationInMillis = 1,500,000 ms` (`25m`), `lastPomodoroShortBreakDurationInMillis = 300,000 ms` (`5m`), `lastPomodoroLongBreakDurationInMillis = 600,000 ms` (`10m`), `lastPomodoroRoundsPerCycle = 3`.
- **Duration Picker (`f_t_time_picker_b_s`, `lh.1/f.smali`):** Vertical snap wheel formatted `"%02d"` with prompts `'Set duration for your focus session.'`, `'Set break duration (1-20 minutes).'`, `'Set break duration (1-30 minutes).'`. Stopwatch displays `Total duration` `"0 -> ->"` with `drawable/infinity` and `Break` row (`No breaks` / `%d breaks`). Pomodoro adds `raw/focus_pomodoro` Lottie + Focus / Short Break / Long Break / rounds pickers.
- **Tag Selector (`FTUserTag`):** Tag pill opens chooser/creator (`add_tag_b_s` via `A7/e2` / `B0/i`), falls back to `'Untagged'` when null.
- **Soundscape Catalog (`Q3/I.smali`, `Q3/n0.1.smali`, `Q3/B0.smali`), remote base `https://puraa.regainapp.ai/focus-music/*.mp3`:**
  - `FOCUS_MUSIC` (`'Focus Music'`, free): `NO_SOUND` (`'No music'`), `LOFI_BEATS` (`'Lofi Beats'`), `DEEP_FOCUS_AMBIENCE` (`'Deep Focus Ambience'`), `RAIN_FOCUS_AMBIENCE` (`'Rain Focus Ambience'`), `CAFE_JAZZ` (`'Cafe Jazz'`).
  - `SCIENCE_BACKED_MUSIC` (`'Science-Backed Music'`, Pro-gated on `WHITE_NOISE` & checked across group): `WHITE_NOISE` (`'White Noise'`), `BROWN_NOISE` (`'Brown Noise'`), `PINK_NOISE` (`'Pink Noise'`), `BINAURAL_MUSIC` (`'Binaural - Music'`), `BINAURAL_BIRD_RAIN` (`'Binaural - Birdsong + Rain Ambience'`), `BINAURAL_BIRD_BROOK` (`'Binaural - Birdsong + Brook Ambience'`).
- **Backdrop Themes (`UserThemesResponse` / `UserThemeCategory` / `UserAvailableTheme`):** Default `'Aurora'` (`drawable/aurora`); remote categories provide `imageUrl`, `videoUrl` (`https://api.regainapp.ai/img?...size=large`), `isProThemeForUser`, and `themeHazeColors` (`overlay_color_rega`, `overlay_color_other`).
- **Ultra Focus & Strict Commitment (`V4/c.smali`, `z6.1/j.smali`):**
  - `'Ultra Focus Settings'`: `ultra_strict` (`'Strict mode'` — `'You cannot quit till timer ends'`), `ultra_youtube` (`'YouTube Study Mode'`), `ultra_browser` (`'Browser Study Mode'`), `ultra_uninstall` (`'Uninstall Protection'` — `'Cannot uninstall Regain app'`), `ultra_notifications` (`'Block Notifications'` — `'Block notifications from apps'`), `ultra_home` (`'Block home screen'`), plus `'Students\' favorite feature'` + `assets/c68/ultra_heart.svg` and allowlisted app chooser (`f_t_allowed_app_chooser` / `Vd/E.e`).
  - Strict Mode Swipe Confirmation BS (`z6.1/j.smali`): `strict_sheet_lock` + `strict_sheet_rega`, title `'Do you commit to focus strictly for your %1$s exam?'` (or generic `'Do you commit to focus strictly?'`), swipe pill `'Turn on Strict Mode'` (`strict_mode_sheet_swipe_track`/`thumb`), secondary `'Maybe Later'`.
  - Primary CTA: `'Start Focus Now'`.

### 2. Active Focus Session (`FTOverlayActivity`, `FocusTimerNotificationService`, `FTOverlayService`)
- **Overlay Screen (`V9/G0.f` -> Portrait `f6.1/o.smali`, Landscape `f6.1/f.smali`, `d6.1/L.smali`, `Kw/h.k`, `V9/E0.e`):**
  - **Typography:** Timer uses `font/instrument_sans_bold` (`0x7f090005`) with `fontFeatureSettings="tnum"`.
  - **Portrait:** Backdrop (`Yq/e.l`), tap canvas toggles `ftoverlayportrait_show_controls`. Top bar (`Kw/h.k`), center timer dial (`V9/E0.e` / `d6/L.a`) showing mode/phase label (`Timer`, `Stopwatch`, `Focus Time`, `Break time`, `Short Break`, `Long Break`), countdown/elapsed digits, status (`Time remaining`, `Time focused`, `Paused`, `Yet to start`), scheduled end string (`ZenModeUIModel.getSessionEndAtString()`), Tag chip, Rega prompt (`raw/ft_rega_prompts.json`), `Take a break` CTA, Deep Focus quick toggles (`V4/j.e`: `onBlockPhoneLauncherClicked`, `onDisableEndSessionClicked`, lock-me-in dialog), and `'Saving your session...'` spinner on completion.
  - **Landscape:** `ftoverlaylandscape_show_controls` with `"ft_landscape_controls_alpha"` fade, large timer + status + bottom controls (`d6/L.b`) + `drawable/arrow_in_simple` collapse toggle.
- **Ongoing Notification (`ts.1/C0.smali` h/g/p):** Channel `"Focus Timer"`, ID `0x3e9`, category `"progress"`, `VISIBILITY_PUBLIC`, `ongoing=true`. Uses `RemoteViews` (`ft_notification_collapsed`, `ft_notification_expanded`) with `Chronometer` (countdown/countup) + `btn_play_pause` (`FT_PAUSE_ACTION` / `FT_RESUME_ACTION` via `FTNotificationReceiver`, hidden during `BREAK`), states: `'Break time is active'`, `'%1$s is active'`, `'%1$s yet to start'`, `'Timer paused'`.
- **Floating Bubble (`FTOverlayService.smali`):** Persistent notification `'Focus session ongoing'` / `'All your distractions are blocked'`, `default_bubble_style`, recreates bubble view cleanly on expand/minimize.
- **Friction & Interruption Modals:**
  - `f_t_end_timer_b_s` / `f_t_giving_up_early_b_s` (`Ca/j1.smali`, `lk.1/b.b`): Title `'Giving up early?'`, `drawable/giving_up_early`, banner `'Try Strict mode'` / `'No cheating till timer ends.'` (`ft_giving_up_early_try_strict_banner`), primary CTA `'Stay focused'`, secondary CTA `'Stop focusing'` (`ft_giving_up_early_stop_focusing`). Pomodoro strict guard alerts: `'You cannot end session during focus. Are you sure?'` / `'You can end only during breaks'`.
  - `f_t_blocked_app_screen` (`k4.1/j.smali`): `ds_ic_prohibit` + blocked app icon, `'%1$s is blocked\nduring %2$s %3$s'` (or `'%1$s is blocked\nduring focus'`), `'You can use the app during break'`, Rega animation (`Llk/h;->l`), `'Stay in Focus'` button + optional `'Watch allowed channels'`.

### 3. Post-Session Summary & Study Stamp (`W3/G`, `W3/l0`, `Vd/C.o`, `kd/N0`, `kd/U0`, `StudyStamp`)
- **`after_focus_flow_screen` (`W3/G`):** Progress bands drive copy + confetti + SoundPool:
  - `started`: `'You've started'` / `'That's the hardest part'`
  - `5..95` in 5% increments (with `{exam}`-aware variants at 20/40/50/60/75)
  - `100`: `'Ranks are built on days like this'` / `'Today's goal is complete'`
  - `over`: `'You hit your century and you're still going'` / `'%1$d%% not out'`
  - Plays `after_focus_pip_00..13.m4a` + `study_ring_start_pop` / `land_chime` / `land_chime_full` (`W3/l0`) alongside `raw/confetti`.
  - Displays `'Focus goal %1$s'`, `'Focus time'` / `Total focus`, `Productive` vs `Distracting` app usage breakdown, Tag selector (`ds_ic_tag`), Reflection note input (`ds_ic_text_align_left`), `Save` / `Continue` / `Delete`.
- **`StudyStamp` (`StudyStamp.smali`, `Vd/C.o`, `kd/N0`, `kd/U0`):** `MAX_CAPTION_LENGTH = 160` (`0xa0`), `BORDERLESS_SUFFIX = ":borderless"`, fields `(id, sessionId, sessionStartMs, epochDay, fileName, caption, filter, shape, remoteKey)`. Editor actions: `'Save stamp'` / `'Save changes'` / `'Retake photo'` / `'Cancel'`; stored in `'My Stamps'` book (`Book settings` in `kd/U0`: `'Cover name'`, `'Cover'` color).

---

## Pillar 2: Schedules / C68 (`feature_c68`, `C68AlarmActivity`, `assets/c68/`)

- **Schedule Planner List (`V5/e.smali` `e`):** `Focus Schedules`, purple aura `drawable/c68_planner_glow`, horizontal `c68_schedule_scroll` list (`onOpenSchedule`, `onToggle`, `onProgress`, `onCreate`), plus `'Suggested schedules'` (`onSuggestion`).
- **Create/Edit Schedule Editor (`V6/r.smali` `c`, `le/n.l`, `zf/*`, `Pf/g`, `nt/a.s`, `Ca/c1`, `of.1/c`):**
  - `New Schedule` / `Edit Schedule` with `Name + Color + Emoji` bottom sheet (`onName`, `onEmoji`), `FTUserTag` selector (`onTag`), `From` -> `drawable/c68_time_connector` -> `To` wheel pickers (validation `'Selected time is in the past. Choose a future time.'` / `'Start time and end time cannot be same'`), `Date` (one-time) or `Active days` M–S circular selector (`onDays`, `c68_day_`, `la/m`), `Breaks` (`'No breaks'` / `'%1$d min · %2$d breaks'`).
  - `Blocked apps` card (`c68_blocked_apps_glow`, `assets/c68/blocked_apps_shield.svg`, `'%1$d apps'`, `ds_ic_caret_right`).
  - `Ultra focus` card (`'Achieve non stop focus'`, `'PRO'`, `assets/c68/ultra_focus_bolt.svg`, `'Students\' favorite feature'` + `ultra_heart.svg`, switches with `assets/c68/ultra_{strict,youtube,browser,uninstall,notifications,home}.svg`, strict lock duration options `4 hours`, `2 days`, `5 days`, `7 days`, and horizontal feature video pager `Ca/c1` playing `c68_feature_{youtube,uninstall,strict,notifications,shorts}.mp4`).
  - `Alarm Reminder` switch + current alarm theme + `'Change'` + `'Preview'`; `Description` (`/100`); `Save`.
- **Full-Screen Alarm (`C68AlarmActivity`, `at/c.b`, `W2/b.1`, `V9/L.e`, `T2/a.1`, `T2/H`, `T2/D`):**
  - 6 character MP4 alarm themes (`Keep Going`, `Doggy`, `Naruto`, `Rocky`, `Study`, `I Always Win`) with `assets/c68/alarm_selected.svg`, AudioFocus management (`T2/H`), time range `'%1$s to %2$s'`, swipe pill (`'Slide to Start timer'`, `c68_slide_track`/`thumb`), `Snooze`, and `Skip Session` (`'You\'ll lose your streak if you skip session'` warning). Notification channel `'Schedule alarms'` exposes `'Start focus'`, `'Snooze'`, `'Skip Session'`.

---

## Pillar 3: Study Goal, Streaks, Widgets & AI Coach (`feature_study_goal_home`, `AICoach.db`, `assets/study_streak/`, `rega_*`)

### 1. Daily Study Goal Slider & Study Stats (`hd.1/a.smali`, `ld.1/p0.smali`)
- **Goal Setup/Edit Slider (`set_daily_study_goal_screen`, `hd/a.smali`):**
  - Header `'Daily focus goal'` / `'Set daily focus goal'`, range `60` min (`0x3c`) to `720` min (`0x2d0`), `36sp/44sp` `instrument_sans_bold` readout, CTA `'Save'`.
  - Exact observed hex palette: `#0D0D0D` background, `#83D65C` green accent, `#FCFFFA` primary text, `#888A87` muted text, `#0DFFFFFF` subtle card/track fill.
- **Study Stats / Calendar Dashboard (`ld/p0.smali`):**
  - Segmented views: `'Day'`, `'Week'`, `'Month'`.
  - Top bar & header actions: `'Back'` (`ds_ic_arrow_left_simple`), `'Help'` + `ds_ic_feedback`, `'This month'`, `'Edit Goal'` (`ds_ic_pencil_filled`), `'Share progress'` (`study_stats_share_chip`), `'Add calendar to home'` (`ds_ic_calendar`).
  - Body metrics & sections: `'Today'` / `'This week'` (`'%1$s - %2$s'`), `'Todays summary'`, `'Week goal %1$s'`, `'Daily avg'`, `'Sessions'` (filter `'All'`, empty `'No sessions yet'`), `'Tags'` (`'Untagged'` fallback).

### 2. Streak Screen, Day States, Milestones & Haptics (`md.1/W.smali`, `Vd/G.smali`, `assets/study_streak/sound_manifest.json`)
- **Streak Screen (`md/W.smali`):**
  - Calendar toggle chips: `'Streak'` | `'Goal'`.
  - Freeze counter header: `'%1$d of %2$d this week · Resets Monday'` or `'0 left this week · Resets Monday'`; period summary `'No freezes used in %1$s'` / `'No freezes used that week'` + plurals.
  - Streak repair banner: `'Repair with a 30 min session'` + `'Repair ends today'` / `'Repair ends tomorrow'` / `'Repair ends %1$s'`.
  - Day detail copy states:
    - Today completed: `'Today counts'` / `'Your %1$s session made day %2$d'` (`'Day %1$d'`)
    - Today pending: `'Not yet today'` / `'A 5 min session counts it'`
    - Past counted: `'Streak day'` / `'Day %1$d'`
    - Past frozen: `'Freeze used'` / `'Your streak was kept'`
    - Past repaired: `'Repaired'` / `'A 30 min session brought it back'`
    - Past missed / none: `'Missed'` / `'No streak day'`
- **10 Tiered Milestone Themes (`Vd/G;->B(I)` -> `LKn/b;`):** Each milestone maps `(title, panel_drawable, color_top, color_deep, rega_drawable, rings_drawable)` for rich streak notifications (`streak_notif_*`):
  - `3`: `#108e64` -> `#0a3948` · `'3 days of study.'` · `rega_milestone_3` + `streak_milestone_panel_3` + `rings_1`
  - `7`: `#0e815a` -> `#082f3a` · `'A week of study.'` · `rega_milestone_7` + `streak_milestone_panel_7` + `rings_2`
  - `14`: `#0d7351` -> `#06242d` · `'2 weeks of study.'` · `rega_milestone_14` + `streak_milestone_panel_14` + `rings_3`
  - `30`: `#1e70b8` -> `#161674` · `'A month of study.'` · `rega_milestone_30` + `streak_milestone_panel_30` + `rings_1`
  - `50`: `#1c68ab` -> `#131367` · `'50 days of study.'` · `rega_milestone_50` + `streak_milestone_panel_50` + `rings_2`
  - `100`: `#1a609e` -> `#11115a` · `'100 days of study.'` · `rega_milestone_100` + `streak_milestone_panel_100` + `rings_3`
  - `200`: `#c15a15` -> `#791122` · `'200 days of study.'` · `rega_milestone_200` + `streak_milestone_panel_200` + `rings_1`
  - `365`: `#b35414` -> `#6c0f1e` · `'A year of study.'` · `rega_milestone_365` + `streak_milestone_panel_365` + `rings_2`
  - `500`: `#a54d12` -> `#5e0d1a` · `'500 days of study.'` · `rega_milestone_500` + `streak_milestone_panel_500` + `rings_3`
  - `1000`: `#974711` -> `#510b17` · `'1,000 days of study.'` · `rega_milestone_1000` + `streak_milestone_panel_1000` + `rings_4`
  - Freeze notification: `'A freeze has your back tonight'` / `'Study %1$d min instead and make it day %2$d.'` Across channels: `wins`, `freeze`, `first`, `nudge` (8 pm), `worried`, `last_chance` (35m before midnight), `countdown` (live to midnight), `milestone_small`, `milestone_big`, `milestone_epic`, `quiet`.
- **Streak Audio & Haptics (`assets/study_streak/sound_manifest.json`):** Vibration `[at_ms, amp]` choreography for `kinetic-1..4`, `energy-1..4`, `playful-1..4`, `week-day1..7` + `freeze-*` one-shots, with gain curve `[-1.6, -1.2, -0.8, -0.4, 0, 0, 0]`.
- **Home-Screen Widgets:**
  - `streak_widget_small.xml` & `streak_widget_medium.xml`: Rega mood illustration + flame icon + bold streak number + status line; medium adds 7-day strip (`label_0..6`, `day_0..6`).
  - `StudyCalendarWidgetV1.smali`: Jetpack Glance widget (`SizeMode.Exact`) querying current month `YearMonth.now()` daily focus totals vs goal per epoch day.
  - `rega_goal_widget.xml` (`RegaGoalWidgetReceiverV1.smali` + `Pg/e` / `Pg/o`): Canvas/Bitmap rendered widget (`instrument_sans_semibold`/`medium`, `createBitmap`), 14 copy states (`rega_goal_widget_line_*` e.g. `'In the zone'`, `'Set a goal'`, `'First focus?'`, `'25 minutes?'`, `'Missed you!'`, `'Rest well'`, `'Last hour!'`) paired with 11 Rega art drawables (`rega_goal_widget_{rain,sleepy,cheering,wilting,clock,pleading,focusing,writing,reading,fresh,wave}`), `'of %1$s'` / `'no goal'`, click actions `start_focus` / `card` + `REGA_GOAL_WIDGET_REFRESH`.

### 3. AI Coach / Rega (`AICoach.db`, `AICoachActionData`, `G0/e`, `G0/a`)
- **`AICoach.db` (`AICoachResponseData`):** Columns `(gpt_model, app_id, app_type, usage_minutes_bucket, time_of_day_bucket, ai_response, category, action_json)`. Categories include `casual`, `encouragement`, `joke`, `facts`, `small_action_reminders`, `action`.
- **`AICoachActionData` (`{link, text, type}`):** Supported action types are `notes_app`, `todo_app`, `meditation_app`, `reading_app`, `music_app`, `calling_app` (formatted via `AICoachActionTypeMappedAppIds` into `"Open {app_name}"`) and `wordle` (`"Play Wordle"`).

---

## Pillar 4: Onboarding & Guided Permissions (`feature_onboarding`, excluding sign-in/paywall)

1. **Exam / Goal Selection (`exam_selection_screen`, `preparing_for_exam_screen`, `lc.1/C`, `ll.1/f`):**
   - Question `'Are you preparing for any exam?'` -> searchable exam picker backed by `assets/onboarding/exam_search_in.json` (`id`, `n`, `c`, `a` aliases, `p` popularity, `f` full name; e.g. `neet-ug`, `class-12`, `jee-main`, `upsc`, etc.) + `'Others'` custom input (`'Type the exam name...'`).
2. **Usage Comparison Variant A (`o_b_usage_screen__variant__a`, `ya.1/*`, `za.1/*`, `le.1/v.a`):**
   - Multi-page swipeable/tap flow (`Page0..Page9`, `ob_va_page_1..14`) with distracting app icon grid (`page_4_icon_*`), red/green atmospheric glow states, and `raw/schedules` Lottie.
3. **Interactive Book Story (`ob_book_story_*`, `T9/n.smali`):**
   - Uses `ob_book_story_cover`, `ob_book_story_open`, `ob_book_story_open_marked`; Canvas particle animation contrasting time filling `'your book'` vs `'Regain blocks reels'`, CTA `'Block my reels'`, exam countdown `'days to %1$s'`.
4. **Interactive Hammer Simulation (`A7/m0.1`, `assets/ob_hammer/scene.html`):**
   - Embedded Three.js r128 WebGL 3D scene (`window.Hammer = { start, setLayout, setSound, reset }`) smashing distractions vs study goal, WebAudio SFX (`pop`/`win`/`boing`/`fanfare`/`twinkle`), vibration `buzz([30, 40, 90])`, JS bridge callback `emit("won")`.
5. **Before / After Visualization (`after_permission_screen`, `w0.1/a.smali`):**
   - Displays `0x7f120374` (`raw/with_without_regain_graph` / `before_after_regain.lottie`) comparing baseline vs focused outcomes.
6. **Guided Permission Setup & PiP Tutorial (`o_b_permission_screen` `lt.1/d.h` + `qa.1/*`, `PermissionStepsOverlayActivity` `V9/G0.m` + `Z/A.smali`):**
   - Privacy-first framing (`privacy_first_all_permissions_title` + 4 trust points + `'You can remove this permission any time.'` + `ob_bg_green_glow_top`).
   - Step-by-step OEM-specific permission tutorials & PiP verification (`AppOpsManager.checkOpNoThrow("android:picture_in_picture")`): streams OEM guide MP4s (`https://puraa.regainapp.ai/regain-permission-videos/*-{tutorial,pip}.mp4` for `redmi`, `poco`, `oneplus`, `realme`, `samsung`, `vivo`) with bundled Lottie fallbacks (`accessibility_permission.lottie`, `accessibility_permission_redmi.lottie`, `accessibility_permission_samsung.lottie`, `xiaomi_display_over_other_apps.lottie`).
