# Focus — Master Implementation & Feature Parity Plan

**Goal:** Rebuild Regain (`ai.regainapp` v76.3.2161) from scratch as a clean, offline-first Android app (`com.focus.app`) in `/Users/krish/Developer/Regain/Focus/`, prioritizing **100% behavioral and algorithmic parity** on all single-user features.

---

## 1. Product Scope & Parity Rules

1. **No Paywalls / No Pro Gates:** Every feature (Unlimited App Limits, Unlimited Schedules, Unlimited Focus Sessions, Weekly/Monthly Stats, Strict Mode, Uninstall/Split-Screen/Floating-Window Protection, Shorts/Reels/Website Blocking, YouTube/Browser Productive Mode, Pomodoro, Science-Backed Focus Music, Dynamic Icons, Study Stamps, Notification Batching) is **unlocked for all users**.
2. **No Auth / No Social / No Telemetry:** No Google Sign-In, no Focus Groups/Leaderboards, no Invites/Referrals, no Firebase/Mixpanel/PostHog/OTLP analytics, no ads, and **no `INTERNET` permission** in MVP.
3. **Minimal Functional UI First:** Build clean, functional Material 3 Compose screens for every feature and edge case first; UI polish/redesign comes later.
4. **Copy Regain's Exact Algorithms:** Port the exact calculations, state machines, timers, thresholds, SQL queries, view-ID heuristics, and edge-case guards documented in [FILE_AND_ALGO_MAP.md](FILE_AND_ALGO_MAP.md).
5. **Pluggable Repositories:** Keep repository interfaces (`UsageRepository`, `LimitRepository`, `BlockingEngine`, `FocusRepository`, `ClassificationRepository`, `NotificationBatchingRepository`) behind clean abstractions so optional cloud sync or server classification can be plugged in later without rewriting business logic or UI.

---

## 2. Feature Parity Tracker

| # | Feature Area | Core Algorithms & Capabilities | Milestone | Status |
|---|---|---|---|---|
| 1 | **Project Scaffold & Seed** | Gradle/Compose/Room/Hilt/WorkManager, `FocusDefaults`, bundled `AICoach.db` + `seed/*.json` + `raw/*.json` | M0 | `[x]` |
| 2 | **Onboarding & Exam Catalogue** | 816-exam search (`exam_search_in.json`), `exam_story_stats.json` basis-point rules, screen-time self-report, study goal & commitments | M6 | `[x]` |
| 3 | **Permissions & Reliability** | Usage Access, Overlay, Accessibility, Notification Listener, Exact Alarms, Battery/OEM autostart intents (Xiaomi/Oppo/Realme/Vivo/iQOO/Huawei/Samsung/OnePlus/Asus/LeTV), `BootCompletedReceiver`, `AppStartReceiver`, `CheckServiceWorker`, `TimeChangedReceiver` (anti-tamper), `TimeZoneChangedReceiver` | M1 / M2 | `[x]` |
| 4 | **Screen-Time Measurement** | `UsageStatsManager.queryEvents` (`1,2,10,12`) 3-event pairing (`Lz1/n0.e`), `pm_usage_in_millis` splitting (`Lz1/n0.f`), `app_usage_today` 60s cache, `DailyUsageSaveToDbWorker`, `user_total_usage` (`Math.rint`), `PhoneLockUnlockReceiver` (`USER_PRESENT`/`SCREEN_OFF`) | M1 | `[x]` |
| 5 | **App Categories & Impact Banner** | 4 categories (`distracting`, `productive`, `non_distracting`, `ignore_app_usage`), `COALESCE(user, regain, 'non_distracting')`, 1,039-app seed + `app_category_offline.json`, `PRE_SELECTED_DISTRACTING_APP_LIST`, `BeforeAfterRegainUsageStats` CTE + `avg_usage_data_before_our_app.json` fallback | M1 | `[x]` |
| 6 | **Foreground Monitor** | Dual 900ms coroutine loop (`MyMonitorService` yields to `MyMonitorInAppBlockService` when heartbeat `< 5s`), 45s cache + progressive `[60..86400s]` `queryEvents`, `Q0` screen-off skip, `OVERLAY_WHITELIST_CLASS_NAMES`, `UNSUPPORTED_APPS`, 7-step `LJ8/c0.d` priority tree | M2 | `[x]` |
| 7 | **App Limits & Emergency Use** | `NORMAL` vs `EASY` difficulty, snooze chips `[1,2,5,10,20]`, per-chip lock timers (`1s/3s/3s/7s/7s`), `eu_total` (`1..5`) + 5-min Emergency Use, Ignore Limit (10-min snooze + streak reset), 1-min One More Min, 3-day nudge expiry, Strict Mode, 11s `snooze_expiry_time` fast-path, `0.75` + 20m ceil suggested limit, `ActiveBlocksFloatingButtonService` | M2 | `[x]` |
| 8 | **Doom-Scroll & Reality-Check** | 30-min rolling window (`> 24m -> 7s`, `> 16m -> 5s`, `> 8m -> 3s`), 30-min `rega_overlay_expiry_time` cooldown, `OverlayActivity` / `AppLimitWindow` | M2 | `[x]` |
| 9 | **Proxy Launcher** | `ProxyLauncherActivity` (`Theme.NoDisplay`, `enabled=false`), capture real launcher, auto-sync `setComponentEnabledSetting` on `onResume()`, launcher/recents substring blocking (`launcher`, `quickstep`, `trebuchet`, `recents`, `overview`) | M2 | `[x]` |
| 10 | **Shorts / Reels / Spotlight Blocker** | 15 packages (9 YT, 2 IG, 2 Snap, 2 FB), 10px spatial coordinate bucketing, right-edge 75% column (`minMatches=3`), scroll-diff ±2 tolerance, `NORMAL` vs `EASY` (1st reel allowed), `TYPE_ACCESSIBILITY_OVERLAY` + `GLOBAL_ACTION_BACK` | M3 | `[x]` |
| 11 | **Website Blocker** | 8 browsers + exact URL-bar & edit-guard view IDs + Firefox `ADDRESSBAR_URL_BOX` testTag, domain normalization (`www.`/`m.` strip), local `blocked_domain_details` + adult toggle + 140-domain seed, 4-stage verified covered exit (`BACK` -> clear URL bar -> `HOME`) | M3 | `[x]` |
| 12 | **YouTube & Browser Productive Mode** | 3-pass YT channel/`@handle` extraction, YT homepage diversion, mini-player auto-close, 9,995 productive channels + 67 YT metadata + 140 websites seed, keyword/channel/domain allowlists, `PMTagOverlayActivity`, `PMFloatingButtonService` | M3 | `[x]` |
| 13 | **Anti-Bypass & Strict Protections** | 17 OEM security/permission packages, `DeviceAdminReceiver` (`<force-lock/>`), uninstall/settings/device-admin screen protection, split-screen & floating-window protection, `BlockProtectionActivity` | M3 | `[x]` |
| 14 | **Focus Timer & Pomodoro** | `TIMER` / `STOPWATCH` / `POMODORO`, event codes `1..4`, `LT3/b` net focus + excess-break credit + midnight splitting + 8h cap + 6s app filter + inactivity auto-pause, Pomodoro `setAlarmClock` state machine, granular `focus_timer_app_restrictions`, `FocusTimerNotificationService` (`Chronometer`), `FTOverlayActivity` / `FTOverlayService`, 22 after-session bands + confetti `[25,50,60,75,90,100]`, 11-track Focus Music + `MediaPlayerService` | M4 | `[x]` |
| 15 | **Focus Schedules / Zen Mode** | `focus_schedule_config` + `focus_schedule_day_wise` + `focus_schedule_delete_entries`, `REPEAT`/`ONE_TIME`, schedule streak (+1/day), `ZenModeAlarmReceiver`, C68 wake-up alarm | M4 | `[x]` |
| 16 | **Study Goals, Streaks & Stamps** | `daily_study_goal` 370d backfill, `LV5/e.B` streak engine (5m min, 2 freezes/ISO week, 3-day 30m repair), 28 `StreakIcon_*` aliases + `SplittableRandom` + saver weights, Study Stamps (1080px/256px WebP, 4 shapes, 7 ColorMatrix filters) | M5 | `[x]` |
| 17 | **AI Coach ("Rega")** | `AICoach.db` (732 rows), morning/evening/night & low/high usage buckets, 0.33 money-prompt blend, installed-app CTA launcher | M5 | `[x]` |
| 18 | **Notification Batching** | `NotificationListener` 3-step pipeline (C68 -> Focus/Zen -> NB), 6-tier `COALESCE` tag resolution (`instant`/`scheduled`/`protected_instant`), WhatsApp silent/instant IDs, email channel grouping, digest worker `[540,780,1020,1320]`, inbox priority sort, 2-day expiry (key-level exempt) | M6 | `[x]` |
| 19 | **Widgets & Local Backup** | 9 non-Pro widgets (Usage Large/Small, Focus, Study Calendar, Phone Unlock, Study Goal & Rega Goal 14-state machine, Study Streak Small/Medium) + Local JSON/ZIP export & import | M6 | `[x]` |

---

## 3. Ordered Implementation Milestones (M0–M6)

### M0 — Project Scaffold, Seed Data & Documentation *(Completed)*
- Create `Focus/` Android project (`com.focus.app`, Kotlin 2.0.21, Compose BOM 2025.01.00, Material 3, Room 2.6.1, Hilt 2.51.1, WorkManager 2.10.0, Gson 2.11.0).
- Bundle `AICoach.db`, `exam_story_stats.json`, `seed/*.json`, and `res/raw/*.json`.
- Add `FocusDefaults.kt`, `FocusDatabase.kt`, `FocusApplication.kt`, and minimal `MainActivity.kt` shell.
- Write `MASTER_PLAN.md`, `FILE_AND_ALGO_MAP.md`, and `DATA_AND_ASSETS_MAP.md`.

### M1 — Permissions, Usage Stats, Categories & Home Dashboard
- **Database**: Add `EventData`, `AppUsage`, `AppUsageToday`, `InstalledAppMeta`, `UserAppCategory`, `RegainAppCategory`, `BeforeRegainUsage`, `UserTotalUsage`, `PhoneLockUnlockEvent`, `FeatureStatus`, `AppHeartbeat`.
- **Seed Importer**: First-launch importer parsing `assets/seed/apps.json` + `res/raw/app_category_offline.json` into `RegainAppCategory` and tracking versions in `seed_meta`.
- **Engines**:
  - `UsageSyncEngine` (`UsageStatsManager.queryEvents` types `1,2,10,12`, 30-day cleanup, 30-min reset, 5,000-row batch insert).
  - `UsageCalculationEngine` (exact 3-event pairing `Lz1/n0.e`, `pm_usage` splitting `Lz1/n0.f`, 60s `app_usage_today` cache).
  - `PhoneLockUnlockReceiver` (`USER_PRESENT` / `SCREEN_OFF` / `SCREEN_ON`).
  - `DailyUsageSaveToDbWorker` + `ImpactStatsEngine` (`BeforeAfterRegainUsageStats` CTE + `avg_usage_data_before_our_app.json` fallback).
- **UI**: Permission setup checklist (Usage Stats, Overlay, Accessibility, Notifications, Exact Alarms, Battery + OEM Autostart intents), Home dashboard (today screen time, unlocks, impact banner), Usage list + Category override + Ignore toggle.

### M2 — Foreground Monitor, App Limits, Doom-Scroll & Proxy Launcher
- **Database**: Add `AppLimit`, `UserSelectedLauncher`.
- **Engines**:
  - `MyMonitorService` (`START_STICKY` FGS `specialUse`, 900ms loop, yields to Accessibility heartbeat `< 5000ms`, `Q0` screen-off skip, `Lxg/a` 45s cache + progressive `queryEvents` fallback).
  - `OverlayDecisionEngine` (7-step `LJ8/c0.d` priority tree).
  - `AppLimitEngine` (`NORMAL`/`EASY`, snooze chips `[1,2,5,10,20]`, per-chip wait timers `1s/3s/3s/7s/7s`, `eu_total` formula, Emergency Use 5m, Ignore Limit 10m + streak reset, 1-min One More Min, Strict Mode, 11s `snooze_expiry_time` fast-path, `0.75` + 20m ceil suggested limit).
  - `DoomScrollEngine` (30m window > 24/16/8m -> 7/5/3s + 30m `rega_overlay_expiry_time` cooldown).
  - `ProxyLauncherActivity` + `isLauncherOrRecentsBlocked`.
  - Reliability: `BootCompletedReceiver`, `AppStartReceiver`, `CheckServiceWorker`, `TimeChangedReceiver` (anti-tamper), `TimeZoneChangedReceiver`.
- **UI**: App Limits list & editor, `OverlayActivity` / `AppLimitWindow`, `ActiveBlocksFloatingButtonService`, Launcher Setup screen.

### M3 — Accessibility Engine (Shorts/Reels, Websites, Productive Mode & Anti-Bypass)
- **Database**: Add `BlockedDomainDetails`, `BlockedWebsiteConfig`, `ProductiveModeChannelMeta`, `ProductiveModeAllowedKeywords`, `PMWhitelistedKeywords`, `PMAllowedWebsites`, `WebsiteMetaData`, `ProductiveModeEvents`, `ProductiveModeTags`, `PMChannelEventData`.
- **Seed Importer**: Import `seed/websites.json`, `seed/youtube_channels.json`, `seed/productive_channels.json`, `raw/suggested_channel_meta.json`, `raw/suggested_websites_meta.json`.
- **Engines** inside `MyMonitorInAppBlockService` (900ms loop + empty `onAccessibilityEvent` + `TYPE_ACCESSIBILITY_OVERLAY`):
  - Spatial 10px coordinate bucketing (`convertToHashMap` + `getMergedHashMap`).
  - Shorts/Reels/Spotlight blocker (15 packages, right-edge 75% column `minMatches=3`, scroll-diff ±2 tolerance, `NORMAL`/`EASY`).
  - Website blocker (8 browsers + exact URL-bar & edit-guard IDs + Firefox `ADDRESSBAR_URL_BOX`, domain normalization, 4-stage verified covered exit).
  - YouTube & Browser Productive Mode (3-pass YT channel/`@handle` extraction, homepage diversion, mini-player auto-close, `PMTagOverlayActivity`, `PMFloatingButtonService`).
  - Anti-Bypass (`RegainDeviceAdminReceiver`, 17 OEM security packages, `BlockProtectionActivity`, uninstall/settings/split-screen/floating-window protection — read exact remaining lines of `MyMonitorInAppBlockService.smali` L13114 & L3218/31296/31901 during M3).
- **UI**: Shorts/Reels toggle & difficulty screen, Website Blocker screen, Productive Mode allowlist & tagger UI, Strict Protection settings.

### M4 — Focus Timer, Pomodoro, Focus Schedules & Focus Music
- **Database**: Add `FocusTimerSession`, `FocusTimerEventData`, `FocusTimerConfig`, `FocusTimerSessionStats`, `FocusTimerSessionAppUsage`, `FocusTimerAllowedApps`, `FocusTimerAppRestriction`, `FTUserTag`, `FocusScheduleConfig`, `FocusScheduleDayWise`, `FocusScheduleDeleteEntry`, `MusicFileLastPlayed`.
- **Engines**:
  - `FocusSessionStatsEngine` (`LT3/b`: codes `1..4`, excess-break credit, midnight splitting, 8h anomaly cap, 6s app usage filter, 1h inactivity auto-pause).
  - `PomodoroEngine` (`FOCUS` -> `SHORT_BREAK` / `LONG_BREAK`, `AlarmManager.setAlarmClock` request codes `sessionId*1000+ord`).
  - `FocusTimerNotificationService` (`Chronometer` RemoteViews + Pause/Resume actions) & `FTOverlayService` / `FTOverlayActivity`.
  - `AfterSessionEngine` (22 progress bands + confetti milestones `[25,50,60,75,90,100]`).
  - `FocusScheduleEngine` & `C68AlarmService`/`Receiver` (read `Lrf/d0`, `LFk/f0`, `feature_c68/alarm/*` smali during M4) + Schedule Streak (+1/day).
  - `MediaPlayerService` (11-track catalog from `seed/music.json`, local bundled/cached MP3 playback with ExoPlayer `REPEAT_MODE_ONE` & audio focus).
- **UI**: Focus Timer screen (Timer/Stopwatch/Pomodoro, tags, music picker, allowed/restricted apps), After-Session summary, Focus Schedules list & editor.

### M5 — Study Goals, Streaks, Dynamic Launcher Icons, Study Stamps & AI Coach
- **Database**: Add `DailyStudyGoalDay`, `StudyStamp`, and integrate pre-packaged `AICoach.db` (`AICoachResponseData`).
- **Engines**:
  - `StudyGoalBackfill` (370-day backfill on `daily_study_goal`).
  - `StudyStreakEngine` (`LV5/e.B`: 5m min session, 2 automatic freezes per ISO Mon–Sun week, 3-day 30m single-session repair).
  - `StreakIconManager` (28 `StreakIcon_*` manifest aliases, `SplittableRandom` deterministic selector, saver weights, `ProcessLifecycleOwner` background deferral).
  - `StudyStampPipeline` (CameraX/picker -> 1080px + 256px WebP, 4 shapes + `:borderless`, 7 `ColorMatrix` filters).
  - `RegaCoachSelector` (`AICoach.db` query + time/usage/app_type buckets + 0.33 money prompt + installed-app CTA runner).
- **UI**: Study Goal & Streak calendar view, Repair/Freeze banner, Study Stamp camera/editor/gallery, AI Coach card in intervention overlays.

### M6 — Notification Batching, Widgets, Onboarding & Local Backup/Restore
- **Database**: Add `NotificationMetaData`, `NotificationUserTagData`, `NotificationChannelMetaData`, `NotificationHistoryData`, `NotificationCurrentTagData`. Import `res/raw/notification_channel_meta.json` (4,969 records).
- **Engines**:
  - `FocusNotificationListener` (3-step pipeline: C68 suppression -> Focus/Zen blocking -> NB 6-tier `COALESCE` tagger, WhatsApp silent/instant IDs, email channel grouping).
  - `DailyNotificationSendWorker` (`[540,780,1020,1320]` digest + 24h self-healing check) & `DailyNBClearOldDataWorker` (2-day cleanup with key-level exemption, 30-day history cleanup).
  - 9 Glance/RemoteViews Widgets (Usage Large/Small, Focus, Study Calendar, Phone Unlock, Study Goal & Rega Goal 14-state machine, Study Streak Small/Medium).
  - Onboarding flow (816-exam search over `seed/exams.json` + `exam_story_stats.json`, reading `feature_onboarding/domain/exam_search/*` during M6).
  - Local JSON/ZIP Backup & Restore via Android Storage Access Framework (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`).

---

## 4. Build & Verification Commands

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="/Users/krish/Library/Android/sdk"
cd /Users/krish/Developer/Regain/Focus
./gradlew :app:assembleDebug --offline
```

To run unit tests (once added in M1+):
```bash
./gradlew :app:testDebugUnitTest --offline
```
