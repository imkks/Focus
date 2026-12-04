# Focus — Regain-Cloned UI/UX Showcase (Stitch MCP)

- **Stitch Project:** `projects/7074211076801676343` (*Focus — Deep Work & Mindful Screen Time App*)
- **Stitch Design System:** `assets/15440367253818800335` (*Focus — Nocturnal Slate & Verdigris Studio (Top-1% Edition)*)
- **Screenshot Renders:** [stitch_screens/](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/)

---

## Visual System: Nocturnal Slate & Verdigris Studio (Top-1% Edition)
Preserves Regain's exact cloned UI architecture and behavioral flows from the decompiled APK while replacing the monotone green-on-black palette with a layered midnight-slate & domain-coded multi-accent system:
- **Layered Slate Neutrals:** Canvas `#0B0E12`, Bento Cards `#131820` (`22px` corners, `1px #232B38` hairline borders), Elevated Pills / Speech Bubbles `#1B222D`, Alabaster Primary Text & Silk Alabaster Pill CTAs `#F4F6F9` (`#0B0E12` ink), Secondary Text `#A8B3C5`, Muted Captions `#6D788A`.
- **Purposeful Multi-Accent Variety:**
  - **Verdigris Mint (`#34D399` / `#6EE7B7`):** Focus progress, completed study goals, productive apps, active shields.
  - **Twilight Indigo (`#818CF8` / `#1E1B4B`):** Active Focus Sanctuary, Pomodoro flow states, C68 Planner schedules & strict toggles.
  - **Warm Champagne Gold (`#F5B74F` / `#3A270B`):** Streak flames, milestone celebrations, Rega coach warmth, `REGAIN · CERTIFIED` seals.
  - **Soft Terracotta Coral (`#FB7185` / `#F87171`):** Distracting screen time, exceeded app limits, mindful friction warnings.
  - **Glacier Cyan (`#38BDF8`):** Streak freezes, recovery sessions, notification batching digests.
- **Typography:** `Space Grotesk` headlines, `Manrope` body, `Inter` labels, tabular-nums timers.
- **Privacy / Scope Exclusions:** Zero Pro badges/paywalls, zero Google Sign-In, zero Focus Groups social tabs, zero analytics (`INTERNET` remains absent).

---

## Screen Inventory & Regain APK Behavior Mapping

| # | Stitch Screen Title | Stitch Screen ID | Render | Cloned Regain APK Behavior & Multi-Accent Application |
|---|---|---|---|---|
| 1 | Study Goal Home | `b8f8c71670ac47da868d13b311345e69` | [01_study_goal_home.png](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/01_study_goal_home.png) | Mint-to-Cyan study goal ring with arc-tip arrow + Silk Alabaster `Start focus timer` pill (`gd.1/f.1`), Indigo C68 schedule strip, Coral/Mint/Slate Screen Time donut, 4-tab bottom bar (`A7/a.1`). |
| 2 | Active Focus Session Sanctuary | `61927818c1e643ebaeae527c6263ccb5` | [02_active_focus_sanctuary.png](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/02_active_focus_sanctuary.png) | Indigo-to-Mint Nocturnal Aurora gradient + translucent `24:54` dial (`ob_study_schedule_explainer`), `#IIT JEE` Gold tag, Indigo round pill, Mint `Strict Mode`, Music/Theme dock, break/hold-to-stop friction (`Be/i`). |
| 3 | Mindful App Limit Overlay | `88c0c2c0e2d84245884f2dafb72ac60a` | [03_mindful_app_limit_overlay.png](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/03_mindful_app_limit_overlay.png) | Warm Coral spotlight, `BLOCK APPS · DAILY LIMIT` glass pill, locked Instagram + vector Rega mascot with Gold halo, `#1B222D` speech bubble (`V9/G0`), `1s` breathing gate, Silk Alabaster `Close Instagram` CTA vs Coral emergency link. |
| 4 | Blocks & Distraction Guardrails | `b73aec65260741589eeee18ecc648b85` | [04_blocks_studio.png](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/04_blocks_studio.png) | Persist-always Indigo banner (`A5/q`), Coral vs Mint App Limits, per-platform Shorts/Reels difficulty toggles, Glacier Cyan Website Blocker & Mint Study Mode tiles, Indigo Strict Protections switches. |
| 5 | Focus Planner & Schedules | `f48c80e48f9f4b7d83975bb99b1cdd8b` | [05_planner_schedules.png](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/05_planner_schedules.png) | Indigo `Schedules \| Quick Focus` switcher, quick-start strip, C68 cards with `From -> To` dotted connector (`V6/r`), Indigo weekday pills, Gold streak badges, Silk Alabaster `+ Create Schedule` FAB (`X2/E0`). |
| 6 | Screen Time & Usage Insights | `70b04fccd68e437baf03f83ef13034f0` | [06_screen_time_usage.png](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/06_screen_time_usage.png) | `Progress` header, `Screen Time \| Streaks \| Stamps` bar, Mint saved-time pill, Coral/Mint/Slate balance bar + Indigo `Phone unlocks` tile, hourly Mint vs Coral chart, searchable app list. |
| 7 | After-Focus Celebration & Study Stamp | `fb013364aadd4315b5491a96cabcbae8` | [07_after_focus_celebration.png](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/07_after_focus_celebration.png) | `Ranks are built on days like this` (`W3/G`), Gold `Focus goal 60% done`, Mint/Cyan stat cards, Mint-to-Gold Daily Goal bar, Indigo Tag row, Study Snap frame chips, Silk Alabaster `Save progress` CTA. |
| 8 | Streaks Calendar & Stamp Book | `7d1f397f46554a64995edb5860488e73` | [08_streaks_and_stamp_book.png](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/08_streaks_and_stamp_book.png) | Gold `14 day streak` + clean top-right Rega mascot, Glacier Cyan `2 of 2 freezes` (`md.1/W`), Indigo `Repair available` row, monthly Mint/Cyan/Gold/Coral calendar rings, `REGAIN · CERTIFIED` stamp cards (`kd/B0`). |
| 9 | Notification Batching Inbox | `9370b7fc7ee54aa6a86abafd2f152eca` | [09_notification_inbox.png](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/09_notification_inbox.png) | Gold `Pause 30m`, Cyan `34` saved counter, Indigo `13:00` digest slot, local privacy banner, deduplicated expandable drawers (`rahul_jee: Sent a reel`, `3 likes on your post`), Silk Alabaster `Clear All Batched (34)`. |
| 10 | Exam Story Onboarding & Permissions | `54d43cc8819c4944b0d476b439ada305` | [10_exam_story_onboarding.png](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/10_exam_story_onboarding.png) | Mint-to-Cyan progress bar, Rega coach quote + `exam_story_stats.json` NEET odds card (`Ca/c1`), Coral `Before Focus F-` vs Mint `With Focus A+` split, Indigo `6h` goal chip, guided shield permission checklist. |
