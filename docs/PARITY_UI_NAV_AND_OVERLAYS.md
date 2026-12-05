# Subagent Report (`eaf16c4f`): Regain UI Navigation & Overlays Mapper vs Focus

**Subagent Role:** Regain UI Nav & Overlays Mapper (`eaf16c4f-89f4-43dd-9bf8-b8f19ed61b2f`)  
Verified summary report comparing Regain's decompiled APK (`regain-smali/`, `regain-decompiled/sources/`, `regain-decompiled/resources/`) with Focus (`/Users/krish/Developer/Regain/Focus/`). (Note: inspection stopped on request before reading deep internal Compose styling of overlays beyond root hosts/routes and Blocks sub-cards.)

---

### 1. Design System & Theme Comparison

#### Regain (`smali_classes3/wh/b.smali`, `wh/e.java`, `wh/k..p.smali`, `Oj/d0.smali`, `Oj/a0.smali`, `Lj/y6.smali`)
- **Surface / Neutral Palette (`Lwh/b`)**:
  - `N = 0xFF0D0D0D` (canvas/background), `M = 0xFF111211` (surface low), `L = 0xFF171817` (surface medium / card fill), `K = 0xFF20211F` (surface high / border low), `J = 0xFF323332` (surface highest / border medium), `I = 0xFF888A87` (content low / border high), `H = 0xFFCBCCCA` (content medium), `E = 0xFFFCFFFA` (primary text / inverse pill fill), `G = 0x1AFCFFFA` (~10% white border), `l0 = 0xCC000000` (floating bottom bar chrome via `Lwh/m;->q`).
- **Domain Accents (`Lwh/b`)**:
  - `O / q0 = 0xFF83D65C` (Regain green primary), `Q / p0 = 0xFF113601` (primaryDark), `P / r0 = 0xFFFF8000` (distracting orange), `U = 0xFF3583F0` (blue), `V = 0xFF914EF9` (purple), `W = 0xFFC72D78` (maroon), `X = 0xFFFFD640` (yellow), `Y = 0xFFFF3244` (negative red), `Z = 0xFF1BB0B5` (teal), `a0 = 0xFFFF4756` (coral red), plus `0x33` transparent variants (`R, S, b0..h0`) and `T = 0x6683D65C`.
- **Spacing, Radii & Shapes (`wh/e.java`, `wh/k`, `wh/n`)**:
  - Scale `wh/e` (`a..t`): `0, 1, 2, 4, 8, 12, 14, 16, 20, 24, 32, 36, 40, 44, 48, 56, 64, 80, 96, 10000`.
  - Radii (`wh/k`): `0, 4, 8, 12, 16, 10000.dp`; `wh/n` Shapes: `4, 8, 12, 16, 24.dp`.
- **Typography (`wh/p.smali` + `res/values/public.xml`)**:
  - Font families: `wh/p.a` = `cabinet_grotesk_bold` (`0x7f090001`, W700); `wh/p.b` = `instrument_sans` (`_regular` 400 `0x7f090007`, `_medium` 500 `0x7f090006`, `_semibold` 600 `0x7f090008`, `_bold` 700 `0x7f090005`); `wh/p.c` = `clash_display` (`_regular` 400 `0x7f090004`, `_medium` 500 `0x7f090003`, W700 `0x7f090002`); `wh/p.d` = `manrope` (`_regular` 400 `0x7f09000d`, `_bold` 700 `0x7f09000b`, `_extrabold` 800 `0x7f09000c`). Also in `res/font`: `anton_regular` (`0x7f090000`), `roboto_medium_numbers` (`0x7f09000f`), `inter_*`, `optimistic_vf`.
  - M3 Typography `wh/p.e` (`LLj/y6`, using base `LUk/v.I` SansSerif, duplicated identically into `p..D`):
    - `a..c` (`display*`): `36/44 W700`, `32/40 W700`, `24/32 W700`
    - `d..f` (`headline*`): `32/40 W700`, `24/32 W700`, `20/24 W600`
    - `g..i` (`title*`): `20/24 W600`, `16/20 W600`, `14/20 W600`
    - `j..l` (`body*`): `16/20 W400`, `14/20 W400`, `12/16 W400`
    - `m..o` (`label*`): `16/24 W500 (ls=0.5)`, `14/20 W500`, `12/16 W500`
  - Custom display tokens `wh/p.f..m` (`clash_display` W700): `57.5/45.89` (`f`), `40/32.12 ls=1.05` (`g`), `43/34.4` (`h`), `35/...` (`i`), `25/...` (`j`), `23/18.36` (`k`), `17.25/13.77 ls=0.6` (`l`), `15/13.77 ls=0.45` (`m`).

#### Focus (`Focus/app/src/main/java/com/focus/app/ui/theme/FocusColors.kt`, `docs/UI_UX_STITCH_PLAN.md`)
- Replaces Regain's monotone `#0D0D0D / #171817 / #83D65C / #FF8000` palette with **Nocturnal Slate & Verdigris Studio**:
  - Neutrals: `Canvas = 0xFF0B0E12`, `CardSurface = 0xFF131820`, `CardSurfaceElevated = 0xFF171D27`, `ElevatedSurface = 0xFF1B222D`, `BorderHairline = 0xFF232B38`, `BorderSpecular = 0xFF323E52`, `TextPrimary / SilkAlabaster = 0xFFF4F6F9`, `TextSecondary = 0xFFA8B3C5`, `TextMuted = 0xFF6D788A`.
  - 5 domain-coded accents: `Mint = 0xFF34D399` (`#6EE7B7` bright, `#0D2B22` container), `Indigo = 0xFF818CF8` (`#1C2038` container), `Gold = 0xFFF5B74F` (`#3A270B` container), `Coral = 0xFFFB7185` (`#2F151D` container), `Cyan = 0xFF38BDF8` (`#0F2736` container).

---

### 2. App Shell & UI Navigation Comparison

#### Regain (`HomePageActivity.smali`, `Yc/q.smali`, `Mq/h.smali`, `A7/a.1.smali`, `z0.1/*`)
- **Multi-Activity + Deep-Link NavHost Architecture**: `HomePageActivity` hosts the main Compose NavGraph, while overlays and anti-bypass screens run in separate Activities (`OverlayActivity`, `OverlayActivitySupportsLandscape`, `BlockShortsOverlayActivity`, `PMTagOverlayActivity`, `BlockProtectionActivity`) whose Compose roots (`Lc/k`, `Lc/l`, `Lc/j`, `Lc/i` -> `Lc/g` -> `Lc/f` -> `LV4/c.i`) wrap their own typed NavHosts (`Lc/S0`).
- **Floating Split-Pill Bottom Bar (`LMq/h.c/.d` & `LA7/a`)**:
  - Layout: `Row(padding(16, 8, 16, ime?8:16), spacedBy(8.dp))` with **Left pill `weight(3f)`** (3 tabs) + **Right pill `weight(1f)`** (`Blocks`), both `70.dp` height, `RoundedCornerShape(24.dp)`, bg `#CC000000` (`wh/m.q`), `1.dp` border `0x1AFCFFFA`. Selected `#83D65C`, unselected `#FCFFFA`, label `LLj/y6.l`.
  - **4 Tabs**:
    1. `Home` -> `Lz0/o3.a` (`"home_page_screen"` -> `LPq/i.k` -> `LA7/y0`), icon `regain_icon_filled` (`0x7f08060f`), label `"Focus"` (`0x7f13056f`).
    2. `Schedules` -> `Lz0/O1.a` (`"f_t_planner_calendar_screen"` -> `LVd/C.h`), icon `ds_ic_calendar_dots` (`0x7f0801b2`), label `"Planner"` (`0x7f130599`) or `"Schedule"` (`0x7f13029d` when `LX2/B.d`).
    3. `FocusGroups` -> `Lz0/w2.a`, icon `ds_ic_users_three` (`0x7f08024f`), label `"Groups"` (`0x7f130579`).
    4. `Blocks` -> `Lz0/x0.a` (`"block_feature_screen"` -> `LV0/k.d`), icon `ds_ic_prohibit` (`0x7f080211`), label `"Blocks"` (`0x7f1301da`) with `12.dp` green dot or `20.dp` `warning_bg` (`0x7f0806e7`).
- **Additional Chrome & Sub-Screens**: Top payment-failure banner (`LYc/q.k`: `0x7f130b06`/`0x7f130b07`), navigation drawer item styling (`LV6/g.k` in `LYc/q.smali:15982`), `regainapp://internal/...` & `https://link.regainapp.ai/...` deep links for `app_category_usage_screen`, `study_stats_today_screen`, `distracting_app_settings_screen`, `p_m_y_t_add_channel_bottom_sheet`, `edit_notification_batching_schedule`, `join_invite_b_s`, etc.

#### Focus (`MainActivity.kt`, `FocusHostScreen.kt`, `BlockingControlsSection.kt`, `UsageScreen.kt`)
- **Single-Activity Shell + State-Driven Switching**: `MainActivity.kt` hosts a single `Scaffold` with `Crossfade` over `FocusTab` and top-level boolean states (`showOnboarding`, `showPermissions`, `showSettings`, `showInbox`), eliminating NavHost URI routing, deep links, auth/sign-in, paywalls, and drawer chrome.
- **Docked Full-Width Bottom Bar (`NocturnalBottomBar` in `MainActivity.kt:250-343`)**:
  - Uses a docked gradient bar (`Canvas.copy(0.96f) -> Canvas`) with `1.dp` top `BorderHairline` divider instead of Regain's 3+1 floating split pills. Selected items get a spring scale (`0.96f -> 1f`), radial halo glow, and horizontal accent gradient capsule (`999.dp`, `#F4F6F9` ink text/icon).
  - **4 Tabs**:
    1. `HOME("Home", Icons.Rounded.Home)` — Mint gradient.
    2. `PLANNER("Planner", Icons.Rounded.CalendarToday)` — Indigo gradient (`FocusHostScreen`: `Schedules | Quick Focus` segmented pills, or immersive `FocusTimerScreen` when running).
    3. `BLOCKS("Blocks", Icons.Rounded.Shield)` — Mint gradient (`BlocksHostScreen`: persistent Indigo shield banner + `App Limits | Shorts & Web | Study Mode` sub-tabs).
    4. `PROGRESS("Progress", Icons.Rounded.BarChart)` — Mint-to-Cyan gradient (`ProgressHostScreen`: `Screen Time | Streaks | Stamps | Tools` sub-tabs).
  - **Key structural nav difference**: Focus **removes Regain's `Groups` tab** and **promotes Screen Time + Streaks + Stamps + Tools into the 4th bottom-bar tab (`Progress`)**, moves Notification Inbox & Settings/Permissions into Home/Progress header icons (`PersonOutline`, `Notifications`), and places `App Limits`, `Shorts & Web`, and `Study Mode` behind segmented pills instead of one long scrolling `IndexedLazyColumn`.

---

### 3. Home, Screen Time & Blocks Findings

- **Regain Study Goal Home (`Lgd/f.h`, `Lgd/z`, verified)** vs **Classic Home (`LA7/y0` fallback)**:
  - Study Goal Home top-to-bottom: Top Bar (`Lgd/f.j`: `40.dp` avatar/`ds_ic_user` in `56.dp` circle + Streak pill; right Pro/Claim/Ultra pills or `42.dp` `ds_brand_regain_logo_yellow`) -> Study Goal Ring (`LVd/i.a` / `LW3/o0`: `200.dp` dia, `30.dp` stroke, `0x14FFFFFF` track, `#83D65C` arc, `#113601` overflow, `24.sp` bold duration, bottom chip `"Focus goal %1$s"`/`"Focus time"`) -> *excluded `LF6/i(8)`/`Ll8/a.b` Pro paywall banner after `40.dp` spacer* -> Screen Time Card (`Lgd/f.d/.k`: `"Screen Time"`, total + caret `#888A87`, `7.dp` 3-segment `#83D65C`/`#FF8000`/`#323332` bar) -> Study Stamp Book (`76.dp` card `"Stamp Book"` + `53.dp` mini book) + Today strip (`LVd/i.t` -> `Lkd/o.f`) -> Upcoming/Suggested Schedules (`Lgd/f.c`) -> Floating `#FCFFFA` `"Start focus timer"` pill (`Lgd/f.f`, `66.dp` height, `40.dp` radius, `#113601` text + `study_home_start_chip`) -> Bottom `"Add schedule"` banner (`Lgd/f.a` -> `LVc/c.j`).
  - *Excluded placements noted*: Pro Paywall sits directly under the Study Goal ring on Study Home (`LF6/i(8) -> Ll8/a.b`) and in the top-right header (`LVa/m.c`); Focus Groups sits on bottom tab 3 (`FocusGroups`); Referrals (`invitefriendcard_clickable_1`, `LVd/m.c/.a`) sit in `A7/b2`, `A7/c2`, `l8.1/d`, and `"invite_successful_screen"` in `Yc/q`.
  - Classic Home fallback: dot particle background -> top bar with `usage_time` & `focus_time` pills + streak + Regain logo -> `280.dp * fontScale` dial (`timer_animation` Lottie, `<=3` app icons + `no_of_apps_blocked`) -> Rega FT bubble (`LVd/k.r`, `rega_grin` `0x7f0805b0`) -> `"Start Focus Now"` (`0x7f130eb8`).
  - **Focus `HomeScreen.kt`**: Keeps Study Goal Home card hierarchy (Top status bar w/ Shields pill, Streak pill, Notification Bell w/ cyan count badge -> Hero Study Goal Ring card with embedded `SilkAlabasterButton("Start focus timer")` -> Upcoming Schedule card -> Screen Time 3-arc donut card -> Growth/Stamps cards).
- **Regain Screen Time (`app_category_usage_screen` `z0/z.1` -> `LV9/G0.a` -> `Le3/q` & `V9/G0.c/i/j/p/r` + `study_stats_today_screen` `z0/y7.1` -> `Lld/p0.j`)**:
  - Located `V9/G0.i` (life-saved header: `"That's ... year of your life saved with Regain"` + `pic_sparkle` `0x7f080579`), `V9/G0.p` (`"Today's usage"` `0x7f1310f4` circular progress canvas, `instrument_sans_bold` `#FCFFFA`), `V9/G0.c/.o/.r` (category indicator, charts, `#171817` app rows, search in `e3/i`), and `ld/p0` study calendar/stats (`"6am"/"12pm"/"6pm"/"12am"`, `"Todays summary"`, `"Sessions"`, `"Untagged"`, `"This month"`, `"Add calendar to home"`).
  - **Focus `UsageScreen.kt`**: Integrates `Today | 7 Days | 30 Days`, `"Xm saved vs avg"`, 3-segment balance bar, `Phone unlocks` tile, hourly chart, and searchable app list inside `Progress`.
- **Regain Blocks Tab (`block_feature_screen` `z0/x0.1` -> `LV0/k.d` -> `Ld2/N` -> `Ld2/L.smali`)**:
  - Verified exact vertical `IndexedLazyColumn` key order in `d2.1/L.smali`: `permissionAssessmentKey` -> `appLimitsKey` -> `blockShortsKey` -> `blockWebsitesKey` -> **`blockNotificationsKey`** (Notification Batching card lives inside Blocks tab!) -> `ytProductiveModeKey` -> `blockProtectionsKey` -> `blockSplitScreenKey` -> `blockFloatingWindowKey`. Sub-flows live in `V9/C.a` (App Limit editor), `V9/C.m` (Websites), `V9/C.q` (PMYT), `V9/C.y/.z` (Notification Batching).

---

### 4. Intervention Overlays Comparison: Regain vs Focus

#### Regain Overlay Activities & Nav Destinations
1. **`OverlayActivity`** (`Lc/k` -> `Lc/g.Z` -> `LV4/c.i` NavHost):
   - **`b_l_nudge_screen`** (`z0/f0.1.smali` -> `LV4/j.c`): Limit nudge / mindful check-in taking `GameOverlayData` (`appId, className, appName, streak, usageInMillis, totalLimitInMillis, openWaitTime, overUsedTimeInMs, isFirstOverlay, isDateChanged, isIgnoreLimitActive, closeOverlayOnBackPress, euTotal, euToday, euLeftToday, euTodayResetExpiry, shouldShowGoal, daysPassed, goalDays, isStrictModeEnabled, isFTActive`).
   - **`b_w_overlay`** (`z0/k0.1.smali` -> `LWq/s.b`): Website blocker overlay (`appId`, `website`, `isAdultContent`).
2. **`OverlayActivitySupportsLandscape`** (`Lc/l` -> `Lc/g.h0` -> `LV4/c.i` NavHost):
   - **`game_overlay`** (`z0/I2.smali` -> `LVd/f.i`) & **`game_overlay_with_rega`** (`z0/K2.smali` -> `LVd/K.i`): Portrait/landscape app-limit overlays receiving full `GameOverlayData` telemetry.
3. **`BlockShortsOverlayActivity`** (`Lc/j` -> `Lc/g.Y` -> `LV4/c.i` NavHost):
   - **`block_shorts_nudge_screen`** (`z0/H0.smali` -> `LVa/l.b`): Triggered with `{appId}/{channelName}/{type}/{nodeInfo}/{isOneReelAllowed}` (`L8/n.smali:3420`).
4. **`PMTagOverlayActivity`** (`LCa/Q.smali:a` + `z0/s5.1` / `z0/H5`):
   - Renders its Compose overlay directly (`join_more_group` `0x7f08049f`, `existing_user_intro` raw `0x7f120051`, `#FCFFFA`/`#113601`/`#83D65C`, close `x` `0x7f0806f6`, `"New update"` `0x7f1308b9`, `"Say hello to a more playful focus session"` `0x7f130dbc`, `"Focus live with your friends"` `0x7f13057b`) and hosts **`p_m_block_screen`** (`z0/s5.1.smali` -> `LV3/e.n`, `#0D0D0D` bg + `"Tap anywhere to dismiss"` `0x7f131044`) + `p_m_y_t_diversion_bottom_sheet` / `p_m_y_t_bottom_sheet`.
5. **`BlockProtectionActivity`** (`Lc/i` -> `Lc/g.X` -> `LV4/c.i` NavHost):
   - **`block_protection_screen/{protectionType}`** (`z0/E0.smali` -> `LVd/G.e`): Anti-bypass guard UI.
6. *Uninspected inner Regain overlay details (stopped before reading bodies)*: Exact composable trees/copy inside `Vd/f.i`, `Vd/K.i`, `V4/j.c`, `Va/l.b`, `Wq/s.b`, `Vd/G.e`, and `d2.1/{M,T,B,S}` were located but not yet read line-by-line.

#### Focus Overlays (`Focus/app/src/main/java/com/focus/app/feature/...`)
Focus consolidates Regain's multi-route Activity+NavHost overlays into **5 direct `singleInstance` (`excludeFromRecents=true`) Compose Activities** plus `ProxyLauncherActivity`:
1. **`OverlayActivity.kt`** (consolidates `b_l_nudge_screen`, `game_overlay`, `game_overlay_with_rega`):
   - Radial Coral glow on `#0B0E12`, top pill (`BLOCK APPS · DAILY LIMIT` / `REALITY CHECK · PAUSE` / `MINDFUL CHECK-IN`), `RegaMascotVector(112.dp)` + Gold `Lock` badge, upward pointer `#1B222D` speech bubble (`AICoachDatabaseHelper` prompt + optional Mint launch-app pill + thumbs up/down feedback), breathing `Xs` circle countdown + `todayUsageMs / limitMins` Coral-to-Gold progress bar, primary `SilkAlabasterButton("Close $shortAppName")` (launches `ACTION_MAIN`/`CATEGORY_HOME`), and secondary actions: `SHOW_LE_OVERLAY` shows Coral `"Open for 5 mins ($euLeft emergency uses left)"` / `"Continue for 10 more mins (resets streak)"`, while snooze mode shows FlowRow `SnoozeChipButton` pills with per-chip wait-gate countdown `LinearProgressIndicator`.
2. **`ContentBlockActivity.kt`** (consolidates `block_shorts_nudge_screen`, `b_w_overlay`, `p_m_block_screen`, browser PM block):
   - Coral glow, top badge (`SHORTS & REELS SHIELD` / `WEBSITE BLOCKER` / `STUDY MODE GUARD`), `RegaMascotVector(104.dp)`, `#1B222D` title+subtitle card, `SilkAlabasterButton("Back to Focus")`, and for `KIND_PM_YT` / `KIND_PM_WEBSITE`, Mint `"Mark \"$target\" as Study Allowlist"` pill writing straight to `BlockingDao`.
3. **`FTOverlayActivity.kt`** (replaces Regain's `ft_overlay` lock screens):
   - Indigo aurora glow, `STRICT FOCUS LOCK` / `FOCUS SANCTUARY ACTIVE` badge, `RegaMascotVector(108.dp)`, `#1B222D` card showing blocked app + active mode/phase (`Mint`) + live 1s ticker elapsed/remaining (`Cyan` `tnum`), `SilkAlabasterButton("Return to Focus")`, and Coral `"End Focus Session"` only when `!isStrict`.
4. **`BlockProtectionActivity.kt`** (parallels Regain's `block_protection_screen`):
   - Indigo glow, `STRICT ANTI-BYPASS GUARD` badge, `RegaMascotVector(104.dp)`, `#1B222D` card displaying `EXTRA_REASON` + anti-bypass message (Settings/Uninstall/Split-Screen/Floating Windows), `SilkAlabasterButton("Return to Focus")`.
5. **`PermissionStepsOverlayActivity.kt`** (`Theme.Focus.Translucent`, `taskAffinity=":permissionGuide"`):
   - Floating bottom sheet card (`26.dp`, `MintBorder`) over Android System Settings with OEM step badges (`OemPermissionGuide`) and auto-dismiss when `PermissionGrantWatcher` emits permission grant.
6. **`ProxyLauncherActivity.kt`**: Transparent `ACTION_MAIN` + `CATEGORY_HOME` forwarding trampoline matching Regain's proxy launcher pattern.
