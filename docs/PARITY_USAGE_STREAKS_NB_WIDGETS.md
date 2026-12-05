# Subagent Report (`64b34b10`): Usage, Streaks, Notification Batching, Coach & Widgets Parity Audit

**Subagent Role:** Usage, Streaks, NB & Widgets Parity Auditor (`64b34b10-ed68-4482-bd66-c8b03a7a06d0`)  
All findings below are verified directly against Regain (`regain-decompiled/`, `regain-smali/`) and Focus (`/Users/krish/Developer/Regain/Focus/app/src/main/`).

---

## A. Features, Workers, Widgets & UI Completely Missing in Focus

1. **Dynamic Icon Scheduling & Background Cry Triggers**
   - **Regain:** `AlarmManager.setAndAllowWhileIdle` boundary alarms (`nextChangeAt`, `+30s` / midnight `+0..59m` jitter) wired to `StudyStreakHomeReceiver` (`ai.blox100.study_streak_home.ICON_TICK` + `TIME_SET`/`TIMEZONE_CHANGED` in `regain-smali/smali/ad.1/j.smali:1729-1968`), automatic background cry trigger (`trigger == Lad/e.Z` on `ProcessLifecycleOwner` backgrounding in `Lad/j.smali:2208`), night streak-saver icon pool (`daysSinceStreakLost in 1..6 && hour >= 21`, `Lad/b.smali:604-676`), and `inactive_last_shown` 2-day rotation (`Lad/j.smali:2357-2419`).
   - **Focus:** `FocusApplication.kt:50-68` only flushes an already-queued `pendingAlias` in `StreakIconManager`; Focus schedules **no alarms**, has **no `StudyStreakHomeReceiver`**, never automatically runs `StreakIconManager` on app launch/session finish/backgrounding (only manually via the `"Auto-Evaluate"` button at `GrowthHostScreen.kt:322-327`), `StreakIconManager.kt:63-69` never passes `isBackgroundedCry`, and `GrowthViewModel.kt:147` hardcodes `daysInactive = 0`.

2. **Study Stamp Book Experience, Cropper, Shapes, Overlays & Session Notes**
   - **Regain:** Full Stamp Book feature (`regain-smali/smali/kd/{B0,K,U0,W0,o.1,y.1}.smali`, `Ljd/B0;->c`): interactive crop editor, rendered mask shapes (`Scalloped`/`Circle`/`Ticket`/`Square` + `:borderless`) and filter/grain overlays, full-screen lightbox preview, post-capture edit modal (caption/filter/shape), book diary/calendar/page-spread views, customizable book name & color swatches (`stamp_book_settings`), and share sheet. Also `Xc/D.smali` upload/sync retry queue and `hasTutorial` streak day tracking (`V6/g.smali:32940-32963`).
   - **Focus:** `GrowthHostScreen.kt:453-500` only renders a flat list of `RoundedCornerShape(14.dp)` thumbnails (`L471`), shows shape/filter as text, and provides only `"Delete"` (no preview lightbox, cropper, edit dialog, shape rendering, spread view, or share). In `FocusTimerScreen.kt:151-156,1390-1393`, `AfterFocusCelebrationModal` passes `null` for `sessionId`/`sessionStartMs`, hardcodes `StudyStampFilter.ORIGINAL` and `borderless = false`, and `"Save progress"` merely calls `onDismiss` without saving reflection notes.

3. **Weekly Usage Report & Historical Range App Usage Breakdown**
   - **Regain:** Dedicated `WeeklyUsageStats` report (`V6/r.smali:1499-1832`, `Va/l.smali`, `Va/m.smali`, `Va/e.smali`, `V9/B.smali`) with `thisWeekDistractingAvgUsage` vs `prevWeekDistractingAvgUsage` & `thisWeekProductiveAvgUsage` vs `prevWeekProductiveAvgUsage`, `weekOverWeekChangePercentage` (`Va/e.smali:12893`), `topDistractingApps`, `topProductiveApps`, combined Focus + Notification weekly stats (`LVb/o;->p`), and shareable card (`z0.1/I8.smali`).
   - **Focus:** No Weekly Report screen/tab. Worse, in `UsageViewModel.kt:64-118`, switching `UsageWindowRange` (`Today` / `7 Days` / `30 Days`) only updates Focus session `trendBars`/`windowFocusTotalMs`/`averageDailyFocusMins` — **`summary`, `unlockCount`, and `filteredItems` (all app-usage metrics/lists) stay locked to today's `observeTodaySummary()` & `observeTodayUnlockCount()`**.

4. **Notification Batching Features Missing in Focus**
   - **User-configurable digest schedule times:** `FocusDefaults.NB_DAILY_SCHEDULE_MINUTES` (`[540, 780, 1020, 1320]`) is read-only (`ToolsScreens.kt:190-210`).
   - **Key-level & channel-level tagging UI + Channel Browser:** `ToolsScreens.kt:292-298` only exposes app-level `"Always Instant"`; Focus has no UI to tag/mute specific channels (`notification_channel_meta_data`'s 4,969 seeded channels) or individual conversations (`NB_KEY_LEVEL_TAGGING_CONFIG` for WhatsApp/W4B/Instagram DM/Discord/Telegram).
   - **Email account grouping (`com.google.android.gm`):** Regain `b9.1/u.smali:639-1068` extracts `NotificationMetaData.subText` (email address) to group Gmail notifications per account when `packageName in NB_EMAIL_CHANNEL_GROUPING_ALLOWED_APP_IDS`. Focus `ToolsScreens.kt:259` groups strictly by `packageName`.
   - **Priority app sorting & Folded inbox view:** Regain uses `NB_INBOX_PRIORITY_SORTING_APP_IDS` (`V8/h.1.smali:93`, `[com.whatsapp, com.Slack, com.whatsapp.w4b, org.telegram.messenger, com.google.android.gm, com.microsoft.office.outlook]`) and `NB_INBOX_LATEST_N_NOTIFICATIONS_IN_FOLDED_VIEW = 4` (`i9.1/G.smali:179`). Neither exists in Focus.
   - **Notification dismissal sync (`onNotificationRemoved`):** Regain `NotificationListener.smali:564` -> `c.1/a1.smali` marks cleared status-bar notifications `isDismissed = true`. Focus `FocusNotificationListener.kt` omits `onNotificationRemoved`, leaving swiped/auto-cancelled alerts visible in Inbox.
   - **PendingIntent persistence & fallback:** Focus `FocusNotificationListener.kt:43-48,157` stores `contentIntent` solely in an in-memory `ConcurrentHashMap` (lost on process restart, with no package-launch fallback).
   - **Self-healing NLService monitor:** Regain `DailyNotificationSendWorker.smali:1073-1208` checks listener health + permission (`NB_SERVICE_FIXING_*`, `72h` cooldown) and posts repair prompts; Focus has only the `CheckServiceWorker` accessibility/usage check.

5. **AI Coach ("Rega") Gaps**
   - **Web-link CTA execution (e.g., `wordle`):** `AICoach.db` contains `action_json` with `"type":"wordle"` and `"link":"https://www.nytimes.com/games/wordle/index.html"`. Both `OverlayActivity.kt:196-202,362-372` and `GrowthHostScreen.kt:577-584` gate exclusively on `resolvedPackage != null` and call `getLaunchIntentForPackage`, ignoring `action.link`.
   - **Typing text animation:** Regain's `AI_COACH_PROMPT_TEXT_ANIMATION_ENABLED=true`, `SPEED=20` (`V9/D0.smali`, `rc_defaults.xml`) is absent in Focus.

6. **Widgets & Reactive Widget Updates**
   - **Missing widgets:** Regain (`regain-decompiled/resources/AndroidManifest.xml:924-1080`) declares **11** `AppWidgetProvider`s (`ProPassWidgetReceiver2x2`, `ProPassWidgetReceiver4x2`, plus `ProPassWidgetAlarmReceiver` / `ProPassWidgetRestoreReceiver`, and `WidgetVisibilityProvider` / `NotificationAndWidgetUpdateReceiver`), whereas Focus declares **9** (omitting the 2 Pro promo widgets, with all 9 statically `enabled=true`).
   - **Missing reactive widget pushes:** Regain updates widgets immediately on unlock (`at.1/k.smali:1825-1938` -> `PhoneUnlockCountWidgetV1`) and via `NotificationAndWidgetUpdateReceiver` (`Ld/x.smali`). Focus `FocusWidgets.kt` has **zero** external callers invoking `AppWidgetManager.updateAppWidget` or sending `ACTION_APPWIDGET_UPDATE` — widgets only refresh on OS `1800000ms` (30m) ticks.

7. **Backup Coverage & Bundled Media Assets**
   - **Backup omissions (`BackupModels.kt:28-44` & `LocalBackupManager.kt` vs `regain-smali/smali/oe/j.1.smali:211-1751,5687-9543`):** Regain backs up 24+ tables/prefs via cloud/Drive (`BackupDBWorker`, `DailyUserSettingsBackupWorker`, `RestoreBackupService`) including `focus_timer_session`, `focus_timer_events`, `focus_timer_session_stats`, `study_stamp` (+ files via `Xc/D.smali`), `user_total_usage`, `before_regain_usage`, `UserAppCategory`, `app_installation_history`, `app_heartbeat`, and `user_pref_{boolean,long,string}`. Focus's offline SAF ZIP/JSON backup **omits**: `focus_timer_session` / `focus_session_day_stats` (so restore wipes all session logs and computed **Study Streaks**), `study_stamp` metadata and `.webp` image files, `user_total_usage` / `before_regain_usage` / `UserAppCategory` / `phone_lock_unlock_event` / `notification_history_data`, and preferences (`NB_DAILY_SCHEDULE_MINUTES`, active `StreakIconAlias`). Also `LocalBackupManager.importFromUri` (`:97-112`) upserts/inserts without clearing prior rows (risking duplicate auto-PK rows in `focusSchedules`/`focusTags`).
   - **Bundled media/asset parity:** Catalog JSONs match Regain/plan counts (`apps.json`=1,039, `coach.json`/`AICoach.db`=732, `exams.json`=816, `productive_channels.json`=9,995, `websites.json`=140, `youtube_channels.json`=67, `res/raw/notification_channel_meta.json`=4,969). However:
     - `assets/focus_themes/` bundles **12 JPGs** vs `themes.json`'s 18 entries (missing 6 themes + all 4 MP4 animated theme videos).
     - `assets/focus_music/` bundles **6 MP3s** vs `music.json`'s 10 tracks (missing `cafe_jazz`, `deep_focus_ambience`, `lofi_beats`, `rain_focus_ambience`).
     - `assets/onboarding/` only bundles `exam_story_stats.json` (missing `exam_search_in.json`, `exam_story_reviews.json`, `exam_story_voice.json`, `reinstall_v1_*.json`).
     - `assets/peeps/`, `assets/study_streak/sound_manifest.json`, 56 `res/raw/study_streak_sfx_*.mp3` files, `wf_lock_*.ogg`, and Lottie animations (`with_without_regain_graph.lottie`, etc.) are absent in Focus.
     - Orphaned SQLite WAL files (`AICoach.db-shm` 32KB, `AICoach.db-wal` 0B) remain in `Focus/app/src/main/assets/`.

---

## B. Algorithmic & Threshold Differences Between Regain and Focus

| Subsystem | Regain Behavior | Focus Behavior |
|---|---|---|
| **Daily Usage Worker Schedule** | `Yg/f.1.smali:701-883` targets `23:59:59.999` + `Random(0..900)`s initial delay, repeats every **6h**. | `DailyUsageSaveToDbWorker.kt:41-44` runs every **12h** (`KEEP`) with no midnight alignment. |
| **Windowed App Usage Calculation** | Keeps all foreground transition events intact in range so interleaved cross-app pauses pair cleanly. | `UsageSyncManager.kt:152-154` filters `.filter { it.appId == appId }` **before** `calculateUsage()`, discarding cross-app boundary pauses. |
| **Pre-Regain Fallback Baseline** | `LE1/d.1` picks baseline entry keyed by `appInstanceId` from `avg_usage_data_before_our_app.json`. | `UsageSyncManager.kt:272-292` averages **all** user maps per distracting package (`Math.rint(sum / count)`). |
| **Unlock Flow Midnight Rollover** | Queries day dynamically (`at.1/k.smali`). | `LocalUsageRepository.kt:29-33` captures `start`/`end` once on Flow collection; won't roll over at midnight while open. |
| **Before/After Impact Avg** | `E1/j.1.smali:818` returns SQL `avgTotalMinsSaved` (`SUM(daily_saved) / num_days_saved`). | `UsageRepository.kt:26-46` ignores `avgTotalMinsSaved` and returns `before - afterDist` (`timeSavedDailyMins`) & `savedTotal / 60`. |
| **370-Day Study Goal Backfill** | `at.1/k.smali:780-1071`: if `daily_study_goal` is empty (`MAX(epoch_day) == null`), creates **only today** (`1` row); `370` only bounds forward gap fills (`maxExisting + 1`). | `StudyGoalBackfillEngine.kt:25-30`: if `maxExistingEpochDay == null`, initializes `targetEpochDay - 370` (~371 rows upfront). |
| **Streak Tutorial Flag** | `V6/g.smali:32940-32963` reads `StreakFocusDay.hasTutorial == 1` into `LYc/v`. | `GrowthViewModel.kt:114-118`, `HomeViewModel.kt:78-83`, `StudyStreakReminderWorker.kt:83`, `FocusWidgets.kt:222` never populate `hasTutorialSession` (defaults `false`). |
| **Streak Consecutive-Loss Repair** | `V5/e.smali:759-825` keeps stacking repair state identically while `currentStreak == 0` unless expired. | `StudyStreakEngine.kt:85-126` leaves `pendingRepair` untouched once `currentStreak == 0` until `day > deadlineEpochDay`. (Equivalent numerical result, distinct control path.) |
| **`StudyStreakReminderWorker` Rules** | `Yc/i.1.smali:425-798`: **21:00–23:00** window, skips if active session exists (`n0.a()`), dedupes once/day (`"study_streak_reminder_epoch_day"`), checks `areNotificationsEnabled()`. | `StudyStreakReminderWorker.kt:47-71`: **6h** periodic, `hour >= 18` (no dedupe — can fire multiple times in an evening), checks `getTotalNetFocusForDate >= 5m` instead of qualifying single session or active session, no OS notif-enabled check. |
| **Frozen Launcher Icon Rule** | `Lad/j.smali:2082-2124` sets `Lad/f.c` = `count > 0 && !todayCounts && freezesLeftThisWeek > 0` (`Lad/b.smali:1176-1275` shows Frozen icons whenever `< 21:00` and freeze-protected/available). | `StreakIconSelector.kt:132-135` checks `yesterdayFrozen && freezesLeftThisWeek > 0 && hourOfDay < 21` — misses incomplete active days when yesterday wasn't frozen AND suppresses Frozen after yesterday consumed the 2nd freeze. |
| **Stamp `ColorMatrix` Presets** | `Wc/h.smali:350-549` (5 of 6 non-original presets differ: e.g., Warm `[1.08, 0.04, ..., 8]`, Vintage `[0.55, 0.43, 0.12, ..., 14]`, Cool `0.92..1.10 +5`, Grainy `1.04 -4`, Tv `1.12/0.92/1.08`). | `StudyStampModels.kt:42-95` uses custom Warm (`1.12, +10, -6`), standard sepia Vintage (`0.393, 0.769, ...`), Cool (`0.90..1.15 -6/+10`), Grainy (`1.15 -12`), Tv (`1.20/1.05/1.25 -18`). Only Mono matches. |
| **Stamp Image Pipeline** | `Xc/w.smali:36-531`: `inJustDecodeBounds` + `inSampleSize` pre-downsampling, handles all 7 non-normal EXIF orientations (incl. 4 flips/transposes), atomic `.tmp` + rename. | `StudyStampPipeline.kt:58-176`: decodes full camera bitmap into RAM (`L59`), handles only 90/180/270 rotation (`L155-165`), writes directly (`L168-177`). |
| **AI Coach Mapped Apps & Social List** | `rc_defaults.xml:534,564`: **5** `social_media` apps; action types include `todo_app` (12 pkgs), `calling_app` (4 pkgs), `notes_app`, `reading_app`, `music_app`, `meditation_app` (`meditofoundation.medito`, etc.). | `RegaCoachSelector.kt:48-93`: **12** `SOCIAL_MEDIA_APP_IDS`; **omits** `todo_app` & `calling_app`, invents unused `study_app`, and differs on mapped packages (e.g., `com.meditofoundation.medito`). |
| **AI Coach Money Prompt & Sort** | `(int)(size * 0.33)` (0 if `size <= 3`); `"You have spent ₹{...} on {app_name} today! (assuming you earn ₹1 lakh/month)"` (`rc_defaults.xml:570`, `G0/e.smali:2699-2972`). SQL queries unordered by approval (`D0/a.smali`) ordered by `user_disliked_count ASC` + `user_shown_count ASC` (`Ah/v.smali:2082-2122`). | `RegaCoachSelector.kt:154-178`: `.coerceAtLeast(1)` always adds >=1 copy; custom copy `"You've already spent ... worth ₹... of your attention."`; filters `approved = 1` (`AICoachDatabaseHelper.kt:119`) and purely `shuffle()`s without ordering by `user_disliked_count` / `user_shown_count`. |
| **NB Digest Worker Schedule** | `Yg/f.1.smali:355-699`: chains exact `OneTimeWorkRequest`s to next user-configured digest minute-of-day (+ `30m` retry backoff). | `DailyNotificationSendWorker.kt:47-50`: fixed `4h` `PeriodicWorkRequest`, ignoring `NB_DAILY_SCHEDULE_MINUTES`. |
| **WhatsApp Instant/Silent Precedence** | `c.1/W0.smali:1284-1377,2272-2368`: resolves user 6-tier tag (`master_override`/`protected_instant`/`user_edited`) + checks `NB_WHATSAPP_INSTANT_ALLOWED_IDS` (`[4]`) on `"com.whatsapp"` without suppressing `silent_notifications` overrides in listener. | `NotificationTagEngine.kt:78-96`: checks `WHATSAPP_PACKAGES` (`.whatsapp` + `.whatsapp.w4b`) ID `[4]` and `channelId.contains("silent_notifications")` **before** user tags, making user overrides on `silent_notifications` unreachable; omits `"master_override"`/`"protected_instant"` persistence. |

---

## C. Nuanced UI/UX Differences Across Screens & Widgets

1. **Home (`HomeScreen.kt`, `HomeViewModel.kt` vs Regain `StudyGoalHome`)**
   - `HomeViewModel.kt:85-87` sets `upcomingSchedule = schedules.firstOrNull { ACTIVE }` rather than picking the chronologically next schedule by day-of-week & start time.
   - Missing Regain's mascot mood state illustration (`Rega` animated/contextual moods tied to goal/streak progress), milestone celebration/streak-freeze consumption modals, and peer/exam comparison cards on Home.

2. **Progress / Usage (`UsageScreen.kt`, `UsageViewModel.kt` vs Regain Analytics & Weekly Report)**
   - **Misleading range toggle (`UsageViewModel.kt:54-118`, `UsageScreen.kt:234-247`):** Selecting `7 Days` or `30 Days` leaves app usage breakdown (`filteredItems`), distracting/productive summary bar (`L262-296`), and unlock count showing **Today's** numbers, while changing the top card metric from *Total screen time* (Today) to *7d/30d Focus time* (`windowFocusTotalMs`) alongside Today's distracting/productive split bar below it!
   - Focus also lacks Regain's Before/After bar visual comparison (`before_regain` vs `after_regain`) and full `WeeklyUsageStats` screen (`TopDistractingApps`, `TopProductiveApps`, week-over-week `%`).

3. **Streaks & Study Stamps (`GrowthHostScreen.kt`, `FocusTimerScreen.kt`)**
   - `GrowthHostScreen.kt:89` bundles 6 disparate tabs (`Streaks`, `Stamps`, `Coach`, `Inbox`, `Exams`, `Backup`) under Growth/Tools; `ProgressHostScreen` (`UsageScreen.kt:145-158`) embeds `GrowthHostScreen(initialTab = 2, showHeaderTabs = true)` under `"Tools"`.
   - `StreaksTab` (`GrowthHostScreen.kt:184-187`) always renders `RegaMascotVector(mood = RegaMood.HAPPY)` statically regardless of streak/freeze/lost state, and `Last 14 Days` shows numbered circle pills (`-13..T`) rather than Regain's full calendar / streak-streak ribbon & freeze-usage detail modal.
   - `StampsTab` (`GrowthHostScreen.kt:465-499`) only lists rectangular `68.dp` `RoundedCornerShape(14.dp)` thumbnails with caption text and a Delete button — no scalloped/circle/ticket stamp borders, no filter preview on capture, no full-bleed Stamp Book view, no edit/share.
   - `AfterFocusCelebrationModal` (`FocusTimerScreen.kt:1390-1393`) has a `"Save progress"` CTA that discards typed reflection notes unless a photo stamp was attached, and attaches photos with hardcoded `ORIGINAL` & `borderless = false`.

4. **Notification Inbox (`ToolsScreens.kt:160-389` vs Regain `i9.1/*` & `b9.1/*`)**
   - Focus Inbox (`ToolsScreens.kt:259-360`) groups flatly by `packageName` (`substringAfterLast('.')`), displays only `title`, `text`, an app-wide `"Always Instant"` badge, Open (`CheckCircleOutline`), and Dismiss (`Close`).
   - Missing Regain UX: Gmail multi-account sub-grouping (`subText`), priority app pinning (`NB_INBOX_PRIORITY_SORTING_APP_IDS`), per-channel & key-level (individual WhatsApp/Instagram/Discord/Telegram chat) tag switches, folded 4-item group view (`NB_INBOX_LATEST_N_NOTIFICATIONS_IN_FOLDED_VIEW = 4`), editable digest time-slot chips, and zero-inbox celebration banner.

5. **Rega Coach (`OverlayActivity.kt:350-400`, `GrowthHostScreen.kt:506-608`)**
   - `GrowthHostScreen.kt:506-608` exposes a standalone preview/debug `Coach` tab (`Morning Low` / `Night High (₹)`) inside the main Progress > Tools UI, whereas in Regain Rega Coach lives inside blocking/mindful intervention overlays & onboarding.
   - Missing character-by-character typing animation on overlay open (`V9/D0.smali`) and missing clickable URL action buttons (`wordle` web links).

6. **Widgets (`FocusWidgets.kt` + `widget_focus_card.xml` vs Regain Glance/Canvas Widgets)**
   - **All 9 Focus widgets** share a single generic XML template (`widget_focus_card.xml`: title, single metric string, optional horizontal `ProgressBar`, 2-line subtitle).
   - **Regain contrast:**
     - `StudyCalendarWidgetV1` (`Og/b.smali`, `StudyCalendarWidgetClickAction`): renders a full **interactive 30-day calendar bitmap** with per-day focus ring arcs (`Canvas.drawArc`) and prev/next month controls (vs Focus's `"X / 30 days"` text string).
     - `StudyGoalWidgetReceiverV1` & `RegaGoalWidgetReceiverV1` (`Pg/e.smali`, `Pg/o.smali`, `rega_goal_widget.xml`): render full custom **Canvas bitmap illustrations** with distinct Rega moods across 14 states (Focus `StudyGoalWidgetReceiverV1` & `RegaGoalWidgetReceiverV1` look identical apart from the `"Study Goal"` / `"Rega Goal"` header text).
     - `StudyStreakWidgetReceiverSmallV1` (`2x2`) & `MediumV1` (`4x2`) (`streak_widget_small.xml`, `streak_widget_medium.xml`): render themed backgrounds, Rega mood artwork (`rega_wmood_*`), bitmap streak numbers + flame graphic, and a 7-day calendar strip (`streak_widget_day_0..6`) in Medium (vs Focus's `"X days"` / `"Freezes left: Y/2"` plain card).
     - `UsageWidgetV1`, `FocusWidgetV1`, `PhoneUnlockCountWidgetV1`: built with Jetpack Glance (`Lsm/K`) rendering category summaries/top app lists (`LV9/G0;->r`), active focus countdown/quick-start controls, and instant post-unlock widget refreshes.
