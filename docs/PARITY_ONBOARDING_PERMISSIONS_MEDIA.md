# Subagent Report (`456e0640`): Onboarding, Permissions, Navigation Shell & Assets Parity Audit

**Subagent Role:** Onboarding, Permissions & UX Parity Auditor (`456e0640-5cea-4c52-94bc-c7fab2566c68`)  
**Scope Note:** Per `Focus/docs/UI_UX_STITCH_PLAN.md:19` and `Focus/app/src/main/AndroidManifest.xml:5`, Focus intentionally omits server/monetization/social capabilities (Pro paywalls/refunds, Google Sign-In/cloud sync, Focus Groups/leagues, invites/gifts/referrals, telemetry/analytics, and `INTERNET` permission). The audit below distinguishes those intentional exclusions from genuine single-user / offline UX, behavioral, and asset parity gaps.

---

## Domain 1: Onboarding & Personalisation

### A. Missing Screens, Audio/SFX, Flows & Features in Focus
1. **Rega Voice-Over Narration Engine (`RegaVoice`):**
   - **Regain:** `Ld0/w;` (`d0.1/w.smali`) + `Q9/K0.smali` drive sequential `MediaPlayer` playback with 216ms fadeouts, `rega_voice` SharedPreferences persistence, and `MutableStateFlow` per-word highlight timestamps parsed from `assets/onboarding/exam_story_voice.json` (235 `"res"` entries) and `assets/onboarding/reinstall_v1_voice.json` (9 entries). Backed by `238 rega_vo_*`, `138 rega_story_*`, `97 rega_dream_*`, and `9 rega_reinstall_*` audio clips in `regain-decompiled/resources/res/raw/`.
   - **Focus:** Completely absent (0 voiceover audio files; 0 `MediaPlayer` voice controllers).
2. **Onboarding Story 12-Stream `SoundPool` & Synchronized Haptic Cues:**
   - **Regain:** `LY2/j;` (`Y2/j.1.smali`) + `LY2/c0;` (`Y2/c0.1.smali`) manage a 12-stream `SoundPool` mapping 10 cues (`TICK`, `KACHING`, `SOFTCLACK`, `COIN`, `COIN_OCTAVE`, `VIB_DEEP`, `BURST_BALLOON`, `REVEAL_GLASS`, `CELEBRATION`, `SPARKLE`) with `0.5f–2.0f` pitch scaling (auto-switching `COIN` -> `COIN_OCTAVE` above `2.0f`). `res/raw/` includes `47 ob_story_*` files (`ob_story_a1_block_metal_door`, `ob_story_f1_seats_bass_drum`, `ob_story_g1_rise_drum_roll`, `ob_story_h2_hit_thunderclap`, `ob_story_j1_profit_money_bag`, plus 9 `ob_story_haptic_*` patterns).
   - **Focus:** Zero `SoundPool` usage anywhere in `Focus/app/src/main/java/`.
3. **Reinstall Onboarding Flow (`feature_reinstall`):**
   - **Regain:** Dedicated flow in `W9/P.smali`, `W9/f.1.smali`, `ta/O.smali`, and `ta/u0.smali` loading `assets/onboarding/reinstall_v1_voice.json` (9 clips: `rega_reinstall_v1_focus_back`, `what_brought_you`, `thanks`, `uninstall_pitch`, `get_started`, `dreaming`, `quick_return`, `each_day`, `missed_you`) and `assets/onboarding/reinstall_v1_pictures.json`, with custom UI hooks (`reinstall_v1_unlock`, `reinstall_v1_line_leave`, `reinstall_v1_line_dock`, `reinstall_v1_option_`, `reinstall_v1_rega_float`).
   - **Focus:** Completely absent.
4. **Dream / Non-Exam Onboarding Variant, Pre-Onboarding Language Picker, Testimonial Carousel & Hammer Scene:**
   - **Regain:** Supports non-exam Dream branch (`97 rega_dream_*` + `ob_dream_wind.wav` + `mascot_onboarding_prompt_2_variant_6`), pre-onboarding language selection (`Lq8/a;` across 10 locales), 25-item social proof carousel (`assets/onboarding/exam_story_reviews.json` in `ha/D.smali:1077` & `fa/W1.smali:7539`), Three.js interactive WebView scene (`file:///android_asset/ob_hammer/scene.html` at `A7/m0.1.smali:3835`), 5 feature preview `.mp4`s (`c68_feature_notifications/shorts/strict/uninstall/youtube.mp4`), `short_onboarding_radar.mp4`, and Lotties (`intro_screen.lottie`, `before_after_regain.lottie`, `existing_user_intro.lottie`, `mascot_{left,center,right}.lottie`).
   - **Focus:** Single linear 7-step form (`OnboardingFlowScreen.kt:1-853`) with none of those media/variant flows.

### B. Behavioral & Flow Differences
1. **Exam Story Stats Fallback & String Duplication Bugs in Focus:**
   - `exam_story_stats.json:14-113` only contains stats for 6 exams (`"NEET"`, `"IIT JEE"`, `"UPSC"`, `"SSC"`, `"Class 12"`, `"Class 10"`).
   - `ToolsViewModel.kt:186-191` (`findStoryStat`) performs only an exact match on `exam.name` or `exam.id`, returning `null` for 810 of 816 seeded exams.
   - `OnboardingFlowScreen.kt:360-364` (and `PermissionsScreen.kt:338-343`) falls back to hardcoded NEET literals (`"19,99,895"`, `"64,121"`, `"Only 3% chance"`), displaying wrong NEET counts under `"students appeared ($examTitle)"` (e.g., for GATE/CAT).
   - When an exam *does* match (e.g., `NEET`), `ToolsViewModel.kt:129,133` emits `"1999895 appeared this year"` & `"64121 seats"`, and `OnboardingFlowScreen.kt:399,411` appends `"students appeared ($examTitle)"` & `"Target seats"`, duplicating `"appeared"` and `"seats"`.
2. **Commitments Are Ephemeral & Never Saved in Focus:**
   - **Regain (`strings.xml:858-870`):** Personalized interactive hold-to-commit pledge (`commitment_title` `"I, %1$s, will use\nRegain to"`, `commitment_item_1` `"Focus sincerely for my %1$s exam"`, `commitment_tap_hold` `"Tap and hold to commit"` -> `commitment_keep_holding` -> `commitment_affirmation`).
   - **Focus (`OnboardingFlowScreen.kt:152-159, 586-591`):** 4 hardcoded checkboxes held in local `remember { mutableStateListOf(...) }`; `finishOnboarding()` never persists commitments (it only saves `user_display_name`, `onboarding_completed`, and `saveExamCommitment(selectedGoalHours * 60)` via `ToolsViewModel.kt:266-278`).
3. **Onboarding vs Permissions Screen Redundancy & Goal Mismatch:**
   - `PermissionsScreen.kt` (1–685) embeds Search Exam, Exam Story Odds, Before/After cards, and a 2/4/6/8h Goal Picker with `selectedGoalHours = 6` hardcoded at `PermissionsScreen.kt:94,654` instead of reading the user's saved goal. Meanwhile, `ToolsScreens.kt` retains an additional legacy `OnboardingExamSection` inside `GrowthHostScreen`'s `Exams` subtab.
4. **Onboarding Step 5 Drops Permissions & Skips Disclosures:**
   - `OnboardingFlowScreen.kt:636-679` includes only **6 permissions** (omitting **Alarms & Reminders** and **OEM Autostart** present in `PermissionsScreen.kt:182-206, 615-642`).
   - At `OnboardingFlowScreen.kt:717-720`, tapping `"Post Notifications"` or `"Battery Settings"` bypasses `ProminentDisclosureDialog` (`disclosureType == null`), directly triggering Android 13+ notification prompt or `launchGuidedPermission(..., GuidedPermissionType.BATTERY)`.

### C. Visual & UI Nuance Differences
- **Static Canvas vs Dynamic Character/Stage Presentation:** Focus renders a single programmatic `RegaMascotVector` Canvas (`HAPPY`, `CHEERING`, `WORRIED` at `FocusComponents.kt:72-76, 466-624`) on static Compose cards. Regain choreographs voice clips with word-by-word highlighted subtitles, Lottie/MP4 feature previews, hold-to-commit feedback, and pitch-mapped audio/haptics.

---

## Domain 2: Permissions Flow

### A. Missing Screens, Overlays & OEM Features in Focus
1. **Picture-in-Picture (PiP) Step-by-Step Permission Overlay:**
   - **Regain:** `ai.blox100.PermissionStepsOverlayActivity` (declared with PiP support in `regain-decompiled/resources/AndroidManifest.xml`, paired with `c/f1.smali` & `ClosePermissionStepsOverlayActivityInPiP` / `ClosePermissionStepsOverlayActivity` broadcast receivers) stays visible as a floating PiP card while the user navigates system Settings.
   - **Focus:** `PermissionStepsOverlayActivity.kt:62` and `createIntent` (`:71`) exist and are declared in `Focus/app/src/main/AndroidManifest.xml:177-182` (**without** `supportsPictureInPicture` or deep links), but **`createIntent` has 0 call sites across `Focus/app/src/main/`** (dead code).
2. **Dedicated `AccessibilityPermissionActivity` & Deep-Linked Permission Flows:**
   - **Regain:** Ships `ai/blox100/AccessibilityPermissionActivity.smali`, deep links (`accessibility_permission`, `permission_steps_overlay`, `device_admin_permission_settings` at `z0.1/f1.1.smali:788-962`), and OEM tutorial Lotties (`accessibility_permission.lottie`, `accessibility_permission_redmi.lottie`, `accessibility_permission_samsung.lottie`, `background_permission.lottie`, `display_over_other_apps.lottie`, `notification_blocking.lottie`).
   - **Focus:** None of these activities, deep links, or Lotties exist.
3. **OEM-Specific Specialized UIs (MIUI Dual-Permission Sheet & Vivo Android 15 / Widget Guides):**
   - **Regain:**
     - MIUI 2-permission bottom sheet (`V9/C.smali:22159`, `@string/miui_overlay_permission_bs_title` / `0x7f130852`: `"Enable {Always allow} for these 2 permissions"`, `ob_11_miui_overlay_perm_bs_shown`).
     - Vivo Android 15 background steps (`vivo_background_permission_android15_step_1..3`), Vivo background power steps (`vivo_background_power_usage_step_1..4`), Vivo 7-day uninstall-protection reset helper, and Vivo `"Desktop shortcuts"` widget workaround (`ob_study_add_widget_help_vivo_step_1..3`).
   - **Focus:** Uses text-only manufacturer bullet strings in `OemPermissionGuide.kt:1-105` (covering 6 `GuidedPermissionType`s across `Samsung`, `Xiaomi / MIUI`, `OnePlus`, `Realme`, `Oppo / ColorOS`, `Vivo / iQOO`, fallback).

### B. Behavioral & Flow Differences
1. **Toast-Only Guided Instructions vs Persistent Floating Overlay:**
   - `launchGuidedPermission()` (`PermissionStepsOverlayActivity.kt:244-271`) calls `watcher.startWatching(type)`, launches the target Settings `Intent`, and displays an ephemeral `Toast` (`"${guide.deviceLabel}: ${guide.steps.joinToString(" -> ")}"`) instead of starting `PermissionStepsOverlayActivity`.
   - `PermissionGrantWatcher.kt:1-81` polls every `500ms` for up to 180 attempts (`90s`) and brings `MainActivity` to front (`FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_REORDER_TO_FRONT or FLAG_ACTIVITY_SINGLE_TOP`) once granted.
2. **Header Profile / Shields Shortcut Misdirection:**
   - Tapping the Home top-bar Profile button or Shields pill (`HomeScreen.kt:125-142`) calls `onOpenPermissions`, which `MainActivity.kt:213,238` maps to `showSettings = true` (`SettingsScreen`) rather than `showPermissions = true`, adding an extra hop.
3. **Prominent Disclosure Scope:**
   - Focus provides Play-style prominent disclosure dialogs for 4 types (`ACCESSIBILITY`, `USAGE_ACCESS`, `OVERLAY`, `NOTIFICATION_LISTENER` in `PermissionDisclosureDialogs.kt:1-202`), while `BATTERY` and `AUTOSTART` rely on direct intent/Toast guidance.

### C. Visual & UI Nuance Differences
- System-settings `Toast` + text lists in Focus vs vendor-tailored animated `.lottie` demonstrations (Samsung/Redmi/Display-over-apps/Background), persistent PiP step overlay, and MIUI dual-permission bottom sheet in Regain.

---

## Domain 3: Navigation, Settings & Global App Shell

### A. Missing Screens, Routing & Shell Features in Focus
1. **Compose `NavHost` & `regainapp://` Deep-Link Router:**
   - **Focus:** `Focus/app/build.gradle.kts:77` declares `implementation(libs.androidx.navigation.compose)`, yet `MainActivity.kt:135-199` switches screens exclusively via 4 `rememberSaveable` booleans (`showOnboarding`, `showPermissions`, `showSettings`, `showInbox`) with zero `NavHost`, zero Intent deep-link parsing, and zero app shortcuts (`ShortcutManager`).
   - **Regain:** Full `NavHost` graph (`qc.1/b.smali`) + deep-link routes across `HomePageActivity.smali`, Manifest, and `z0.1/U0.smali` / `D4.smali` / `f1.1.smali` (`overlay`, `overlay_supports_landscape`, `permission_steps_overlay`, `pm_tag_overlay`, `accessibility_permission`, `device_admin_permission_settings`, `notification_sound_settings_b_s`, `bl_overlay`, `ft_overlay`, `block_protection`, plus intentional social/pro exclusions `subscription`, `join/gift/invite.regainapp.ai`), plus `SHORTCUT_UNINSTALL` & `SHOULD_CANCEL_ZEN_NOTIFICATION` handling and Play In-App Updates (`Lat/b;`).
2. **10-Locale Translation & In-App Language Switcher (`feature_language`):**
   - **Regain:** `_generated_res_locale_config.xml:3-12` + `Lq8/a;` (`q8/a.smali:29-231`) configure 10 locales (`en`, `de-DE`, `es-ES`, `fr-FR`, `in-ID`, `it-IT`, `ko-KR`, `pl-PL`, `pt-BR`, `ta-IN`), backed by localized `values-*`, `res/raw-in/` (4 Lotties), and `res/drawable-in/regain_graph.png`.
   - **Focus:** `Focus/app/src/main/res/values/strings.xml:1-5` contains only 3 strings (`app_name`, `accessibility_service_description`, `device_admin_description`); all UI copy is hardcoded English in Kotlin.
3. **Regain Profile Drawer / Account Settings Sub-Screens (`l9.1/s.smali`, `Cd/h.smali`, `Da/J0.smali`, `l6.1/d.smali`):**
   - Missing offline/single-user Settings rows compared to Regain:
     - **Notification Sound Settings** (`notification_sound_settings_b_s`, `0x7f130906` / `0x7f130810`)
     - **Language Selector** (`0x7f130712`)
     - **Add Widgets Launcher** (`0x7f130063`)
     - **Privacy Corner / Delete All Data** (`0x7f130c85`) & **Legal** (`0x7f13075e`)
     - **Our Mission / Send Feedback / Rate Regain** (`0x7f130abf`, `0x7f130df6`, `0x7f130ce5`), plus unsaved-changes confirmation modal (`discard_changes_title`, `your_settings_will_not_be_updated`).
     - *(Intentionally excluded: Pro Subscription/Past Invoices/Refund claim, Focus Groups/Leagues, Wall of Love/Instagram Challenge/Referral, Talk to Team, Logout).*

### B. Behavioral & Flow Differences
1. **Bottom Navigation Architecture (`FocusTab` vs Regain `BottomBar`):**
   - **Regain (`A7/a.1.smali:57-205`, `A7/h.1.smali:371`):** 4 tabs (`Home`="Focus", `Schedules`="Planner", `FocusGroups`="Groups", `Blocks`="Blocks") with `BottomBarState` badges (`showPlanPulsatingAnimation`, `showBlocksNewDot`, `nbStatus`).
   - **Focus (`MainActivity.kt`):** 4 tabs (`HOME`, `PLANNER`, `BLOCKS`, `PROGRESS` -> `GrowthHostScreen`), replacing `FocusGroups` with `PROGRESS` (which hosts 6 subtabs: `Streaks`, `Stamps`, `Coach`, `Inbox`, `Exams`, `Backup`), without bottom-bar badge/pulse states.
2. **Streak Launcher Icon Switcher Placement (Reversed Accessibility):**
   - Both apps declare 28 `<activity-alias>` entries (`StreakIcon_default`, `unhinged_cry`, `pre_streak_saver_3..9`, `streak_saver..7`, `streak_frozen_1..3`, `inactive_*`; `Focus/app/src/main/AndroidManifest.xml:62-145`).
   - **Focus:** Exposes a user-facing `"Dynamic Launcher Icon (28 Aliases)"` card with `"Auto-Evaluate"` and `"Reset Default"` buttons directly inside `GrowthHostScreen.kt:297-337`.
   - **Regain:** Automates switching via `StudyStreakHomeReceiver` (`ad.1/j.smali`) and provides **no public Settings picker** — its only manual toggle (`0x7f13109b`: `"C76 Streak app icon"` / `testing_toggle_study_streak_icon`) resides inside the hidden internal testing sheet (`ce/m.smali:7529`, `ge/N.smali:4235`).

### C. Visual & UI Nuance Differences
- **28 Aliases Collapse to 4 Generic Vectors in Focus:** Although Focus declares 28 `<activity-alias>` tags (`StreakIconSelector.kt`), all 28 point to just 4 simple vector drawables (`ic_focus_launcher.xml`, `ic_focus_inactive.xml`, `ic_focus_streak_frozen.xml`, `ic_focus_streak_saver.xml`). Regain ships **54 dedicated streak launcher drawable resources** (`ic_launcher_streak_*.webp/.xml`).
- **Flat 4-Card Settings (`SettingsScreen.kt`):** Focus groups `Profile / Exam / Re-run 7-Step Onboarding`, `Shields & Permissions`, `Preferences` (Focus Sanctuary Theme picker, Notification Batching toggle, Evening Streak Reminders toggle), and `Local Backup & Privacy Policy` into 4 vertical cards, while duplicating Inbox/Exams/Backup inside `GrowthHostScreen`.

---

## Domain 4: Audio, SFX, Drawables & Asset Parity

### A. Missing Audio, Motion, Images & Fonts in Focus
1. **`res/raw/` Disparity (Regain = `888` + `4 raw-in` files vs Focus = `5` JSON files):**
   - **Audio (`737` files in Regain vs `0` in Focus `res/raw/`):**
     - Onboarding & Voice: `238 rega_vo_*`, `138 rega_story_*`, `97 rega_dream_*`, `9 rega_reinstall_*`, `ob_dream_wind.wav`.
     - Story & Celebration SFX: `47 ob_story_*`, `187 study_streak_*` (`56 week_day`, `32 playful`, `32 kinetic`, `32 energy`, `15 celebration_*`), `3 streak_milestone_t1..3.ogg`, `14 after_focus_pip_00..13`, `10 free_pass_*`.
     - Focus Timer & UI SFX: `wf_lock_dial.ogg`, `wf_lock_snap.ogg`, `wf_lock_unlock.ogg` (`Le6/M;` / `Le6/L;` at `e6.1/M.smali`, `e6.1/L.smali` checking `AudioManager.getRingerMode() == 2`), `study_ring_start_pop.ogg`, `study_ring_land_chime.ogg`, `study_ring_land_chime_full.ogg` (`LW3/l0;` at `W3/l0.smali`), `focus_session_start.mp3`, `focus_timer_end.mp3`, `focus_break_start.wav`, `focus_mode_end_sound.mp3`, `focus_schedule_start_sound.mp3`, `click_sound.mp3`, `badge_sound.mp3`, `regain_buzzer.mp3`, `regain_nudge_chime.mp3`, `regain_soft_tick.mp3`.
   - **Motion (`126` visual motion files in Regain `res/raw/` vs `0` in Focus):** `54 .lottie` + `37 .json` (e.g. `accessibility_permission*.lottie`, `confetti.lottie`, `fire_animation.lottie`, `focus_pomodoro.lottie`, `clap_animation.lottie`, `hundred_animation.lottie`, `blocks.lottie`, `ft_music_notes.json`, `ft_rega_prompts.json`), plus `6 .mp4` (`5 c68_feature_*.mp4` + `short_onboarding_radar.mp4`). (Focus only includes the 5 static config JSONs: `app_category_offline.json`, `avg_usage_data_before_our_app.json`, `notification_channel_meta.json`, `suggested_channel_meta.json`, `suggested_websites_meta.json`).
2. **`assets/` Parity (`Focus/app/src/main/assets/` = `29` files):**
   - **Focus Music (`seed/music.json` defines 10 tracks):** Focus bundles 6 offline `.mp3`s (`binaural_bird_brook`, `binaural_bird_rain`, `binaural_music`, `brown_noise`, `pink_noise`, `white_noise`); **missing 4** offline audio files (`cafe_jazz.mp3`, `deep_focus_ambience.mp3`, `lofi_beats.mp3`, `rain_focus_ambience.mp3`), which retain `https://puraa.regainapp.ai/focus-music/...` URLs in `seed/music.json` without `INTERNET` permission.
   - **Focus Themes (`seed/themes.json` defines 18 themes):** Focus bundles 12 static `.jpg`s in `assets/focus_themes/`; **missing 6** theme stills (`aurora.jpg`, `forest.jpg`, `starrysky.jpg`, `blue.png`, `green.png`, `grey.png`) and **all 4 `.mp4` live video loops** (`cafe.mp4`, `library.mp4`, `studydesk.mp4`, `pinkpetalroom.mp4`).
   - **Missing Regain `assets/` Bundles:**
     - `peeps/` (modular avatar builder: `manifest.json` listing 174 SVGs across `accessories`, `body`, `face`, `facialHair`/`facial_hair`, `hair`, `pose_bust/sitting/standing`).
     - `c68/*.svg` (11 feature & shield vector graphics: `alarm_selected.svg`, `blocked_apps_shield.svg`, `planner_glow.svg`, `ultra_*.svg`).
     - `ob_hammer/scene.html` (Three.js scene).
     - `study_streak/sound_manifest.json` (70+ celebration audio cues with millisecond `"vib"` haptic timelines, 19 exit cues, 9 `oneshots`).
     - `onboarding/{exam_search_in,exam_story_reviews,exam_story_voice,reinstall_v1_pictures,reinstall_v1_voice}.json`.
3. **Drawables & Typography:**
   - **Regain Drawables:** `127 rega_*` mascot illustrations + `54 ic_launcher_streak_*` assets across `res/drawable*`.
   - **Focus Drawables (`Focus/app/src/main/res/drawable/`):** Only 5 XML files (`ic_focus_launcher.xml`, `ic_focus_inactive.xml`, `ic_focus_streak_frozen.xml`, `ic_focus_streak_saver.xml`, `widget_nocturnal_bg.xml`) and 0 `mipmap*` directories.
   - **Fonts:** Regain bundles **16 font files** (`anton_regular.ttf`, `cabinet_grotesk_bold.otf`, `clash_display*.ttf`, `instrument_sans_*.ttf`, `inter_regular/extrabold.ttf`, `manrope_regular/bold/extrabold.ttf`, `optimistic_vf.ttf`, `roboto_medium_numbers.ttf`); Focus bundles **7 font files** (`instrument_sans_{regular,medium,semibold,bold}.ttf`, `inter_regular.ttf`, `manrope_{regular,bold}.ttf`), omitting `Anton`, `Cabinet Grotesk`, `Clash Display`, `Optimistic`, `Roboto Medium Numbers`, `Inter ExtraBold`, and `Manrope ExtraBold`.

### B & C. Behavioral & Visual Feedback Differences in Audio/Visual Polish
- **Silent vs Multisensory Feedback Loop:** Regain pairs visual transitions with synchronized `SoundPool` + `Vibrator`/`VibratorManager` haptic envelopes (`Lmd/J;` + `sound_manifest.json` on streaks, `Le6/M;` dial clicks respecting ringer mode, `LW3/l0;` end-of-session rings + `after_focus_pip_*` voice/chimes, `LY2/j;` onboarding story taps) alongside 54 Lotties and 127 Rega artwork states. Focus currently produces audio **only** via `FocusMusicService.kt` during background study playback, leaving onboarding, dial locking, timer completions, block shields, and streak milestones silent and visually static.
