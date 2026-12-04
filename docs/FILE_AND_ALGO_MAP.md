# Focus — Complete Regain File & Algorithm Reference Map

All Regain paths below are relative to `/Users/krish/Developer/Regain/`.
Authoritative bytecode source is `regain-smali/`; XML defaults are in `regain-decompiled/resources/res/xml/rc_defaults.xml`.

---

## Table of Contents
1. [Usage Stats, Phone Unlocks, App Categories & Impact Banner](#1-usage-stats-phone-unlocks-app-categories--impact-banner)
2. [Foreground Monitor (`MyMonitorService`), App Limits, Doom-Scroll, Proxy Launcher & Service Recovery](#2-foreground-monitor-mymonitorservice-app-limits-doom-scroll-proxy-launcher--service-recovery)
3. [Accessibility In-App Blocking Engine (`MyMonitorInAppBlockService`)](#3-accessibility-in-app-blocking-engine-mymonitorinappblockservice)
4. [Focus Timer, Pomodoro, Focus Schedules / Zen Mode, Floating Bubbles & Focus Music](#4-focus-timer-pomodoro-focus-schedules--zen-mode-floating-bubbles--focus-music)
5. [Study Goals, Streaks, Dynamic Launcher Icons, Study Stamps, AI Coach, Notification Batching, Widgets & OEM Permissions](#5-study-goals-streaks-dynamic-launcher-icons-study-stamps-ai-coach-notification-batching-widgets--oem-permissions)
6. [Remaining Exact Smali Pointers for M3 / M4 / M6](#6-remaining-exact-smali-pointers-for-m3--m4--m6)

---

## 1. Usage Stats, Phone Unlocks, App Categories & Impact Banner

### 1.1 `UsageStatsManager.queryEvents` & Event Sync Pipeline
- **Room DB & Repo:** `regain-smali/smali/ai/blox100/feature_app_usage_stats/data/data_source/AppUsageDatabase.smali` (v13, migrations in `regain-smali/smali/t.1/s.smali`, DAO `Ly1/r;` at `regain-smali/smali/y1/r.smali`, Repo `Lz1/n0;` at `regain-smali/smali/z1/n0.smali`). (`AppUsageStatsDatabase.smali` is an empty legacy stub.)
- **Zero `queryUsageStats` calls** in APK. Only `UsageStatsManager.queryEvents` is used:
  1. `regain-smali/smali/z1/a0.smali:117-309` (main stats sync in `Lz1/n0;`): keeps ONLY `eventType IN (1, 2, 10, 12)` (`ACTIVITY_RESUMED=1`, `ACTIVITY_PAUSED=2`, `NOTIFICATION_INTERRUPTION=10`, `NOTIFICATION_SEEN=12`) AND `packageName != null`, mapped via `Lqi/k;->w` (`regain-smali/smali_classes3/qi.1/k.smali:15632`) to `EventData(0, pkg, className ?: "", eventType, ts, yyyy-MM-dd)`.
  2. `regain-smali/smali/W1/l.smali:48-188` (foreground detector via `regain-smali/smali_classes3/xg.1/a.smali`).
  3. `regain-smali/smali_classes4/Vt/c.smali:10350-10717` (60s monitor helper skipping `"android"` and `"com.android.intentresolver"`).
- **Sync Pipeline (`Lz1/n0;->u`, `regain-smali/smali/z1/l0.smali`, `z1/G.smali`, `z1/i0.smali`, `z1/j.smali`):**
  - Mutex-guarded (`Lz1/n0;->d`) on `Dispatchers.IO`.
  - Deletes events older than `EVENT_DATA_EXPIRY_DAYS_TO_DELETE` (30 days = `30 * 86_400_000L`) when `deleteOld` is set.
  - `Lz1/G;` (`getEventDataLastSyncTime`): default `now - 8 * 86_400_000`. Queries `SELECT MAX(usage_timestamp) FROM EventData WHERE event_type in (1, 2)`.
    - If pref `EVENT_SYNC_RESET_V1` (default `true`): returns `now - 8d`.
    - Else if `maxTs != null && now > SharedPref(TODAY_EVENT_SYNC_RESET_EXPIRY_TIME)`: computes local midnight `resetStartTime`, queries `SELECT app_id FROM installed_apps_meta WHERE modified_at >= resetStartTime`, deletes today's `EventData` (preserving modified apps), sets `TODAY_EVENT_SYNC_RESET_EXPIRY_TIME = now + 30 min (1_800_000ms)`, returns `min(maxTs, resetStartTime)`.
  - Debounces if `(now - lastSync) / 1000 < 5`.
  - `Lz1/i0;(lastSync + 1, now)`: loops in 1-day (`86_400_000ms`) chunks calling `Lz1/a0;`, batch-inserts (`INSERT OR REPLACE`) in chunks of 5,000 (`Ly1/r;->e`), sets `EVENT_SYNC_RESET_V1 = false`.

### 1.2 Exact Event Pairing Algorithm (`regain-smali/smali/z1/n0.smali:3321-5902`, method `e`)
- `PREVIOUS_N_EVENTS_CHECK_FOR_USAGE_CALCULATION=3` and `NEXT_N_EVENTS_CHECK_FOR_USAGE_CALCULATION=3` are **hardcoded literal `3`** inside `Lz1/n0;->e`. No `SCREEN_NON_INTERACTIVE` or `KEYGUARD_HIDDEN` events are stored or paired.
- **Event Query (`Ly1/r;->a`):**
  ```sql
  SELECT * FROM EventData
  WHERE usage_timestamp >= :startTime AND usage_timestamp <= :endTime
    AND event_type IN (1, 2)
    AND app_id != :defaultHomeLauncherPkg
    AND class_name NOT IN ('android.service.dreams.DreamActivity')
  ORDER BY usage_timestamp ASC, id ASC
  ```
- **Pairing Pseudocode (`Lz1/n0;->e(events, startTime, endTime) -> Map<String, Long>?`):**
  ```kotlin
  val clampedEnd = min(endTime, System.currentTimeMillis())

  if (events.isEmpty()) {
      val prev = dao.getPrevEvents(startTime, limit = 1)
      return if (prev.isNotEmpty() && prev[0].eventType == 1) {
          mapOf(prev[0].appId to (clampedEnd - startTime))
      } else null
  }

  val usageMap = mutableMapOf<String, Long>()
  val lastResumeEventMap = mutableMapOf<String, Pair<Int, EventData>>() // "$appId-$className"
  val unpairedResumeList = mutableListOf<EventData>()
  var isFirstEvent = true
  var resumeCounter = 0

  for (ev in events) {
      if (ev.usageTimestamp < startTime || ev.usageTimestamp > clampedEnd) continue
      val key = "${ev.appId}-${ev.className}"

      if (ev.eventType == 1) { // ACTIVITY_RESUMED
          resumeCounter++
          unpairedResumeList.add(ev)
          lastResumeEventMap[key] = Pair(resumeCounter, ev)
          isFirstEvent = false
      } else if (ev.eventType == 2) { // ACTIVITY_PAUSED
          if (isFirstEvent) {
              val prev3 = dao.getPrevEvents(startTime, limit = 3)
              val match = prev3.firstOrNull { it.appId == ev.appId && it.className == ev.className }
              if (match != null && match.eventType == 1) {
                  usageMap[ev.appId] = (usageMap[ev.appId] ?: 0L) +
                      (ev.usageTimestamp - max(startTime, match.usageTimestamp))
              }
              isFirstEvent = false
          }
          val entry = lastResumeEventMap[key]
          if (entry?.second != null) {
              val lastResume = entry.second
              if ((resumeCounter - (entry.first ?: 0)) < 3) {
                  usageMap[lastResume.appId] = (usageMap[lastResume.appId] ?: 0L) +
                      (ev.usageTimestamp - lastResume.usageTimestamp)
                  unpairedResumeList.remove(lastResume)
              }
          }
          lastResumeEventMap.remove(key)
      }
  }

  for (r in unpairedResumeList) {
      val next = dao.getNextEvent(r.usageTimestamp, limit = 1)
      val updatedEnd: Long? = when {
          next.isEmpty() -> clampedEnd
          next[0].eventType == 1 || (next[0].appId == r.appId && next[0].className == r.className) ->
              min(clampedEnd, next[0].usageTimestamp)
          else -> null
      }
      if (updatedEnd != null) {
          usageMap[r.appId] = (usageMap[r.appId] ?: 0L) + (updatedEnd - r.usageTimestamp)
      }
  }
  return usageMap
  ```

### 1.3 `pm_usage_in_millis` & Category Splitting (`regain-smali/smali/z1/n0.smali:5904-7754` method `f`)
- **Eligible apps (`regain-smali/smali/c.smali`):** YouTube variants (`Lc;->K()`, `c.smali:2164-2244`) and Browsers (`Lc;->f()`, `c.smali:3950-4003`).
- **`productive_mode_events` (`regain-smali/smali/B1/l.smali`):** `PM_RESUME_EVENT = 1`, `PM_PAUSE_EVENT = 2`.
- **Algorithm (`Lz1/n0;->f`):** Queries `productive_mode_events` in `[startTime, endTime]`.
  - If empty: checks latest event overall; if `eventType == 1`, credits full `e(events, startTime, endTime)[appId]`.
  - If non-empty: pairs `1 -> 2` intervals (leading `2` starts at `startTime`, trailing open `1` ends at `endTime`), filters `events` to each `[pmStart, pmEnd]`, sums `e(filtered, pmStart, pmEnd)[appId]`.
- **Category splitting (`regain-smali/smali_classes3/lh.1/h.smali`, `u` & `v`):** For eligible apps whose category != `PRODUCTIVE`, splits into TWO entries: `(appCategory, totalUsage - pmUsage)` AND `(PRODUCTIVE, pmUsage)`.
- **Dead/legacy items in APK:** `HourlyAppUsage` has zero active writers; `ACTIVITY_SKIP_THRESHOLD_IN_MILLIS`, `MIN_IDLE_DURATION_IN_MILLIS`, `MIN_ACTIVE_DURATION_IN_MILLIS`, `WEE_HOUR_CUT_OFF_TIME_24H` are unused in bytecode.

### 1.4 Today Cache, Daily Totals & Worker
- **`app_usage_today` (`regain-smali/smali/z1/n.1.smali`):** 60s (`0xea60`) TTL cache; on miss, syncs events, computes `[today 00:00:00.000, now]` via `Lz1/n0;->d`, transactionally replaces `app_usage_today`.
- **`AppUsage` (`Lz1/n0;->o`, `r`, `regain-smali/smali/z1/T.smali`):** never saves today's date; reads deduplicate by `MIN(created_at)` per `(app_id, usage_date)`.
- **`DailyUsageSaveToDbWorker` (`regain-smali/smali_classes3/ai.1/blox100/workers/DailyUsageSaveToDbWorker.smali`):** `LXg/b;->a` (saves 7 days ending yesterday `23:59:59.999` on first run or `[lastSaved+1d, yesterday]` if `> 2d` gap) -> `LE1/f;->a` -> `LE1/o0;->a`.
- **`user_total_usage` (`regain-smali/smali/E1/o0.smali:780-899`):** excludes `ignore_app_usage`, moves `pm_usage_in_millis` into `PRODUCTIVE`, rounds via `Math.rint(ms / 60000.0).toInt()`.

### 1.5 Phone Lock/Unlock Counter
- **Files:** `PhoneLockUnlockEventDatabase.smali`, DAO `Llb/a;` (`lb.1/a.smali:350`), Repo `Lmb/c;` (`mb.1/c.smali`), `Lob/a;` (`LOCK`, `UNLOCK`).
- **Capture (`regain-smali/smali/d.1/H.smali:318-450`):** Dynamic `BroadcastReceiver` registered in `MyMonitorService.onCreate` (`MyMonitorService.smali:5653-5693`):
  - `Intent.ACTION_USER_PRESENT`: `MyMonitorService.Q0 = false`, inserts `(now, "UNLOCK", yyyy-MM-dd)`, refreshes `PhoneUnlockCountWidgetV1`.
  - `Intent.ACTION_SCREEN_OFF`: `MyMonitorService.Q0 = true`, inserts `(now, "LOCK", yyyy-MM-dd)`, refreshes widget.
  - `Intent.ACTION_SCREEN_ON`: `MyMonitorService.Q0 = false` (no DB write).
- **Today Unlock Query (`regain-smali/smali_classes3/mi.1/D.smali:870-1006`):**
  ```sql
  SELECT COUNT(*) FROM phone_lock_unlock_event
  WHERE event_timestamp >= :todayStartMs AND event_timestamp <= :todayEndMs AND event_type = 'UNLOCK'
  ```

### 1.6 App Category & Distracting/Ignored App Resolution
- **Exact Enum `LB1/a;` (`regain-smali/smali/B1/a.smali`):** `"distracting"`, `"productive"`, `"non_distracting"`, `"ignore_app_usage"` (fallback `"non_distracting"`).
- **Authoritative SQL Resolution (`Lz1/n0;->l`, `LE1/j;->a`, `LE1/l;->a`):**
  `COALESCE(uac.user_category, rac.regain_category, 'non_distracting')`
  Priority: `UserAppCategory` > `RegainAppCategory` > `'non_distracting'`.
- **Offline Seed (`regain-smali/smali/R0/a.smali`):** If `SELECT COUNT(*) FROM RegainAppCategory` is `0`, loads `res/raw/app_category_offline.json` (1,000 entries, plus in `Focus/` we load `assets/seed/apps.json` with 1,039 entries), filters to installed apps, inserts into `RegainAppCategory`.
- **Onboarding Pre-Selected Distracting List (`regain-smali/smali/D3/e.smali:383-1448`):**
  Unions `PRE_SELECTED_DISTRACTING_APP_LIST` (15 packages) + SQL `distracting` apps, computes 7-day avg usage, filters `avgMins >= AVERAGE_SCREEN_TIME_PER_DAY_IN_MINS` (5 mins), intersects installed apps, excludes apps already having limits.

### 1.7 Before-Regain & Impact Banner Calculation
- **Core `BeforeAfterRegainUsageStats` SQL (`regain-smali/smali/E1/j.1.smali:780-939`):**
  ```sql
  WITH distracting_apps AS (
      SELECT iam.app_id FROM installed_apps_meta iam
      LEFT JOIN UserAppCategory uac ON iam.app_id = uac.app_id
      LEFT JOIN RegainAppCategory rac ON iam.app_id = rac.app_id
      WHERE COALESCE(uac.user_category, rac.regain_category, 'non_distracting') = 'distracting'
  ),
  pre_regain AS (
      SELECT COALESCE(SUM(bru.pre_regain_usage_in_mins), 0) AS total_pre_regain
      FROM before_regain_usage bru
      INNER JOIN distracting_apps da ON bru.app_id = da.app_id
      WHERE bru.pre_regain_usage_in_mins IS NOT NULL
  ),
  all_after_regain AS (
      SELECT AVG(utu.phone_total_usage_in_mins) AS avg_all_usage,
             AVG(utu.phone_total_distracting_usage_in_mins) AS avg_distracting_usage
      FROM user_total_usage utu
  ),
  saved_stats AS (
      SELECT SUM(CASE WHEN u.phone_total_distracting_usage_in_mins < p.total_pre_regain
                      THEN p.total_pre_regain - u.phone_total_distracting_usage_in_mins ELSE 0 END) AS total_saved,
             SUM(CASE WHEN u.phone_total_distracting_usage_in_mins < p.total_pre_regain
                      THEN 1 ELSE 0 END) AS num_days_saved
      FROM user_total_usage u CROSS JOIN pre_regain p
  )
  SELECT
      CAST(p.total_pre_regain AS INTEGER) AS beforeRegainDistractingUsageInMins,
      CAST(a.avg_all_usage AS INTEGER) AS afterRegainDailyUsageInMins,
      CAST(a.avg_distracting_usage AS INTEGER) AS afterRegainDailyDistractingUsageInMins,
      CAST(ss.total_saved AS INTEGER) AS totalMinsSaved,
      CAST(CASE WHEN ss.num_days_saved > 0 THEN ss.total_saved / ss.num_days_saved ELSE 0 END AS INTEGER) AS avgTotalMinsSaved
  FROM pre_regain p CROSS JOIN all_after_regain a CROSS JOIN saved_stats ss
  ```
- **Time Saved Daily (`regain-smali/smali_classes4/nt.1/b.smali`):**
  - `timeSavedDailyMins = (beforeRegainDistractingUsageInMins ?: 0) - (afterRegainDailyDistractingUsageInMins ?: 0)`
  - `totalHoursSaved = (totalMinsSaved ?: 0) / 60`
- **Pre-Regain Baseline (`LE1/T;->a`, `LE1/d.1.smali:786-4686`):**
  - Looks back `[midnight(installTime - 7d), midnight(installTime) - 1ms]` for all `DISTRACTING` apps: `avgMins = (sum(usageInMillis) / 60000.0) / numDaysWithData`.
  - Fallback when empty: `res/raw/avg_usage_data_before_our_app.json` (`{packageName: avgMinutes}`).

---

## 2. Foreground Monitor (`MyMonitorService`), App Limits, Doom-Scroll, Proxy Launcher & Service Recovery

### 2.1 Dual-Loop Polling & Yield Handshake
- **Files:** `MyMonitorService.smali` (`rg/G0.smali`), `MyMonitorInAppBlockService.smali` (`rg/l0.smali`), `xg.1/a.smali`, `W1/l.smali`, `T2/X.smali` (`C68PendingAlarmGuard` 750ms), `wu/b.smali` (`OVERLAY_WHITELIST_CLASS_NAMES`), `G/f.smali` (`UNSUPPORTED_APPS`), `D/g.smali` (`app_heartbeat`).
- **Critical Architecture:**
  - `MyMonitorInAppBlockService.onAccessibilityEvent()` is a **no-op (`return-void`)**.
  - Both `MyMonitorService` (`Lrg/G0`) and `MyMonitorInAppBlockService` (`Lrg/l0`) run 900ms coroutine loops (`CHECK_APP_INTERVAL_IN_MS = 900`) calling `Lxg/a;->a(Context)` (`UsageStatsManager.queryEvents`).
  - `MyMonitorInAppBlockService` stamps `blockServiceCheckLastHeartBeat = now` every tick.
  - `MyMonitorService.f()` returns `true` iff `now - blockServiceCheckLastHeartBeat < 5000ms`. When `true`, `MyMonitorService` **yields completely** (except auto-dismissing its own `AppLimitWindow`) so `MyMonitorInAppBlockService` is the sole runner of `LJ8/c0.d()` plus Accessibility-only checks.
  - Both loops skip when `MyMonitorService.Q0 == true` (screen off).
- **Foreground Detector (`Lxg/a;->a` + `LW1/l`):**
  - Fast incremental cache (`TTL = 45,001 ms`): queries `deltaSec = ((now - lastQueryTs)/1000 + 2)` in `1..300s`; if `ACTIVITY_RESUMED (1)` not cancelled by `ACTIVITY_PAUSED (2)` for same pkg, caches and returns; else if cached pkg not paused, advances `lastQueryTs = max(lastQueryTs, now - 15_000)`.
  - Progressive fallback windows: `[60, 600, 1200, 3600, 86400]` seconds. Priority: `normalFlow` (latest unclosed `1`) -> `quickSwitchFlow` (orphaned `1` with `<= 3` intervening distinct apps) -> `finalFlow` (last event).
- **Event Deduplication:** Drops `event.usageTimeStamp <= MyMonitorService.L0` (timestamp of last overlay launch), drops `eventType == 2` (`ACTIVITY_PAUSED`), skips if `C68PendingAlarmGuard.a(appId)` returns `true`.
- **`OVERLAY_WHITELIST_CLASS_NAMES` (`Lwu/b;->j`):** CSV list + 8 hardcoded Regain activities (`PMTagOverlayActivity`, `AccessibilityPermissionActivity`, `BlockShortsOverlayActivity`, `FTOverlayActivity`, `PermissionStepsOverlayActivity`, `SubscriptionActivity`, `OverlayActivitySupportsLandscape`, `BlockProtectionActivity`).
- **Heartbeats:** Every 30 min (`1_800_000ms`) writes `app_heartbeat`; every 10 min writes SP `MONITOR_SERVICE_HEART_BEAT`; every 5s writes SP `MONITOR_LAST_POLL_AT` (startup gap `> 3000ms` logs `BlindWindow`).

### 2.2 Exact Blocking / Intervention Priority Order (`LJ8/c0;->d()`, `regain-smali/smali/J8/c0.smali`)
Returns `LI8/a` (`OverlayShowDecision`) with state `LI8/b`:
1. **Global Pause** (`isRegainPaused`) -> `DO_NOTHING`.
2. **Whitelisted Activity Class** (`Lwu/b;->j(className)`) -> if FT active & non-self: `MINIMIZE_FT_OVERLAY`; if FT active & self & `!strictAppLimit`: `HIDE_FT_OVERLAY`; else `DO_NOTHING`.
3. **Active Focus Timer / Focus Schedule / Zen Mode Session** (`ftSession != null`):
   - Overlay permission check `LJ8/c0;->a(ftSession)`.
   - Fresh event (`now - ts <= 2000ms`) in allowed app -> `DO_NOTHING`.
   - **FT Break** (`LYc/q.y`): `SHOW_FT_OVERLAY` (if self + launcher blocked) or `MINIMIZE_FT_OVERLAY` (unless strict app limit exceeded).
   - **Settings OEM App-Lock Allowlist** (`LJ8/c;->a`: `appId in settingsApps` and `appId`/`className` contains `"accesscontrol"`, `"appunlock"`, `"applock"`, `"biometric"`, `"credential"`, `"fingerprint"`, `"password"`) or `settingsBlockDeferUntil > now` -> `MINIMIZE_FT_OVERLAY` / `DO_NOTHING`.
   - **FT Granular Restrictions** (`m0.a(appId)`): `HANDLE_FT_BLOCK_SHORTS` -> `HANDLE_PRODUCTIVE_MODE` / `HANDLE_BROWSER_PRODUCTIVE_MODE`.
   - **FT Blocked App:** Productive Mode (if enabled) -> else `SHOW_FT_OVERLAY` (if launcher blocked & not settings) -> else `SHOW_FT_OVERLAY_IN_ACTIVITY` (or `HIDE_FT_OVERLAY` if expired).
   - **FT Non-Blocked App:** Productive Mode -> `isLauncherOrRecentsBlocked` (`LJ8/c;->b`) -> `SHOW_FT_OVERLAY` -> Self app (`!isPaused`) -> `SHOW_FT_OVERLAY_IN_ACTIVITY` -> if `isStrictAppLimit` falls through to Step 7 (App Limit), else `MINIMIZE_FT_OVERLAY`.
4. **Standalone Productive Mode** (`LXo/k;->u(appId)`): if enabled AND (`!isStrictAppLimitExceeded || isYouTube`) -> `HANDLE_PRODUCTIVE_MODE`.
5. **Focus Schedule / Zen Mode Auto-Start** (`activeZenMode != null && ftSession == null`): if `status != ENDED`, not failed, and `appId in blockedApps` -> starts Scheduled Stopwatch `FocusTimerSession`, clears app-limit snoozes (`LY0/P;->a`), returns `DO_NOTHING` (next 900ms tick enforces Step 3).
6. **Educational App FT Notification** (`educationalAppIds.contains(appId) && s3.a()`).
7. **App Limit / App Reminder / Doom-Scroll / Reality-Check** (`appLimit != null`).

### 2.3 App Limit & App Reminder Engine
- **Files:** `AppLimitDatabase.smali`, `AppLimit.smali`, `S0/{b..l}.smali`, `w0.1/a.smali`, `Y0/{g,e,j,r,P}.smali`, `OverlayActivity.smali`, `K8/e.smali` (`AppLimitWindow`), `g7.1/{U,B,V}.smali`, `Vd/E.smali`, `n7.1/{x,n,o}.smali`, `u1/c.smali`, `d.1/D.smali`, `i1.1/g.smali`, `d1/u.smali`, `r1.1/j.smali`, `Wv/c.smali`, `Cc/b.smali`.
- **Key Column Semantics:**
  - `eu_total` from `app_limit_mins`: `<60 -> 1`, `60..89 -> 2`, `90..119 -> 3`, `120..149 -> 4`, `>=150 -> 5` (`LY0/j.b`).
  - `difficulty`: `NORMAL` (App Reminder snooze gates + daily limit) vs `EASY` (daily limit only).
  - `snooze_expiry_time`: fast-path cache updated to `min(nextMidnight, now + remainingMs)`; skips DB/usage re-evaluation while `snooze_expiry_time > now && (snooze_expiry_time - now) / 1000 > 11`.
  - `eu_today_reset_expiry`: if `now > eu_today_reset_expiry`, resets `eu_today = 0` and sets next midnight (`LY0/r.c`).
  - `is_strict_mode_enabled` / `strict_mode_expiry_time`: forces `enabled = 1`, clears `pause_expiry_time`, `snooze_*`, `ignore_limit_expiry_time`.
- **Decision Tree (`LJ8/c0.d` Step 7 -> `i()` -> `g()`):**
  ```kotlin
  if (now > appLimit.euTodayResetExpiry) resetEuToday(appId, 0, nextMidnight)
  if (!appLimit.enabled || (appLimit.pauseExpiryTime ?: 0L) > now) return DO_NOTHING

  if (appLimit.difficulty == Difficulty.EASY) {
      if (snoozeExpiry > now && (snoozeExpiry - now) / 1000L > 11L) return DO_NOTHING
      val (todayUsageMs, waitSecs) = M8_b.A(appId)
      if (todayUsageMs < limitMs) {
          updateSnoozeExpiry(appId, min(nextMidnight, now + (limitMs - todayUsageMs)))
          return DO_NOTHING
      }
      return evaluateSnoozeAndDecide() // i()
  } else { // NORMAL
      if (snoozeStartTime != null && !isSameCalendarDate(snoozeStartTime, now)) {
          return buildDecision(isDateChanged = true) // g()
      }
      if (snoozeStartTime == null || snoozeSelectedTimeMs == null) {
          return buildDecision(isFirstOverlay = true)
      }
      if (snoozeExpiry > now && (snoozeExpiry - now) / 1000L > 11L) return DO_NOTHING
      val usageSinceSnoozeMs = E1_g.b(appId, snoozeStartTime, now)
      if (usageSinceSnoozeMs / 1000L > snoozeSelectedTimeMs / 1000L) {
          return buildDecision(overUsedMs = usageSinceSnoozeMs - snoozeSelectedTimeMs)
      } else {
          updateSnoozeExpiry(appId, min(nextMidnight, now + (snoozeSelectedTimeMs - usageSinceSnoozeMs)))
          return DO_NOTHING
      }
  }

  // g() buildDecision():
  val (todayUsageMs, rawWaitSecs) = M8_b.A(appId)
  val openWaitTime = if (isFirstOverlay) 0 else rawWaitSecs
  val limitLeftMs = (appLimitMins * 60_000L) - todayUsageMs
  return when {
      isIgnoreLimitActive -> if (openWaitTime > 0) SHOW_GAME_REGA_OVERLAY else SHOW_GAME_OVERLAY
      limitLeftMs in 1..59_999L -> DO_NOTHING(showActiveBlockFloatingBubble = true)
      limitLeftMs <= 0L -> SHOW_LE_OVERLAY
      openWaitTime > 0 && SHOW_LR_REGA_OVERLAY -> SHOW_GAME_REGA_OVERLAY
      else -> SHOW_GAME_OVERLAY
  }
  ```
- **Snooze Chips & Wait Timers (`Lg7/U.j`, `Lc.D`, `LVd/E.s`):**
  - Chips: `[1, 2, 5, 10, 20].filter { it >= minVal }` where `minVal = if (limitLeftMins >= 2 || isIgnoreLimitActive) 2 else 1`.
  - Per-chip wait duration (`waitTimeInMillis`): `1m -> 1000ms`, `2m -> 3000ms`, `5m -> 3000ms`, `10m -> 7000ms`, `20m -> 7000ms` (fallback `2000ms`).
  - Lock countdown runs iff `IS_LR_WAIT_TIME_ENABLED && gameOverlayData.openWaitTime > 0`, animating `1.0f -> 0.0f` and unlocking at `<= 0.03f`.
- **Limit Exceeded CTAs (`Ln7/n`, `Lu1/c`, `Ln7/o`, `Ld/D`):**
  - Emergency Use (`eu_total - eu_today > 0`): `eu_today++`, grants **5 min** (`300_000ms`) snooze, keeps streak.
  - Ignore Limit: sets `ignore_limit_expiry_time = tomorrowMidnight - 1ms`, resets `streak_start_timestamp = tomorrowMidnight`, grants **10 min** (`600_000ms`) snooze.
  - One More Min notification action: sets `one_more_min_start_time = now`, `snooze_start_time = now`, `snooze_selected_time_ms = 60_000ms`.
- **Suggested App Limit (`LWv/c.h` + `LCc/b.j`):**
  - Sums last 7 days usage (past days weighted `0.75`), divides by `size` to `avgMins`, rounds up to nearest 20 (`max(20, ceil(avgMins / 20.0) * 20)`).

### 2.4 Doom-Scroll Detection & Reality-Check (`regain-smali/smali/M8/b.smali`, `LJ8/D.smali`)
```kotlin
// LM8/b.A(appId) -> Pair(todayUsageMs, waitTimeSecs)
if (now < sp.getLong("rega_overlay_expiry_time", 0L)) return Pair(todayUsageMs, 0) // 30m cooldown
if (floor(todayUsageMs / 60_000.0) >= appLimit.appLimitMins) {
    return Pair(todayUsageMs, 7) // APP_LIMIT_REACHED_WAIT_TIME
}
// Sums usage over FIRST window minsList[0] = 30 min:
val recentUsageMs = queryWindowUsage(appId, events, now - 30 * 60_000L, now)
// DOOM_SCROLL_MINUTES = [30, 20, 10], DOOM_SCROLL_WAIT_TIME = [7, 5, 3], DOOM_SCROLL_THRESHOLD = 0.8
for (i in minsList.indices) {
    if (recentUsageMs > minsList[i] * 60_000L * 0.8) return Pair(todayUsageMs, waitList[i])
}
return Pair(todayUsageMs, 0)
// Defaults: > 24.0m -> 7s | > 16.0m -> 5s | > 8.0m -> 3s | else -> 0s
```
- Dismissing/continuing `GameRegaOverlay` sets `rega_overlay_expiry_time = now + 1_800_000ms` (30 min).

### 2.5 `ProxyLauncherActivity` & Launcher/Recents Blocking
- **Files:** `ProxyLauncherActivity.smali`, `c.1/h1.smali`, `UserSelectedLauncherEntity.smali`, `Hc/{a,b}.smali`, `Nr/i.smali`, `C0/d.smali`, `Xo/s.smali`, `J8/c.1.smali`.
- Manifest: `ProxyLauncherActivity` (`Theme.NoDisplay`, `enabled="false"`, `excludeFromRecents="true"`, `noHistory="true"`, `ACTION_MAIN` + `CATEGORY_HOME`).
- Setup captures current system HOME via `PackageManager.resolveActivity` (ignoring `priority == -1000` resolver), saves to `user_selected_launcher(id=1)`, enables `ProxyLauncherActivity`.
- `onResume()` of BaseActivity syncs `ProxyLauncherActivity` enabled state to `isRegainDefaultLauncher`.
- `ProxyLauncherActivity.onCreate` forwards to saved `ComponentName` (guarding against self-loop) with `FLAG_ACTIVITY_NEW_TASK` and `finish()`.
- `LJ8/c;->b` (`isLauncherOrRecentsBlocked`): during active FT/Zen with `isLauncherBlocked == true`, returns `true` if `pkg` == self or contains `"launcher"`, `"quickstep"`, `"trebuchet"`, or `pkg`/`cls` contains `"recents"`, `"recentapps"`, `"overview"`, `"fallbackrecents"` -> forces `SHOW_FT_OVERLAY`.

### 2.6 Service Recovery, Boot & Time-Tamper Receivers
- **`BootCompletedReceiver`** (`BootCompletedReceiver.smali`): checks `android:get_usage_stats` AppOp; if `!MyMonitorService.K0`, enqueues expedited `CheckServiceWorker` (`trigger_source="boot_completed"`); reschedules FT/Schedule alarms; updates widgets.
- **`AppStartReceiver`** (`ACTION_MY_PACKAGE_REPLACED`): starts `CheckServiceWorker` + `AppUpdateTasksWorker` (reschedules alarms + refills missing FT stats).
- **`CheckServiceWorker`** (`CheckServiceWorker.smali`): runs periodically (`SERVICE_CHECK_INTERVAL_IN_MINUTES=10`, WorkManager 15m floor). Checks `ActivityManager.getRunningServices` for `MyMonitorService`; if down & UsageStats granted, promotes worker (`foregroundServiceType="specialUse"`), starts `MyMonitorService`, polls `MyMonitorService.K0` every 100ms up to 5000ms.
- **`TimeChangedReceiver`** (`ACTION_TIME_SET` -> `LVt/c;->l`): anti-tamper guard! Detects manual clock manipulation, resets usage baseline, **forcibly ends active Focus session**, and notifies `"Your Focus session ended since the clock time was changed"`.
- **`TimeZoneChangedReceiver`** (`ACTION_TIMEZONE_CHANGED` -> `Lrf/d0;->c`): reschedules all Focus Schedule notifications for next 7 days.

---

## 3. Accessibility In-App Blocking Engine (`MyMonitorInAppBlockService`)

### 3.1 Architecture & Spatial Coordinate Bucketing
- **Files:** `MyMonitorInAppBlockService.smali` (44,908 lines), `rg/{l0,Y,W,Z,a0,E,F,B,C,L,Q,S,U,M,u,v,w,i0}.smali`, `Y/b.smali` (`TYPE_ACCESSIBILITY_OVERLAY = 0x7f0 = 2032`), `K8/{z,e,u,B}.smali`, `W1/d.smali`, `sg/{a,b,c,j}.smali`, `a2.1/{y,r}.smali`, `vg/{a..g}.smali`.
- **`accessibility_service_config.xml`:** `typeAllMask`, `feedbackGeneric`, `notificationTimeout="500"`, `flagRetrieveInteractiveWindows|flagReportViewIds|flagIncludeNotImportantViews|flagDefault`, `canRetrieveWindowContent="true"`.
- **`onAccessibilityEvent` is empty (`return-void`).** Driven by 900ms coroutine loop (`rg/l0.smali`) polling `Lxg/a` (`UsageStatsManager.queryEvents`), updating `blockServiceCheckLastHeartBeat`, skipping when `Q0 == true` (screen off).
- **Spatial Coordinate Bucketing (`convertToHashMap` L39386, `getMergedHashMap` L41167):**
  - BFS over `rootInActiveWindow` (capped at `MAX_TREE_WALK_NODES = 2000`).
  - Groups nodes by `verticalMidpoint = rint((left+right)/2)` (or `left` in landscape YT) and `horizontalMidpoint = rint((top+bottom)/2)`.
  - `TreeMap` merges adjacent keys within `<= 10 px` under first key. Clamps `maxRight = min(treeMaxRight, max(windowBounds.right, displayMetrics.widthPixels))`.

### 3.2 Shorts / Reels / Spotlight Blocker (`feature_block_shorts`)
- **Supported 15 Packages (`regain-smali/smali/c.smali`):**
  - **YouTube Shorts (`"BLS"`, 9):** `com.google.android.youtube`, `app.revanced.android.youtube`, `app.rvx.android.youtube`, `com.gold.android.youtube`, `app.rex.android.youtube`, `com.rvx.android.youtube`, `com.rve.android.youtube`, `com.gbox.com.google.android.youtube`, `com.ktd.android.youtube`
  - **Instagram Reels (`"BLR"`, 2):** `com.instagram.android`, `com.instagram.lite`
  - **Snapchat Spotlight (`"BSL"`, 2):** `com.snapchat.android`, `com.snap.android`
  - **Facebook Reels (`"BFBR"`, 2):** `com.facebook.katana`, `com.facebook.lite`
- **Difficulty (`Lx/d`):** `NORMAL` blocks 1st short/reel immediately (forced during FT); `EASY` allows 1st, blocks on scroll.
- **Detection Heuristics:**
  - Multilingual action-column tokens (`getShortsReelsText` + `a2.1/y.smali` 1,921 strings): `"like"`, `"dislike"`, `"comment"`, `"share"`, `"remix"`, `"try remix"`, `"like button"`, `"view comments"`, `"send"`, `"whatsapp"`, `"navigate to your reels"`, `"reactions"`, `"comments"`, `"shares"` (+ `"more"` except YT).
  - **Instagram:** aborts if `excludedViewId = "com.instagram.android:id/layout_comment_thread_edittext"` exists; `minMatches = 3`.
  - **Snapchat:** `requiredViewId = "com.snapchat.android:id/0_resource_name_obfuscated"` (non-null text, `>= 3`) + `containerViewId = "com.snapchat.android:id/spotlight_container"` (`> 0`) + `columnX >= 0.75 * maxRight`, OR keyword column match (`minMatches = 3`).
  - **Facebook:** `minMatches = 3`.
  - **YouTube:** runs in `getYoutubeChannelNameAndContentType(true)` only if neither homepage nor long-video channel matched (`minMatches = 3`, `excludeMore = true`).
  - **Geometric Check (`getTopShortContentMatchingGroupKey`):** requires `distinctMatches >= 3`, all matched nodes on-screen (`0 <= left < maxRight && right > 0`), all sharing exact same `left` px coordinate, and `columnX >= 0.75 * maxRight` (rightmost 25%).
  - **Scroll Detection (`extractNumbersFromReels` + `checkIfScrolled`):** extracts numeric counts (supporting `K`/`M` suffixes `x1000`); checks symmetric diff ignoring `|a - b| <= 2` live like-tick jitter.
- **Enforcement (`showBLOverlay`):** `1000ms` cooldown -> `resetReels()` -> `performGlobalAction(GLOBAL_ACTION_BACK)` -> `ContentBlockWindow` (`TYPE_ACCESSIBILITY_OVERLAY`) / `BlockShortsOverlayActivity`.

### 3.3 Website Blocker (`feature_block_website`)
- **8 Supported Browsers & Address-Bar View IDs (`c.c()`, `c.d()`):**

| Browser Package | URL Address-Bar `viewIdResourceName` | Edit-Mode Guard `viewIdResourceName` |
|---|---|---|
| `com.android.chrome` | `com.android.chrome:id/url_bar` | `com.android.chrome:id/url_action_container` |
| `com.brave.browser` | `com.brave.browser:id/url_bar` | `com.brave.browser:id/url_action_container` |
| `com.microsoft.emmx` | `com.microsoft.emmx:id/url_bar` | `com.microsoft.emmx:id/url_action_container` |
| `com.opera.browser` | `com.opera.browser:id/url_field` | `com.opera.browser:id/right_state_button` |
| `com.duckduckgo.mobile.android` | `com.duckduckgo.mobile.android:id/omnibarTextInput` | `com.duckduckgo.mobile.android:id/clearTextButton` |
| `org.mozilla.firefox` | `ADDRESSBAR_URL_BOX` *(Compose testTag)* | `null` |
| `com.sec.android.app.sbrowser` | `com.sec.android.app.sbrowser:id/location_bar_edit_text` | `null` |
| `com.zoho.primeum.stable` | `com.zoho.primeum.stable:id/url_bar` | `null` |

- **Extraction & Domain Normalization (`getWebsiteDomain` + `Lnt/a;->y,P`):**
  - Uses `findAccessibilityNodeInfosByViewId` (or BFS up to 2000 nodes for Compose testTag `ADDRESSBAR_URL_BOX`).
  - Aborts if edit-mode guard node is present on phones (`!isTablet`).
  - Prepends `https://` if missing, parses `URL(s).host`, strips leading `^www\.` and `^m\.`.
- **Matching:** Exact match in `blocked_domain_details` (`is_blocked = 1`), or `blocked_website_config` (`type` in `adult`, `productive`, `distracting`, `others`). *(In `Focus/`, replace remote `/wb/get_website_category` check with local `websites.json` seed lookup + user blocklist.)*
- **4-Stage Verified Covered Exit (`LK8/u` + `LFu/c;->D`):**
  Overlay becomes touch-passthrough while remaining visually covering, polling every 100ms (x10) until `LEFT_BLOCKED_PAGE` or `ADDRESS_BAR_CLEARED`:
  - Stage 0: 3x50ms check if already left.
  - Stage 1: `GLOBAL_ACTION_BACK`.
  - Stage 2: Focus URL bar (`ACTION_CLICK` `0x10`) + `ACTION_SET_TEXT` (`0x200000`, `""`).
  - Stage 3: `GLOBAL_ACTION_HOME`.

### 3.4 YouTube & Browser Productive (Study) Mode (`feature_productive_mode`)
- **YouTube View IDs (`vg.1/*`):**
  - Video page: `com.google.android.youtube:id/watch_panel_scrim`
  - Homepage logos: `com.google.android.youtube:id/logo`, `com.google.android.youtube:id/youtube_logo`
  - Homepage tabs: `com.google.android.youtube:id/pivot_bar` (first Button child `isSelected`), `com.google.android.youtube:id/tabs_bar_text_tab_view` (`isSelected`)
  - Mini-player: `floaty_bar_controls_view`, `floaty_close_button`, `floaty_play_pause_button`, `modern_miniplayer_close` (auto-closed in PM via click)
  - Play/Pause: `player_control_play_pause_replay_button` / `floaty_play_pause_button`
  - Ad markers (`vg.1/g`): `"skip ad"`, `"skip ads"`, `"visit advertiser"`, `"close ad panel"`, `"sponsored"`, `"ads by google"`.
- **Homepage Detection (`isYTHomePage`):** `EXPLORE_MENU` (localized `"explore menu"`) OR (`hasYoutubeLogo && isYTHomePivotSelected == true && isYTFirstTopTabSelected != false`) -> `showPMDiversionScreen`.
- **3-Pass Channel & `@handle` Extraction (`findYTChannelName`):**
  - Pass A (`findChannelNameFromNodeDetails`): rejects `"Action menu"`; detects `@handle` (`text == contentDesc`, starts with `@`, no space); extracts channel from localized `"Subscribe to <channel>"` regex when `isVideoPage && ImageView`.
  - Pass B (`detectHandleFromNodes`): matches row with `@handle` (`^(@\S+)(?: \+\d+)?$`, `len <= 50`) + numeric `"views"` + `"more"`.
  - Pass C (`hasValidChannelButton`): finds `Button`/localized `"subscribe"`, extracts node between `ImageView` avatar and Button/subscriber count, rejecting timestamps (`ago`/`hours`/`minutes`) & bullet `\u2022`.
  - Multi-collab & handle regexes: `@[A-Za-z0-9_.\-]{1,50}` and `and \d+ (more|others?)|\s\+\d+(\s|$)`.
- **Allowlist Matching:** Checks `productive_mode_channel_meta_data`, `productive_mode_allowed_key_words`, `pm_whitelisted_keywords`, `productive_mode_tags`, `pm_allowed_websites` (+ in `Focus/`, local `seed/productive_channels.json` 9,995 names + `seed/youtube_channels.json` + `seed/websites.json`). Blocks via `performBackPress()` + 100ms delay + `ContentBlockWindow` (`PMBlockScreenData`).

### 3.5 Anti-Bypass & Strict Mode Protections
- **17 OEM Security/Permission Packages (`regain-smali/smali/c.smali` `c.s()`):**
  `com.oplus.securitypermission`, `com.coloros.securitypermission`, `com.coloros.safecenter`, `com.oplus.safecenter`, `com.coloros.phonemanager`, `com.oplus.phonemanager`, `com.miui.securitycenter`, `com.miui.securitycore`, `com.lbe.security.miui`, `com.samsung.android.sm`, `com.samsung.android.sm_cn`, `com.vivo.permissionmanager`, `com.iqoo.secure`, `com.vivo.abe`, `com.huawei.systemmanager`, `com.android.permissioncontroller`, `com.google.android.permissioncontroller`.
- **Keywords (`a2.1/y.smali`):** localized `"device admin"`, `"device administrator"`, `"deactivate"`, `"uninstall"`, `"app info"`, `"force stop"`.
- **Features (`x/e.smali`):** `UNINSTALL_PROTECTION ("UP")`, `BLOCK_SPLIT_SCREEN ("BSS")`, `BLOCK_FLOATING_WINDOW ("BFW")`.
- **Enforcement:** `MyMonitorInAppBlockService` runs `checkSplitScreenAndFloatingWindowProtection()` on every 900ms poll and `checkAnOpenBlockProtectionOverlay()` when `settingsApps.contains(appId)`, launching `blockProtectionWindow` (`TYPE_ACCESSIBILITY_OVERLAY`) / `BlockProtectionActivity`. `RegainDeviceAdminReceiver` declares `<force-lock/>`.

---

## 4. Focus Timer, Pomodoro, Focus Schedules / Zen Mode, Floating Bubbles & Focus Music

### 4.1 Config Defaults, Enums & Event Codes
- **Files:** `FocusTimerDatabase.smali`, `FocusTimerConfig.smali`, `LO3/W1.smali`, `LT3/b.smali`, `use_case/{d,f,m0,T,Q,t,H3}.smali`, `Pm/B.smali`, `FocusTimerNotificationService.smali`, `FTOverlayActivity.smali`, `FTOverlayService.smali`, `ActiveBlocksFloatingButtonService.smali`, `W3/{G,d,i0}.smali`, `Q3/I.smali`, `MediaPlayerService.smali`.
- **`FocusTimerConfig` defaults (`id = 1`):**
  Timer `25m` (`1_500_000ms`), Break `5m` (`300_000ms`), Breaks allowed `1`, Pomodoro focus `25m`, short break `5m`, long break `10m` (`600_000ms`), `roundsPerCycle = 3`, music `NO_SOUND`, mode `TIMER`.
- **Mode (`LQ3/p`):** `TIMER`, `STOPWATCH`, `POMODORO`.
- **Status (`LQ3/A0`):** `ACTIVE`, `COMPLETED`, `SAVED`, `DELETED`.
- **`focus_timer_events.event_type` (`LQ3/o`):** `1 = FT_RESUME_EVENT` (start/resume/break end), `2 = FT_PAUSE_EVENT` (pause/finish), `3 = FT_START_BREAK_EVENT` (break / Pomodoro short break), `4 = FT_START_LONG_BREAK_EVENT` (Pomodoro long break).
- **`FTAction` (`LQ3/k`):** `START(0)`, `END(1)`, `BREAK_START(2)`, `BREAK_END(3)`, `PAUSE(4)`, `RESUME(5)`, `HEARTBEAT(6)`, `DELETE(7)`.
- **`focus_timer_allowed_apps.access_control` (`LQ3/a`):** `BLOCKED`, `ALLOWED`, `RESTRICTED` (`zen_mode_config_id = 0` for ad-hoc FT, `> 0` for Schedule).
- **`focus_timer_app_restrictions.restriction_type` (`LQ3/w0`):** `YOUTUBE_SHORTS`, `YOUTUBE_HOMEPAGE`, `YOUTUBE_DISTRACTING_CHANNELS`, `BROWSER_ADULT_SITES`, `BROWSER_DISTRACTING_SITES`. (Rule in `use_case/m0`: `YOUTUBE_DISTRACTING_CHANNELS` implies `YOUTUBE_SHORTS`.)

### 4.2 Net Focus Duration, Excess-Break Credit & Midnight Splitting (`LT3/b`)
```kotlin
fun computeFocusStats(events: List<FocusTimerEventData>, isOngoing: Boolean, breakDurMs: Long, longBreakDurMs: Long) {
    var resumeTime: Long? = null
    var breakStartTime: Long? = null
    var breakType: Int? = null

    fun closeBreakAndCreditExcess(endTs: Long) {
        val bStart = breakStartTime ?: return
        val maxAllowed = if (breakType == 4) longBreakDurMs else breakDurMs
        val elapsed = endTs - bStart
        val actualBreak = min(elapsed, maxAllowed)
        if (elapsed > actualBreak) {
            addFocusTimeSplitByMidnight(bStart + actualBreak, endTs)
        }
        breakStartTime = null; breakType = null
    }

    for (ev in events) {
        val ts = ev.trustedTimeStamp ?: ev.eventTimeStamp
        when (ev.eventType) {
            1 -> { closeBreakAndCreditExcess(ts); resumeTime = ts }
            2 -> { resumeTime?.let { addFocusTimeSplitByMidnight(it, ts) }; resumeTime = null; closeBreakAndCreditExcess(ts) }
            3, 4 -> {
                resumeTime?.let { addFocusTimeSplitByMidnight(it, ts) }; resumeTime = null
                closeBreakAndCreditExcess(ts)
                breakStartTime = ts; breakType = ev.eventType
            }
        }
    }
    if (isOngoing) {
        val now = System.currentTimeMillis()
        resumeTime?.let { addFocusTimeSplitByMidnight(it, now) }
        closeBreakAndCreditExcess(now)
    }
}
```
- **Midnight splitting (`LT3/b;->a`):** splits segments crossing `23:59:59.999` local into separate `yyyy-MM-dd` rows.
- **Guards (`use_case/d.1.smali`):**
  - **8-hour anomaly cap:** if `totalFocus > 28_800_000ms` (8h), zeros stats row.
  - **Per-app session usage:** only inserts `focus_timer_session_app_usage` rows with `usage > 6_000ms`.
  - **TIMER finish clamp (`use_case/Q;->a`):** if `now > expectedEnd`, clamps final `FT_PAUSE_EVENT` to `expectedEnd`.
  - **Inactivity auto-pause (`LYh/c1;->g`):** `FT_INACTIVITY_THRESHOLD_HOURS` (default `2` in `rc_defaults`, fallback `1h`), checks latest `EventData`; if idle >= threshold, pauses session and posts notification `1102` with `"FT_RESUME_ACTION"`.

### 4.3 Pomodoro State Machine & Alarms (`LPm/B`, `use_case/f.1.smali`)
- `FOCUS` -> `if (currentRound >= roundsPerCycle) LONG_BREAK else SHORT_BREAK`.
- `SHORT_BREAK` -> `currentRound++`, `FOCUS`.
- `LONG_BREAK` -> `completedCycles++`, `currentCycle++`, `currentRound = 1`, `FOCUS`.
- Uses `AlarmManager.setAlarmClock(...)`:
  - State alarms (`"FT_NOTIFICATION"`): requestCode = `sessionId * 1000 + action.ordinal()`.
  - Heartbeat (`"FT_HEARTBEAT"`): `100_000 + sessionId`.
  - Inactivity (`"FT_INACTIVITY_CHECK"`): `200_000 + sessionId`.
- **`FocusTimerNotificationService`:** Foreground ID `1001`, channel `"Focus Timer"`, `RemoteViews` with native `Chronometer` (countdown for `TIMER`/`POMODORO` focus, count-up for `STOPWATCH`, `"Break time is active"` during breaks, Pause/Resume button via `FTNotificationReceiver`).

### 4.4 After-Session Progress Bands & Confetti (`LW3/G.smali`, `LW3/d.1.smali`, `LW3/i0.smali`)
- `pct = max(1, (totalMins * 100) / goalMins)`.
- **22 Progress Bands** (top-down): `>100%`, `==100%`, `>=95%`, `>=90%`, `>=85%`, `>=80%`, `>=75%`, `>=70%`, `>=65%`, `>=60%`, `>=55%`, `>=50%`, `>=45%`, `>=40%`, `>=35%`, `>=30%`, `>=25%`, `>=20%`, `>=15%`, `>=10%`, `>=5%`, `1..4%`.
- **Celebration Tier (`LW3/i0`):** `GOAL_COMPLETE` if `prevPct < 100 && newPct >= 100`; `CONFETTI` if crossing `[25, 50, 60, 75, 90]`; else `NONE`.

### 4.5 Focus Schedules / Zen Mode & Focus Music
- **Focus Schedules:** `focus_schedule_config` + `focus_schedule_day_wise` + `focus_schedule_delete_entries` replaced legacy `ZenModeDatabase`.
  - `config_status`: `DRAFT`, `ACTIVE`, `SUPERSEDED`, `DELETED`. `schedule_type`: `REPEAT`, `ONE_TIME`.
  - **Schedule Streak (`LXc/g;->b`):** On `FTAction.END` when `zenModeConfigId != null` and `scheduleType == REPEAT`, if `streakUpdatedTimestamp < todayMidnight`, increments `streakPoints + 1` and sets `streakUpdatedTimestamp = todayMidnight` (max +1/day).
- **Focus Music (`LQ3/I` + `MediaPlayerService.smali` + `LXo/l`):**
  - 11 entries (`NO_SOUND` + 4 standard: `lofi_beats.mp3`, `deep_focus_ambience.mp3`, `rain_focus_ambience.mp3`, `cafe_jazz.mp3` + 6 science-backed: `white_noise.mp3`, `brown_noise.mp3`, `pink_noise.mp3`, `binaural_music.mp3`, `binaural_bird_rain.mp3`, `binaural_bird_brook.mp3`).
  - Uses ExoPlayer `REPEAT_MODE_ONE` (no crossfade), `AUDIOFOCUS_GAIN` (pauses on `LOSS`/`LOSS_TRANSIENT`, no ducking), auto-switches to local cached file if present.

---

## 5. Study Goals, Streaks, Dynamic Launcher Icons, Study Stamps, AI Coach, Notification Batching, Widgets & OEM Permissions

### 5.1 Study Goals (`daily_study_goal`) & Streak Engine (`LV5/e.B`)
- **370-Day Auto-Backfill (`regain-smali/smali_classes4/at.1/k.smali`):** On day lookup, if missing and `"daily_study_goal_minutes"` exists, backfills `[max(maxEpochDay + 1, date - 370) .. date]` with `isActiveDay = true`.
- **Streak Engine (`regain-smali/smali/V5/e.smali:99-1092`, `O3/W1.smali:2157`):**
  - Driven strictly from `focus_timer_session_stats` (`session_status NOT IN ('ACTIVE', 'DELETED')`, grouped by local `focus_date`).
  - Thresholds: **`minSessionMillis = 300_000L`** (5 min single best session) or tutorial session; **`repairSessionMillis = 1_800_000L`** (30 min single best session).
  - **Weekly Freeze:** **2 automatic freezes per ISO Monday–Sunday week** (`mondayOf(day)`). Today (`day == todayEpochDay`) never consumes a freeze or breaks streak while still open.
  - **3-Day Repair Window:** When a streak >= 1 misses a day with 0 freezes left, sets `pendingRepair = (lostStreak, lostEpochDay, deadline = day + 3)` and resets `streak = 0`. A single `>= 30 min` session on `day in (lostEpochDay .. deadline]` restores `lostStreak` and marks intervening `MISSED` days `REPAIRED`.

### 5.2 Dynamic Launcher Icons (28 `StreakIcon_*` Aliases)
- **Files:** `Lad/d.smali` (enum), `Lad/b.smali:524-1913` (`choose_icon`), `Lad/j.smali` (persistence & alarm `0x11db4`), `Xo/d.smali:2195`.
- **Pools:**
  - `DEFAULT`: `default`; `BACKGROUNDED`: `unhinged_cry`
  - Afternoon (12:00–18:00): `pre_streak_saver_3`, `pre_streak_saver_4`
  - Evening (18:00–21:00): `pre_streak_saver_5..9`
  - Night (21:00–24:00) weighted (sum=100): `streak_saver`(43.0), `streak_saver_2`(22.0), `streak_saver_3`(20.0), `streak_saver_4`(4.0), `streak_saver_5`(3.9), `streak_saver_6`(3.6), `streak_saver_7`(3.5)
  - Frozen (when `freezesLeftThisWeek > 0 && time < 21:00`): `streak_frozen_1..3`
  - Inactive (2-day least-shown rotation): `inactive_dark`, `inactive_scream`, `inactive_black_and_white`, `inactive_chicken`, `inactive_bone`, `inactive_buffering`, `inactive_rock`, `inactive_blob_fish`, `inactive_horror`
- Deterministic `SplittableRandom(epochDay * 31L + salt * 7L + seed * 1_000_003L)`. Defers `setComponentEnabledSetting` while app is foregrounded (`ProcessLifecycleOwner >= STARTED`). Guards API >= 26 and skips Sony Android 10 (SDK 29).

### 5.3 Study Stamps (`study_stamp`)
- **Files:** `StudyStamp.smali`, `K3/x0.smali:8195-8762`, `Wc/{h,i,g}.smali`, `Xc/{w,u}.smali`.
- **Specs:** Max caption `160` chars; Shapes: `Scalloped`, `Circle`, `Square`, `Ticket` (+ `:borderless`); Filters: 7 `ColorMatrix` 4x5 presets (`Original`, `Warm`, `Vintage`, `Mono`, `Cool`, `Grainy`, `Tv`); Files: `<filesDir>/study_snaps/<uuid>.webp` (EXIF-rotated, max 1080px, WebP quality 82) + `thumbs/<uuid>.webp` (max 256px, quality 70).

### 5.4 AI Coach ("Rega") Response Selector
- **Files:** `assets/AICoach.db` (732 rows), `AICoachDataBase.smali`, `H0/n.smali`, `G0/e.smali`, `D0/a.smali`, `Us/e.smali`, `hu.1/d.smali`, `H0/l.smali`.
- **Algorithm:**
  1. First overlay ever (`!FIRST_OVERLAY_SHOWN_KEY`) -> returns welcome response.
  2. `time_of_day_bucket`: `morning` (`[6..11]`), `evening` (`[17..21]`), `night` (`[22..4]`), else `""`.
  3. `usage_minutes_bucket`: `low` (`0 <= mins <= 20`), `high` (`60 < mins < 1440`, strict!), else `""`.
  4. `app_type`: `"social_media"` if in `AI_COACH_APP_CATEGORY_MAPPED_APP_IDS`, else `""`.
  5. SQL filters `(time = ? OR '') AND (usage = ? OR '') AND (app_type = ? OR '')` (plus `length > 90` if `all_response == false`).
  6. If `usage_bucket == "high"`, appends `int(rows.size * 0.33)` copies of `AI_COACH_MONEY_BASED_PROMPT` (`₹{mins*10}` on `{app_name}`), then `Collections.shuffle(rows)`.
  7. Filters first row whose `action_json` has empty text, a web `link`, or at least one installed app in `AI_COACH_ACTION_TYPE_MAPPED_APP_IDS` (picking installed app with highest daily average screen time).

### 5.5 Notification Batching & Blocking (`NotificationListener`)
- **Files:** `NotificationListener.smali`, `c.1/{Z0,V0,W0,U0}.smali`, `W2/L0.smali`, `b9.1/{F,b,u,h,f}.smali`, `T8/{g,f}.smali`, `V8/{v,A,z,D,K,e,f}.smali`, `DailyNotificationSendWorker.smali`, `DailyNBClearOldDataWorker.smali`.
- **Tags:** `"instant"`, `"scheduled"`, `"protected_instant"`.
- **3-Step `onNotificationPosted`:**
  1. **C68 Ultra Focus Suppression (`LW2/L0`):** exempts self, non-clearable, ongoing, `call`/`alarm`/`transport`; cancels if active FT session has `c68BlockNotifications` + not paused/on-break + pkg `BLOCKED`.
  2. **NB Gate:** if NB off -> Focus/Zen Notification Blocking (`Lc/V0` -> `j3.1`); if NB on & not snoozed -> `handleNotificationProcessing` (`Lc/W0`).
  3. **6-Tier Tag Resolution (`LT8/g;->c`):**
     `(1) user(pkg, channel, key)` -> `(2) user(pkg, channel, '')` -> `(3) user(pkg, '', '')` -> `(4) admin(pkg, channel, whitelist=1)` -> `(5) admin(pkg, '', whitelist=1)` -> `(6) 'scheduled'`.
     - Plus WhatsApp `silent_notifications` override, `NB_KEY_LEVEL_TAGGING_CONFIG` row seeding, non-launcher system apps auto-`"instant"`, ongoing/foreground auto-`"instant"`, WhatsApp instant ID `[4]` exemption.
     - If `"scheduled"`: cancels notification, caches `contentIntent` in memory, saves `notification_meta_data` + `notification_current_tag_data`.
- **Digest Delivery (`DailyNotificationSendWorker`):** fires at `NOTIFICATION_BATCHING_DAILY_HOUR_LIST` (`[540, 780, 1020, 1320]` mins = 09:00, 13:00, 17:00, 22:00), skips during active FT session, posts digest ID `2`; if count==0 checks listener health (incl. any notification in last 24h) and posts fix alert `0x515` if dead.
- **2-Day Expiry (`DailyNBClearOldDataWorker`):** deletes `notification_meta_data` older than `2 * 86_400_000L` EXCEPT `NB_KEY_LEVEL_TAGGING_CONFIG` apps (`com.whatsapp`, `com.whatsapp.w4b`, `com.instagram.android`, `com.discord`, `org.telegram.messenger`); deletes `notification_history_data` & `notification_current_tag_data` older than 30 days.

### 5.6 All 9 Non-Pro Widgets (`widget/widgetReceiver/`)
1. `UsageWidgetReceiverV1` & 2. `UsageWidgetReceiverSmallV1` -> Glance `UsageWidgetV1` (`installed_apps_meta` + categories + `app_usage_today`).
3. `FocusWidgetReceiverV1` -> Glance `FocusWidgetV1` (today's `FocusTimerStats`).
4. `StudyCalendarWidgetReceiverV1` -> Glance `StudyCalendarWidgetV1` (month's `focus_timer_session_stats` + `daily_study_goal`).
5. `PhoneUnlockCountWidgetReceiverV1` -> Glance `PhoneUnlockCountWidgetV1` (today's `UNLOCK` count).
6. `StudyGoalWidgetReceiverV1` & 7. `RegaGoalWidgetReceiverV1` -> Custom Canvas RemoteViews (`LPg/o`) with **14-state machine** (`FOCUSING`, `NO_GOAL`, `GOAL_DONE`, `REST_WELL`, `FIRST_FOCUS`, `MISSED_YOU`, `LAST_HOUR`, `STILL_TIME`, `NUDGE`, `READY`, `FOCUS_NOW`, `ALMOST >=80%`, `HALFWAY >=50%`, `KEEP_GOING <50%`).
8. `StudyStreakWidgetReceiverSmallV1` & 9. `StudyStreakWidgetReceiverMediumV1` -> RemoteViews (`LLg/o`) backed by `StudyStreakSnapshot`.

### 5.7 OEM Autostart / Battery ComponentNames (`av.1/c.smali`, `c.smali:5719-5771`)
- **Xiaomi/MIUI:** `com.miui.securitycenter` / `com.miui.permcenter.autostart.AutoStartManagementActivity`
- **Oppo/ColorOS/Realme:** `com.coloros.safecenter` / `...permission.startup.StartupAppListActivity` & `...startupapp.StartupAppListActivity`
- **Vivo/iQOO:** `com.vivo.permissionmanager` / `...activity.BgStartUpManagerActivity`; `com.iqoo.secure` / `...AddWhiteListActivity` & `...BgStartUpManager`
- **Huawei/Honor:** `com.huawei.systemmanager` / `...optimize.process.ProtectActivity` & `...startupmgr.ui.StartupNormalAppListActivity`
- **Samsung:** `com.samsung.android.lool`
- **OnePlus:** `com.oneplus.security` / `...chainlaunch.view.ChainLaunchAppListActivity`
- **Asus:** `com.asus.mobilemanager` / `...powersaver.PowerSaverSettings` & `...autostart.AutoStartActivity`
- **LeTV:** `com.letv.android.letvsafe` / `...AutobootManageActivity`

---

## 6. Remaining Exact Smali Pointers for M3 / M4 / M6

When implementing those milestones, read these specific smali methods directly (no searching needed):
1. **M3 — Anti-Bypass exact node checks:**
   - `regain-smali/smali_classes3/ai.1/blox100/services/MyMonitorInAppBlockService.smali`: `checkSplitScreenAndFloatingWindowProtection` (L13114), `checkAnOpenBlockProtectionOverlay` (L3218), `isRegainAppInfoPage` (L31296), `isRegainDeviceAdminPage` (L31901)
   - `regain-smali/smali_classes3/rg/Q.smali` (Browser Productive Mode)
   - `regain-smali/smali/ai/blox100/PMTagOverlayActivity.smali` & `floating_bubble/PMFloatingButtonService.smali`
2. **M4 — Focus Schedule recurrence & C68 alarms:**
   - `regain-smali/smali_classes3/rf.1/d0.smali`, `regain-smali/smali/Fk/f0.smali` (`days` encoding & overnight wrap past 1440 mins)
   - `regain-smali/smali/ai/blox100/feature_c68/alarm/{C68AlarmActivity,C68AlarmService,C68AlarmReceiver,C68AlarmSnoozeReceiver,C68AlarmRestoreReceiver}.smali`
3. **M6 — Exam search ranking & full OEM table:**
   - `regain-smali/smali/ai/blox100/feature_onboarding/domain/exam_search/{a..u}.smali`
   - `regain-smali/smali_classes4/av.1/c.smali` (lines 1276+ for Samsung exact activity)
