# Subagent Report (`47636b63`): Focus Timer, Schedules & Music Parity Audit (Regain vs Focus)

**Subagent Role:** Focus Timer, Schedules & Music Parity Auditor (`47636b63-de65-45d6-a7f3-29003bdfcaa0`)  
> Paths prefixed `/Focus/...` refer to `/Users/krish/Developer/Regain/Focus/...`; paths prefixed `/regain-smali/...` and `/regain-decompiled/...` refer to `/Users/krish/Developer/Regain/regain-smali/...` and `/Users/krish/Developer/Regain/regain-decompiled/...`.

---

## A. Features & Components Completely Missing in Focus

### 1. Focus Timer, Stopwatch, Pomodoro, Stats & Guards
1. **Productive-App-Based Inactivity Tracking**:
   - **Regain**: `CheckFTInactivity` (`/regain-smali/smali/E1/i.1.smali:366-897`) resolves installed apps tagged `PRODUCTIVE` (`LB1/a;->Z` = `"productive"`, `/regain-smali/smali/B1/a.smali:92-100`) and queries `EventData` (`WHERE app_id IN (...) AND event_type IN (1, 2) ORDER BY usage_timestamp DESC LIMIT 1`).
   - **Focus**: Has no productive-app `EventData` inactivity check; only reads Focus's own `focus_timer_events` (`/Focus/app/src/main/java/com/focus/app/core/focus/LocalFocusRepository.kt:499`).
2. **Inactivity Auto-Pause Notification & 1-Tap Resume**:
   - **Regain**: `/regain-smali/smali_classes3/Yh/c1.smali:2511-4027` posts a notification (`id = 1102` / `0x44e`, channel `"FT_INACTIVITY"`) with a `"Resume timer"` (`FT_RESUME_ACTION`) action button and stops/pauses music via `MediaPlayerService`.
   - **Focus**: `FocusAlarmReceiver` (`/Focus/app/src/main/java/com/focus/app/core/focus/FocusAlarmReceiver.kt:48-56`) only posts a generic alert (`ALERT_NOTIFICATION_ID = 1003`, `"Focus session auto-paused after inactivity."`) with **no Resume action button**, and `pauseSession()` (`LocalFocusRepository.kt:397-409`) never pauses `FocusMusicService`.
3. **Timer / Pomodoro Sound Effects & After-Focus PIP SoundPool**:
   - **Regain**: Plays `res/raw/focus_session_start.mp3` (`0x7f12005c`, `/regain-smali/smali_classes3/Pm/B.smali:253`), `res/raw/focus_break_start.wav` (`0x7f120056`, `Pm/B.smali:6045`), and `res/raw/focus_timer_end.mp3` (`0x7f12005d`, `/regain-smali/smali/c6.1/Q3.smali:31416`); raw assets also include `focus_schedule_start_sound.mp3` & `focus_mode_end_sound.mp3`.
   - **Focus**: Zero sound effect playback on session start, break start, or timer completion.
4. **`FT_HEARTBEAT` Periodic Alarm**:
   - **Regain**: Schedules periodic `"FT_HEARTBEAT"` alarms (`use_case/Q2.smali`, handled in `d.1/i.1.smali:163,365`).
   - **Focus**: `PomodoroEngine.heartbeatRequestCode(sessionId)` (`/Focus/app/src/main/java/com/focus/app/core/focus/PomodoroEngine.kt:148-150`) is defined, **never scheduled** anywhere in `FocusAlarmScheduler` (`/Focus/app/src/main/java/com/focus/app/core/focus/FocusAlarmScheduler.kt:52-92`).
5. **Clock-Tamper End Notification**:
   - **Regain**: `TimeChangedReceiver` -> `DetectTimeChangeAndAdopt` (`/regain-smali/smali_classes4/Vt/c.smali:6966-7757`) ends active sessions and posts `"Focus Session Ended"` / `"Your Focus session ended since the clock time was changed"`.
   - **Focus**: `TimeChangedReceiver` (`/Focus/app/src/main/java/com/focus/app/core/monitor/receivers/TimeChangedReceiver.kt:30`) calls `endActiveSessionOnClockTamper()` (`LocalFocusRepository.kt:622-625`) silently with no notification.
6. **Tutorial / Onboarding 60s Floor & Per-Mode Config Persistence**:
   - **Regain**: `FocusTimerConfig` (`/regain-smali/smali/ai/blox100/feature_focus_timer/domain/model/FocusTimerConfig.smali:74-138`) persists **separate** defaults for Timer vs Stopwatch vs Pomodoro (`lastTimerBreaksAllowedCount`, `lastStopwatchBreakDurationInMillis`, `lastStopwatchBreaksAllowedCount`, `lastPomodoroFocusDurationInMillis`, `lastPomodoroShortBreakDurationInMillis`, `lastPomodoroLongBreakDurationInMillis`, `lastPomodoroRoundsPerCycle`). `use_case/d.1.smali:1159-1443` floors `0 < totalFocus < 60_000L` to `60_000L` for `"study_tutorial_session_id"` / `"ft_onboarding_session_id"`.
   - **Focus**: Single shared `FocusTimerConfigEntity` (`/Focus/app/src/main/java/com/focus/app/core/database/entity/FocusEntities.kt:88-118`) and no tutorial/onboarding floor.

### 2. Blocking Overlay, Floating Bubble & Strict Mode
1. **WindowManager Overlay Service (`FTOverlayService`) & Minimized Floating Focus Timer Bubble**:
   - **Regain**: Uses `WindowManager` `FTOverlayService` (`/regain-smali/smali_classes3/ai.1/blox100/floating_bubble/FTOverlayService.smali`) with fullscreen + minimized draggable floating Focus Timer bubble (`LZv/c`, actions `MINIMIZE`/`EXPAND`, flag `SHOW_FT_MINIMIZED_BUBBLE = true` at `/regain-decompiled/resources/res/xml/rc_defaults.xml:1096`).
   - **Focus**: Overlay is Activity-only (`FTOverlayActivity` at `/Focus/app/src/main/java/com/focus/app/feature/focus/FTOverlayActivity.kt`). Although `OverlayDecisionEngine` exists, **both** `FocusMonitorService.kt:209-227` and `FocusAccessibilityService.kt:225-255` only handle `SHOW_FT_OVERLAY` and completely ignore `MINIMIZE_FT_OVERLAY` / `HIDE_FT_OVERLAY`. There is **no** floating bubble service or overlay `WindowManager` view.
2. **Streak-Loss Confirmation Dialogs & Give-Up Friction Wait Timers**:
   - **Regain**: Shows streak-loss confirmation when ending early during active schedules/streaks (`0x7f130637` `give_up_description` = `"You'll lose your streak if you stop focusing"` rendered in `/regain-smali/smali_classes3/Hf/j.smali:876-911` via `ZenModeUIModel.getStreakPoints()`) and strict-mode warning `0x7f131219` `wont_be_able_to_end_session` (`/regain-smali/smali_classes3/Vd/i.1.smali:5404`), plus wait-time friction flags (`FT_END_SESSION_WAIT_TIME`, `ZEN_MODE_END_SESSION_WAIT_TIME_IN_SECS = 10`, `ZEN_MODE_MINIMUM_BREAK_WAIT_TIME_IN_SECS = 5`, `ZEN_MODE_MAXIMUM_BREAK_WAIT_TIME_IN_SECS = 10` in `rc_defaults.xml` & `ZenModeDayWise.smali:40-43`).
   - **Focus**: **Zero** wait-time friction and **zero** streak-loss confirmation dialogs. Tapping `"End Focus Session"` on `FTOverlayActivity.kt:211-222` immediately calls `endSession(..., markDeleted = false)` and `"Hold to Stop focusing"` (`FocusTimerScreen.kt:621-624`) calls `viewModel.giveUpSession()` (`markDeleted = true`) without warning.
3. **Strict Mode Restrictions on Toggles & Uninstall Protection UI**:
   - **Regain**: Blocks disabling Shorts Blocking (`0x7f1305c2`) and Adult Content Blocking (`0x7f1305c1`) during Strict Mode (`/regain-smali/smali/i4.1/U.smali:5708-5756`).
   - **Focus**: `FocusViewModel.kt:231-233` defines `setUninstallBlocked(enabled)`, **unwired** from `FocusTimerScreen.kt:863-888` ("Session Guardrails" only exposes Strict Mode, Block Launcher, and Silence Distracting Notifications). Restrictions can also be toggled mid-session (`FocusTimerScreen.kt:946-957`).

### 3. Focus Music
1. **4 Missing Focus Music Tracks & Remote CDN Streaming/Download Fallback**:
   - **Regain**: `LQ3/I` (`/regain-smali/smali/Q3/I.smali:118-614`) exposes **11 entries**: `NO_SOUND` + 4 `FOCUS_MUSIC` (`lofi_beats`, `deep_focus_ambience`, `rain_focus_ambience`, `cafe_jazz`) + 6 `SCIENCE_BACKED_MUSIC` (`white_noise`, `brown_noise`, `pink_noise`, `binaural_music`, `binaural_bird_rain`, `binaural_bird_brook`), using `ExoPlayer` (`LYm/B` in `MediaPlayerService.smali`) with local cache (`filesDir/<name>`) + HTTPS fallback (`https://puraa.regainapp.ai/focus-music/...`).
   - **Focus**: Bundles only the **6** science-backed MP3s in `/Focus/app/src/main/assets/focus_music/`. Although `/Focus/app/src/main/assets/seed/music.json:1-72` lists all 10 tracks, `LocalFocusRepository.getMusicCatalog()` (`LocalFocusRepository.kt:199-226`) explicitly filters out any item whose `.mp3` is missing from `assets/focus_music/` — silently hiding **Cafe Jazz, Deep Focus Ambience, Lo-fi Beats, Rain Focus Ambience**. `FocusMusicService.kt:208-249` has **zero remote URL streaming** despite storing `remoteUrl`.
2. **Transient Ducking Reference Counter & Player Buffer Tuning**:
   - **Regain**: `MediaPlayerService.smali` handles `PAUSE_TRANSIENT`/`RESUME_TRANSIENT` cleanly for brief interruptions and configures `DefaultLoadControl` buffers (50/100/500ms local vs 250/500/1000ms network).
   - **Focus**: Standard `MediaPlayer` (`FocusMusicService.kt:169-273`), ignores `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK` (`FocusMusicService.kt:101`).

### 4. Focus Sanctuary Themes & Visuals
1. **Animated Live `.mp4` Video Loop Themes**:
   - **Regain**: `Vi/I0.smali:3958-4015` supports `.mp4` + `.png` + `_landscape.png` loops for `cafe`, `library`, `studydesk`, plus `pinkpetalroom.mp4` (`assets/seed/themes.json:9,19,29,69`).
   - **Focus**: Renders only static `BitmapFactory` JPGs (`FocusTimerScreen.kt:201-209, 256-267`) or a vertical `Brush` gradient (`FocusTimerScreen.kt:247-273`). Zero video playback (`ExoPlayer`/`VideoView`).
2. **6 Themes Present in `themes.json` & Regain Missing from `FocusThemeCatalog` + Per-Theme Overlay Tints**:
   - **Regain**: `c.smali:1428-1813` & `A7/K0.smali:1668-2190` define **18 themes** (`nature1..6`, `lofi1..2`, `pinkpetalroom`, `library`, `green`, `grey`, `cafe`, `blue`, `forest`, `aurora`, `studydesk`, `starrysky`) with per-theme overlay tint models (`La`).
   - **Focus**: `/Focus/app/src/main/java/com/focus/app/core/focus/FocusThemeCatalog.kt:12-26` exposes only **13** entries (`nocturnal_aurora` gradient + 12 bundled `.jpg` files in `assets/focus_themes/`), missing **Aurora** (drawable/image), **Forest**, **Starry Sky**, and solids **Blue**, **Green**, **Grey** listed in `/Focus/app/src/main/assets/seed/themes.json:33-100`. Focus also applies a hardcoded `FocusPalette.Canvas.copy(alpha = 0.62f)` overlay (`FocusTimerScreen.kt:266`) regardless of theme, and stores theme choice in `SharedPreferences("focus_ui_prefs")` (`FocusTimerScreen.kt:193-195,651`) rather than Room `FocusTimerConfigEntity`.

### 5. Focus Schedules / Zen Mode & C68 Alarm System
1. **Entire C68 Full-Screen Schedule Alarm & Pre-Schedule Reminder Ecosystem**:
   - **Regain**: Full lockscreen/wake alarm pipeline (`C68AlarmReceiver`, `C68AlarmSnoozeReceiver`, `C68AlarmService`, `C68AlarmActivity`, `C68AlarmRestoreReceiver` `"ai.blox100.c68.ALARM_HOLD_TIMEOUT"` at `Fk/f0.1.smali:5213-5307`) plus pre-start Reminder notification ID `505` (`0x1f9`, `"zen_notification reminder"` / `"zen_silent"`, `0x7f13115d` `"Upcoming Focus Session"`, `"${name} | ${start} - ${end}"`, `Fk/f0.1.smali:5328-6800`) validated against active occurrences (`LQ3/C`).
   - **Focus**: `ACTION_SCHEDULE_START` in `FocusAlarmReceiver.kt:69-79` immediately and silently starts a timer session (`startSessionFromConfig`) and posts `"Focus Schedule started."` on channel `"focus_alerts_channel"`. **No** pre-start reminder notification, **no** full-screen wake/snooze C68 alarm UI, **no** alarm sound/video (`puraa.regainapp.ai/regain-alarm-videos/`).
2. **Schedule Edit Flow, Skip-Date UI, Day-Wise Tracking & Metadata**:
   - **Regain**: `ZenModeConfig` supports schedule color, emoji, template (`morning_study`, `afternoon_study`, `evening_study`, `night_study`, `custom`, `focus_session`), per-schedule `breaksAllowedCount`, `breakDurationInMillis`, `startDate`/`endDate`, `parentConfigId`, `c68Alarm*` settings, plus per-occurrence `ZenModeDayWise` state (`isSessionStartedByUser`, `isSnoozed`, `breaksTakenCount`, `breakEndTime`, `isSessionEnd`, `/regain-smali/smali/ai/blox100/feature_focus_timer/domain/model/ZenModeDayWise.smali:20-46`). Also supports per-occurrence skip (`c68_skip_title` `"Skip this schedule?"`) & delete scope (`0x7f130400` `delete_schedule_instance` `"Delete today's schedule"`, `V9/B.smali:12030`) and edit scope (`0x7f130453` `edit_scope_dialog_description`).
   - **Focus**:
     - `FocusScheduleConfigEntity` (`FocusEntities.kt:200-232`) has **no** color, emoji, template, break allowance/duration, `startDate`/`endDate`, or C68 alarm fields.
     - `SchedulesScreen.kt` has **no Edit Schedule flow** (`showCreateDialog` only creates new schedules, `L347, 403-509`), **no Skip-Date UI** (`LocalFocusRepository.skipScheduleDate()` at L663-672 is dead code unused by `FocusViewModel` or `SchedulesScreen`), **no Delete confirmation / streak-loss warning / "Delete today's schedule" option** (`SchedulesScreen.kt:321` deletes the whole schedule in 1 tap), and **no Day-Wise status/timeline UI**.

### 6. After-Session Celebration, Confetti, Audio & Nudge
1. **Lottie Confetti Animation (`res/raw/confetti.lottie` / `0x7f12004f`)**:
   - **Regain**: Renders confetti via `LV9/C;->n(..., 0x7f12004f, ...)` in `/regain-smali/smali/W3/G.smali:3190-3214`.
   - **Focus**: `AfterFocusCelebrationModal` (`/Focus/app/src/main/java/com/focus/app/feature/focus/FocusTimerScreen.kt:1053-1155`) only displays static text `"$it% milestone"` in `StatusPillBadge` — **no** confetti/particle animation exists.
2. **Exam-Personalized Celebration Titles (20%, 40%, 50%, 60%, 75%)**:
   - **Regain**: `W3/G.smali:1855-2348` & `strings.xml` personalize titles at `20%`, `40%`, `50%`, `60%`, `75%` (`after_focus_band_20_title_exam` .. `after_focus_band_75_title_exam`, e.g. `"This is where most %1$s aspirants stop"`).
   - **Focus**: `AfterSessionEngine.kt:20-43` uses 22 hardcoded generic strings with zero exam personalization.
3. **After-Focus SoundPool Clips (`after_focus_pip_00..13`)**:
   - **Regain**: `W3/l0.smali:77-90` loads 14 PIP audio samples (`0x7f120004`–`0x7f120011`) in a `SoundPool`.
   - **Focus**: None.
4. **After-Focus Schedule Nudge Flow (`X3/*`)**:
   - **Regain**: Dedicated schedule-creation nudge gated by `AFTER_FOCUS_SCHEDULE_NUDGE_ENABLED` (`Xo/k.smali:4186`) / `AFTER_FOCUS_SCHEDULE_NUDGE_SHOWN_COUNT` (`x/p.smali:4503`), exam-personalized social proof (`X3/l.smali`, `X3/o.smali`: `"+ 22 k"`, `"%1$s students are studying 2× more after setting a schedule"`), and pending draft schedule persistence (`X3/p.smali:417-441`, `X3/q.smali:320,421`).
   - **Focus**: Completely absent from `AfterFocusCelebrationModal`.
5. **Delete Confirmation Dialog & Missing Guilt-Trip Notification Seed (`Z2.smali`)**:
   - **Regain**: `W3/N.smali:680` (`showDeleteConfirmation`) + `W3/P.smali:213-298` confirms deletion and deletes the session + dismisses notification `0x44d`. Also seeds `focus_guilt_trip_notifications` (`0x7f120058`, `Z2.smali:272`).
   - **Focus**: No delete confirmation and no session deletion on Discard (see Bug below).

---

## B. Algorithmic & Threshold Differences (Including Bugs & Edge Cases)

1. **CRITICAL BUG — Inactivity Auto-Pause Trigger & Wrong Signal (`FocusAlarmScheduler` + `LocalFocusRepository`)**:
   - **Threshold**: Both Regain (`rc_defaults.xml:1132`) and Focus (`FocusDefaults.kt:52`) default to **`2` hours** (Regain has a `1h` / `0x36ee80` fallback in `c.smali:4630`), **HOWEVER**:
   - **Wrong signal**: Focus (`LocalFocusRepository.kt:499`) sets `lastTs = events.lastOrNull()?.timestamp ?: session.startTime` (only Focus's own start/pause/break DB events), **never querying device usage** (`EventData`) of productive apps as Regain does (`E1/i.1.smali:366-897`). Thus an uninterrupted 2h Timer/Stopwatch session without clicking pause/break will **wrongly auto-pause after 2 hours** even while actively studying in productive apps or even if phone activity occurred!
   - **No reschedule when active**: When `inactivityMs < threshold`, Regain reschedules for `(threshold - inactivityMs) + 300_000L` (+5m buffer, `Yh/c1.smali`). Focus (`LocalFocusRepository.kt:500-505`) simply returns `false` and **never reschedules** a follow-up check.
   - **Scheduled while ALREADY paused**: `LocalFocusRepository.pauseSession()` (`LocalFocusRepository.kt:408`) calls `alarmScheduler.scheduleSessionAlarms(session, null)`, and `FocusAlarmScheduler.scheduleSessionAlarms()` (`FocusAlarmScheduler.kt:71-80`) **unconditionally schedules** the 2h inactivity alarm even when `triggerAtMs == null` (paused)! Regain cancels alarms on manual pause (`d.1/i.1.smali:588-650`, `Pm/B.smali:4289`).
2. **8-Hour Session Stats Anomaly Handling (`FocusSessionStatsEngine` vs `use_case/d.1`)**:
   - **Regain**: If total session net focus `> 8h` (`28_800_000ms`), `use_case/d.1.smali:1512-1844` rejects the entire anomalous session and writes a **single zeroed row (`0L`)** (`"Marking as invalid with 0 focus time."`).
   - **Focus**: `FocusSessionStatsEngine.kt:146-161` **caps** net focus sequentially across daily segments at `28_800_000L` instead of zeroing the anomalous session.
3. **`TIMER` End-Timestamp Clamping When Paused (`FocusSessionStatsEngine` vs `use_case/Q`)**:
   - **Regain**: `use_case/Q.smali:30-104` clamps `endTs = expectedEnd` ONLY when `mode == TIMER && !isPaused && now > expectedEnd`.
   - **Focus**: `FocusSessionStatsEngine.kt:66-74` unconditionally takes `min(sessionEndMs, expectedEndMs)` for `FocusMode.TIMER` regardless of pause state. (Mitigated partially because `resumeSession` shifts `expectedEndTime` at `LocalFocusRepository.kt:424-426`, unlike `startBreak` which does not.)
4. **Notification Live Display Bug When Stopwatch Is Paused (`FocusTimerNotificationService`)**:
   - **Regain**: Uses native `RemoteViews` `<Chronometer>` and preserves elapsed/paused value (`"0:00"` / `k(ms)` via `ts.1/C0.smali:501-989, 2559-3460`).
   - **Focus**: `FocusTimerNotificationService.kt:100-104` checks `if (mode == FocusMode.STOPWATCH && pomState.phase == PomodoroPhase.FOCUS) "Elapsed ..." else "Remaining ${formatDurationMillis(pomState.remainingPhaseMs)}"`. When a **Stopwatch** session is **PAUSED**, `pomState.phase == PAUSED != FOCUS`, so it falls into the `else` branch and prints **`"Remaining 00:00"`** (because `PomodoroEngine.kt:112-116` uses `session.durationMs` minus elapsed, or `0L`) instead of elapsed focus time!
   - Focus also uses a **1-second `while (isActive) { ... delay(1_000L) }` polling loop** waking the CPU and querying Room twice every second (`FocusTimerNotificationService.kt:81-145`), whereas Regain is purely event-driven via Android `Chronometer` base time.
5. **Schedule Execution Mode, "Start Now" Disconnect, & Day-Wise / Date-Range Gaps**:
   - **Mode mismatch**: Focus (`LocalFocusRepository.kt:349`) starts scheduled sessions in **`FocusMode.TIMER`**; Regain (`use_case/H3.smali`) starts schedules in **`STOPWATCH`** (`LQ3/p.Y`) and preserves the schedule's end alarm across pauses/breaks (`Pm/B.smali:656, 3607`).
   - **"Start now" bug**: In `SchedulesScreen.kt:329`, the per-schedule `"Start now"` pill calls `viewModel.startSession()` (zero args -> `scheduleId = null`)! Starting a schedule manually **neither links `scheduleId`**, **nor creates a `FocusScheduleDayWiseEntity`**, **nor updates `streakCount`** on completion!
   - **Schedule Streak Algorithm (`FocusScheduleEngine` vs `Xc/g`)**: Both check `streakUpdatedTimestamp < todayMidnightMs` on `REPEAT` schedules (`FocusScheduleEngine.kt:106-120` vs `Xc/g.smali:713-840`), meaning neither resets `streakCount` when an intermediate scheduled weekday is missed — though in Focus, `LocalFocusRepository.kt:586-612` only reaches this when `session.scheduleId != null` (auto-alarm starts), never from `"Start now"`.
   - **Window evaluation (`FocusScheduleEngine`)**: `computeActiveWindow` / `computeNextWindow` (`FocusScheduleEngine.kt:30-101`) ignore `startDate`/`endDate` bounds (`ZenModeConfig`) and ignore `FocusScheduleDayWiseEntity` state (only `focus_schedule_delete_entries` is consulted), and `FocusAlarmReceiver.kt:72-78` always forces a new session on `ACTION_SCHEDULE_START` without checking `ZenModeDayWise` snooze/ended flags. Also, when `durationMinutes` is small or mid-window app switch happens, `getActiveFocusSessionSnapshot` (`LocalFocusRepository.kt:314-332`) treats any active schedule window as unpaused blocking even if no session row exists or after early exit.
6. **CRITICAL BUG — After-Session "Discard" Does Not Delete the Session (`FocusTimerScreen`)**:
   - In `FocusTimerScreen.kt:1368-1387`, tapping **`"Discard"`** in `AfterFocusCelebrationModal` invokes `onDismiss` (`dismissAfterSessionDialog()`), **identical to `"Save progress"`** (`L1389-1393`)! Because `LocalFocusRepository.endSession(activeId, markDeleted = false)` already committed `COMPLETED` status and `FocusTimerSessionStatsEntity` rows when `"Finish"` was clicked (`FocusViewModel.kt:272`), **"Discard" leaves the session, stats, and schedule streak permanently saved** (unlike Regain's `W3/P.smali:225` `DeleteConfirmed` -> deletes session & stats).
7. **Overlay / Alert Cleanup Bug**:
   - `LocalFocusRepository.endSession()` (`LocalFocusRepository.kt:515-517`) cancels session alarms and stops the timer/music services, but never cancels `FocusAlarmReceiver`'s `ALERT_NOTIFICATION_ID = 1003`.

---

## C. Nuanced UI/UX Differences Across All 7 Flows

1. **Focus Setup & Active Timer Screen (`FocusTimerScreen.kt` vs Regain)**:
   - **Breaks UI**: Focus **only** shows a break button in `POMODORO && FOCUS` phase, and the label is **hardcoded `"5m Break"`** (`FocusTimerScreen.kt:559-587`) regardless of `active.breakDurationMs`. There is **no Break UI for Timer/Stopwatch**, **no `"End Break"` button** while on break (must tap Pause/Resume), **no Long Break UI**, and **no `breaksAllowed` / `longBreakDurationMs` steppers** in setup (`FocusTimerScreen.kt:809-824` only exposes Focus duration, Break duration, and Rounds per cycle; `FocusViewModel.adjustLongBreakMinutes` at L204-212 is unused in UI).
   - **Strict Mode Lock on `"Finish"`**: `FocusTimerScreen.kt:619-625` hides `"Hold to Stop focusing"` in Strict Mode, **but leaves the `"Finish"` pill clickable (`L590-616`)**, allowing users to end/save a Strict Mode session early at any time and get full credit/completion.
   - **Theme & Music Controls**: During active sessions, Regain offers full theme cards (video/photo/solid + theme tint) and categorized music (`Focus Music` vs `Science-Backed` with download/caching indicator); Focus uses flat pill `AlertDialog`s (`FocusTimerScreen.kt:630-699`), an OS-level `AudioManager.STREAM_MUSIC` slider (affects system media volume rather than per-player volume), and ignores Strict Mode on Restriction toggles (`FocusTimerScreen.kt:946-957`).
   - **Planner Top Header Fallback Bug**: `FocusHostScreen.kt:94-96` falls back `?: "Alarm Sound"` for the music pill label if `selectedMusicId` isn't found in catalog (confusingly labeled `"Alarm Sound"` instead of `"No Sound"`).
2. **Focus Timer Notification (`FocusTimerNotificationService.kt` vs Regain)**:
   - **Regain**: Custom `RemoteViews` (`ft_notification_collapsed.xml` / `ft_notification_expanded.xml`), circular `ImageButton` (`@id/btn_play_pause`) hidden (`GONE`) during `IN_BREAK`, native `<Chronometer>` (countdown vs countup), and contextual titles: `"Break time is active"` (`0x7f1301ed`), `"%1$s is active"` (`0x7f130e01`), `"%1$s yet to start"` (`0x7f130e02`), `"Timer paused"` (`0x7f1310ee`).
   - **Focus**: Standard `NotificationCompat.Builder` text `"${mode.name} · $phaseLabel"` + `"Elapsed ..."`/`"Remaining ..."`, plain `"Pause"`/`"Resume"` text action kept visible even during breaks (`FocusTimerNotificationService.kt:128-140`).
3. **Blocking Overlay (`FTOverlayActivity.kt` vs Regain)**:
   - Focus always opens a Compose `Activity` (causing transition flicker and no lockscreen `from_c68_alarm` handling or floating minimize bubble); in non-strict mode, `"End Focus Session"` (`FTOverlayActivity.kt:211-223`) is clickable immediately with zero countdown wait and zero streak-loss warning.
4. **Focus Music UI**:
   - Focus renders flat text pills (`FocusTimerScreen.kt:678-690, 916-925`) with no categories, no download/cache progress, no preview playback indicator beyond pill selection, and only 6/10 tracks available.
5. **Focus Sanctuary Themes UI**:
   - Text-pill `AlertDialog` with no image thumbnails/previews (`FocusTimerScreen.kt:642-655`), 13 static entries vs Regain's 18 (missing `.mp4` live backgrounds & 6 static/solid themes), and hardcoded `0.62f` dark scrim.
6. **Schedules Screen (`SchedulesScreen.kt` vs Regain)**:
   - Focus cards (`SchedulesScreen.kt:251-335`) show time range, weekday circles (`M T W T F S S`), duration/type, streak badge, delete icon, and `"Start now"` pill — missing Regain's color/emoji identity, schedule templates, edit dialog, skip-date menu, C68 alarm config, upcoming-session countdown/next-occurrence preview, and delete confirmation dialog. Creation dialog (`SchedulesScreen.kt:403-509`) requires typing raw `Hour`, `Min`, `Dur(m)`, and comma-separated weekday numbers (`"1=Mon..7=Sun"`) into `OutlinedTextField`s rather than time pickers and visual weekday chips.
7. **After-Session Modal (`AfterFocusCelebrationModal`, `FocusTimerScreen.kt:1053-1398`)**:
   - Focus integrates local **Study Stamp** photo shape/camera/gallery pickers (`L1066-1077, 1301-1359`), whereas Regain uses `after_focus_photo_*` ("Study snap" + caption edit).
   - Missing Regain's Lottie `confetti.lottie`, `after_focus_pip_*` audio celebration, 5 exam-personalized band titles, confirmation dialog before discarding (`showDeleteConfirmation`), and post-session **Schedule Nudge** upsell (`X3/l`).
   - `AfterSessionEngine.kt:54` returns `pct = 100` whenever `dailyGoalMins <= 0` (`"100% Daily Goal Complete!"`), instead of Regain's dedicated no-goal state (`LW3/e;->m` -> `LW3/d;->b`, `after_focus_no_goal_today` `"No goal for today"` at `W3/G.smali:1868-1877`). Also note a UI discrepancy inside `AfterFocusCelebrationModal`: `AfterSessionEngine` computes `result.percentOfGoal` without capping at `100` (so `> 100%` triggers Band 0), whereas `FocusTimerScreen.kt:1079` defines a separate unused/local `goalPct` clamped via `.coerceIn(0, 100)`.
