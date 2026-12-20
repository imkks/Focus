# Google Play Store Publishing Guide — Focus (`com.evertrail.focus`)

This end-to-end guide is tailored specifically to **Focus** (`applicationId = "com.evertrail.focus"`, `namespace = "com.focus.app"`, `minSdk = 24`, `targetSdk = 35`), covering release signing, Android App Bundle (`.aab`) packaging, Google Play Policy declarations (`AccessibilityService`, Foreground Services, `QUERY_ALL_PACKAGES`), Data Safety, Privacy Policy, Store Listing copy, testing tracks, and common rejection pitfalls.

---

## 1. Pre-Release Technical Checklist

Verify these settings in [app/build.gradle.kts](file:///Users/krish/Developer/Regain/Focus/app/build.gradle.kts) and [AndroidManifest.xml](file:///Users/krish/Developer/Regain/Focus/app/src/main/AndroidManifest.xml) before generating your release bundle:

| Check | Current Value | Play Store Requirement |
|---|---|---|
| `applicationId` | `com.evertrail.focus` | Unique reverse-domain ID (`applicationId` cannot change after first upload). |
| `compileSdk` / `targetSdk` | `35` / `35` | Android 15 (`targetSdk 35`) satisfies Google Play's API 34/35 requirement. |
| `minSdk` | `24` | Android 7.0+; broad device compatibility. |
| `versionCode` / `versionName` | `1` / `"0.1.0"` | Bump `versionCode` monotonically (`1`, `2`, `3`, …) on every upload; use `"1.0.0"` for Production. |
| `isMinifyEnabled` (release) | `false` | Recommended: enable `isMinifyEnabled = true` and `isShrinkResources = true` after adding proper R8 keep rules below. |
| `INTERNET` permission | **Absent** | Keeps Data Safety strictly at *"No data collected or shared"* and guarantees 100% offline privacy. |
| Restricted Permissions | **Declared — needs Play declaration** | `USE_FULL_SCREEN_INTENT` is declared in the manifest for scheduled focus alarms and is user-grantable on Android 14+ (checked via `canUseFullScreenIntent()`); `SCHEDULE_EXACT_ALARM` is used for exact phase/schedule alarms. `USE_EXACT_ALARM` and `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` are not declared. |
| AAB Size Budget | ~27 MB | 6 bundled MP3s (~24.5 MB) + 12 Sanctuary JPEGs (~2.2 MB) + code are well under Play Store's 200 MB compressed download limit for base bundles. |

### Recommended R8 / ProGuard Rules (`app/proguard-rules.pro`)
Currently [proguard-rules.pro](file:///Users/krish/Developer/Regain/Focus/app/proguard-rules.pro) only has `-keepattributes *Annotation*`. Before setting `isMinifyEnabled = true`, add:

```proguard
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Gson & kotlinx.serialization models (backup JSON, seed JSON, AI Coach action_json)
-keep class com.focus.app.core.backup.** { *; }
-keep class com.focus.app.core.coach.** { *; }
-keep class com.focus.app.core.focus.** { *; }
-keep class com.focus.app.core.onboarding.** { *; }

# Keep AndroidManifest classes accessed by reflection / system / widgets
-keep class * extends android.appwidget.AppWidgetProvider
-keep class com.focus.app.core.accessibility.FocusAccessibilityService
-keep class com.focus.app.core.accessibility.FocusDeviceAdminReceiver
-keep class com.focus.app.core.notifications.FocusNotificationListener

# Suppress harmless R8 missing-class warnings for Gson/Guava annotations if needed
-dontwarn com.google.errorprone.annotations.**
```

Test the minified release build thoroughly on a real device (especially Gson backup export/import, seed asset loading, and `AICoach.db` SQLite queries) before uploading.

---

## 2. Upload Keystore & Release `.aab` Build

Google Play **requires** Android App Bundles (`.aab`) rather than APKs for new apps, signed by an **Upload Key** (enrolled in **Play App Signing**).

### Step 2.1 Generate Your Upload Keystore
Run this once and store the `.jks` file and passwords in a secure password manager (**never commit them to Git**):

```bash
mkdir -p ~/.android-keys
keytool -genkey -v \
  -keystore ~/.android-keys/focus-upload.jks \
  -alias focus-upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

> [!CAUTION]
> Back up `focus-upload.jks` and both passwords safely. Google Play App Signing holds your final distribution key, so an upload key can be reset via Play Console Support if lost, but keeping the original avoids multi-day reset delays.

### Step 2.2 Configure Release Signing Without Hardcoding Secrets
Create `/Users/krish/Developer/Regain/Focus/keystore.properties` (and add `keystore.properties` to `.gitignore`):

```properties
storeFile=/Users/krish/.android-keys/focus-upload.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=focus-upload
keyPassword=YOUR_KEY_PASSWORD
```

Then configure `signingConfigs` in `Focus/app/build.gradle.kts`:

```kotlin
import java.util.Properties

val keystoreProps = Properties().apply {
    val propFile = rootProject.file("keystore.properties")
    if (propFile.exists()) propFile.inputStream().use(::load)
}

android {
    signingConfigs {
        create("release") {
            val filePath = keystoreProps.getProperty("storeFile")
            if (!filePath.isNullOrBlank()) {
                storeFile = file(filePath)
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}
```

### Step 2.3 Build & Verify the Release `.aab`
```bash
export JAVA_HOME="/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home"
cd /Users/krish/Developer/Regain/Focus
./gradlew :app:testDebugUnitTest :app:bundleRelease
```

Output `.aab` path:
`Focus/app/build/outputs/bundle/release/app-release.aab`

Optional local sanity check using `bundletool` (tests universal/split APKs generated from your `.aab` before uploading):
```bash
bundletool build-apks \
  --bundle=app/build/outputs/bundle/release/app-release.aab \
  --output=focus-release.apks \
  --local-testing
bundletool install-apks --apks=focus-release.apks
```

---

## 3. Google Play Console Declarations (Copy-Paste Ready)

Because Focus includes Digital Wellbeing enforcement permissions, Play Console **App Content** will prompt you for sensitive permission declarations. Fill these carefully—vague answers cause immediate automated/human rejection.

### 3.1 AccessibilityService API Declaration
- **Are you using `AccessibilityService` for disability assistance ("IsAccessibilityTool")?**
  - **Select `No`.** (Setting `isAccessibilityTool="true"` is strictly for screen readers/disability assistive tools and causes instant rejection for focus/blocker apps.)
- **Core Functionality Explanation (Copy-Paste):**
  > Focus is a self-control, digital wellbeing, and study productivity app designed to help users reduce screen time and eliminate short-form video distractions. The AccessibilityService API is used exclusively after explicit in-app prominent disclosure and user consent to:
  > 1. Detect short-form video feeds (YouTube Shorts, Instagram Reels, Snapchat Spotlight, Facebook Reels) and distracting websites typed or displayed in supported mobile browsers, returning the user to Focus when user-enabled blocks are active.
  > 2. Enforce YouTube Study Mode by verifying whether the active video/channel matches the user's local study allowlist.
  > 3. Enforce optional user-enabled Strict Protections (blocking split-screen, floating-window, and settings/uninstall bypass attempts during active Focus sessions).
  > Focus has **zero** `INTERNET` permission. No screen text, URLs, keystrokes, or personal information are ever recorded, stored externally, or transmitted off the device.

- **Mandatory YouTube Video Requirement (Unlisted YouTube URL):**
  Play Reviewers **require** a continuous screen recording uploaded to YouTube (Unlisted) showing:
  1. Opening **Focus** on a clean device and reaching the Permissions screen / Onboarding Step 6.
  2. Tapping **Accessibility Shield** and clearly showing the **Prominent In-App Disclosure Dialog** (`What Focus accesses`, `Why it is needed`, `Privacy assurance`, OEM steps, and **`Agree & Open Settings`** CTA).
  3. Tapping **Agree & Open Settings**, toggling Focus Accessibility **ON** in Android Settings, and returning automatically to Focus.
  4. Opening **Blocks**, enabling **YouTube Shorts Blocker** or **Website Blocker**, then opening YouTube Shorts / a blocked site in Chrome and showing the block overlay appear immediately.

### 3.2 Foreground Service (FGS) Permissions Declaration
Check **both** types declared in [AndroidManifest.xml](file:///Users/krish/Developer/Regain/Focus/app/src/main/AndroidManifest.xml):

1. **Special Use (`FOREGROUND_SERVICE_SPECIAL_USE`)**
   - Covered components: `FocusMonitorService`, `FocusTimerNotificationService`, `FocusAccessibilityService`, and `androidx.work.impl.foreground.SystemForegroundService`.
   - **Explanation (Copy-Paste):**
     > Focus requires a user-visible persistent foreground notification to reliably track active Focus Timer/Pomodoro countdowns (`FocusTimerNotificationService`) and evaluate user-configured daily app usage limits & Focus session blocks locally every ~900ms (`FocusMonitorService`). Users can pause, stop, or turn off monitoring at any time via the persistent notification or inside the app.
   - Include a clip in your Unlisted YouTube demo showing a **Focus Timer** running with its persistent ongoing notification in the status shade.
2. **Media Playback (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`)**
   - Covered component: `FocusMusicService`.
   - **Explanation:** Plays user-selected offline focus soundscapes (binaural tracks, brown/pink/white noise) continuously during Focus Timer sessions with a Media notification and **Stop** control.

### 3.3 `QUERY_ALL_PACKAGES` Declaration
- **Core Purpose:** App Package Discovery for Personalization / Digital Wellbeing (`App Limits` & `Screen Time`).
- **Explanation (Copy-Paste):**
  > Focus allows users to measure per-app screen time, categorize distracting vs. productive apps, set custom daily app limits, and select apps to block during Focus Timer sessions and Schedules. `QUERY_ALL_PACKAGES` is required solely on-device to display the user's installed app names/icons in the Screen Time, App Limits, and Focus Block pickers. Installed app lists never leave the device (`INTERNET` permission is not requested).

### 3.4 Device Admin (`BIND_DEVICE_ADMIN`) & Notification Listener
- **Device Admin (`FocusDeviceAdminReceiver`):** Optional user-enabled Strict Protection to prevent impulsive uninstall/bypass during active Focus schedules. Clearly state in Play Console reviewer notes that Device Admin is **off by default** and never required for core usage.
- **Notification Listener (`FocusNotificationListener`):** Optional user-enabled feature for **Notification Batching** (holding distracting notifications locally for digest times and silencing alerts during Focus sessions). No data leaves the device.

---

## 4. Data Safety Form & Privacy Policy

### 4.1 Play Console Data Safety Answers
Because Focus has **zero `INTERNET` permission**, zero analytics SDKs (no Firebase/Crashlytics/Mixpanel), zero ads, and zero cloud sync:
1. **Does your app collect or share any of the required user data types?** -> **`No`**
2. Upload/link your hosted Privacy Policy URL so Play Store displays *"No data shared with third parties"* and *"No data collected"*.

### 4.2 Ready-to-Host Privacy Policy Template
Host this as a static HTML/Markdown page (e.g., on GitHub Pages `https://<your-org>.github.io/focus-privacy/` or your domain) and paste the URL into **Play Console -> App content -> Privacy Policy**:

```markdown
# Privacy Policy for Focus (`com.evertrail.focus`)

Effective Date: December 5, 2026

Focus is built with a strict local-first, offline architecture. We respect your privacy and do not collect, transmit, sell, or share any personal data.

## 1. Offline-First Guarantee (No Internet Access)
Focus does not request the Android `INTERNET` permission and contains no analytics, advertising, or crash-reporting SDKs. All app usage records, focus sessions, daily goals, study stamps, notification digests, and backup files remain 100% locally on your device.

## 2. Sensitive Permissions & How They Are Used On-Device
- **AccessibilityService API:** Used solely after your explicit in-app consent to detect active app packages, supported browser URL bars, short-form video feeds (Shorts/Reels/Spotlight), YouTube Study Mode screens, and user-enabled anti-bypass triggers. Zero screen content, keystrokes, or messages are recorded, stored externally, or shared.
- **Usage Access (`PACKAGE_USAGE_STATS`):** Used locally via Android `UsageStatsManager` to measure your daily screen time, phone unlocks, and app limit durations.
- **Display Over Apps (`SYSTEM_ALERT_WINDOW`):** Used to display mindful pause countdowns, daily limit reminders, and Focus session lock screens.
- **Notification Access (`NotificationListenerService`):** Used locally only if you enable Notification Batching or Focus alert silencing. Held notifications are stored privately on-device and automatically deleted after 48 hours.
- **Camera / Photos (Optional):** Used only if you choose to attach a local Study Stamp photo after a focus session. Photos remain in private local app storage until you delete them or uninstall the app.

## 3. Data Deletion
You control all data on your device. You may export or delete local backups inside Settings, delete individual limits/schedules/stamps in the app, or clear all data at any time by clearing app storage or uninstalling Focus.

## 4. Contact
Questions or support requests: support@evertrail.example (replace with your real support email)
```

---

## 5. Store Listing, Graphics & Content Rating

### 5.1 Required Graphic Assets
| Asset | Exact Dimensions / Specs | Notes |
|---|---|---|
| **App Icon** | `512 x 512 px` PNG (32-bit, no alpha) | Export your high-res Nocturnal Slate Mint Sprout icon matching [ic_focus_launcher.xml](file:///Users/krish/Developer/Regain/Focus/app/src/main/res/drawable/ic_focus_launcher.xml). |
| **Feature Graphic** | `1024 x 500 px` PNG/JPG | Dark `#0B0E12` slate backdrop featuring your Study Goal ring + Rega mascot + clean headline *"Deep Focus. Zero Distractions. 100% Private."* |
| **Phone Screenshots** | `2` to `8` PNG/JPGs (16:9 or 9:16, min 320px, max 3840px) | You can showcase real device captures or clean renders based on [Focus/docs/stitch_screens/](file:///Users/krish/Developer/Regain/Focus/docs/stitch_screens/) (Study Goal Home, Focus Sanctuary, App Limit Overlay, Blocks, Planner, Progress, Streaks, Notification Inbox). |
| **7" & 10" Tablet Screenshots** *(Recommended)* | Capture responsive layouts on emulator or resize cleanly if targeting tablets. | Required for *"Designed for tablets"* badge. |

### 5.2 Store Listing Copy (Ready to Paste)
- **App Name (<= 30 chars):** `Focus: Study Timer & Blocker` *(28 chars)*
- **Short Description (<= 80 chars):**
  `Block Shorts & Reels, track screen time & study with offline Pomodoro timers.` *(77 chars)*
- **Full Description Draft:**
  > **Reclaim your study hours with Focus — a distraction-free, 100% private focus & screen-time studio.**
  >
  > No accounts. No subscriptions. No ads. Everything works locally on your device.
  >
  > **BLOCK DISTRACTIONS BEFORE THEY START**
  > - **Shorts, Reels & Spotlight Blocker:** Stop endless scrolling inside YouTube Shorts, Instagram Reels, Snapchat Spotlight, and Facebook Reels (Block 1st or Allow 1st modes).
  > - **Daily App Limits & Mindful Pauses:** Set custom app quotas with breathing countdowns, gentle coach reminders, and emergency bypass controls.
  > - **Website Blocker & YouTube Study Mode:** Block distracting sites across 8 major browsers, or lock YouTube strictly to study channels and keywords.
  > - **Strict Anti-Bypass Protections:** Optional split-screen, floating-window, and uninstall protections during deep work.
  >
  > **FOCUS SANCTUARY & STUDY HABITS**
  > - **Pomodoro, Timer & Stopwatch:** Crisp countdown dial with 13 Focus Sanctuary themes and 6 bundled offline ambient tracks (Binaural, Brown/Pink/White Noise).
  > - **Planner & Recurring Schedules:** Automate daily deep-study windows with weekday schedules and schedule streaks.
  > - **Streaks, Freezes & Study Stamps:** Protect your study streak with weekly freezes and capture private photo stamps after sessions.
  > - **Offline Notification Batching:** Hold distracting alerts in a private digest inbox and receive them at scheduled times.
  > - **Home Screen Widgets & Local Backup:** Track Screen Time, Study Goals, Phone Unlocks, and Streaks right from your home screen, with full JSON backup/restore.

### 5.3 Content Rating & Target Audience
- **Content Rating (IARC Questionnaire):** Answer `No` to violence, sexual content, profanity, gambling, user interaction/social sharing, and location sharing -> yields **Everyone / PEGI 3 / 3+**.
- **Target Audience & Content:** Select **13–15, 16–17, and 18+** (or **18+** only if you want zero Google Play Families Policy audit overhead). Avoid selecting `< 13` unless you specifically design a Families-compliant experience.
- **Ads:** Select **`No, my app does not contain ads`**.
- **Category:** **Productivity** (Tags: *Time management*, *Study*, *Digital wellbeing*).

---

## 6. Testing Tracks & Production Rollout Strategy

1. **Internal Testing (Up to 100 Testers — Immediate):**
   - Upload `app-release.aab` to **Internal testing** first.
   - Install via the Play Store Internal Testing opt-in link on a physical Android 13/14/15 device.
   - **Why this matters:** Sideloaded APKs trigger Android 13+ *"Restricted setting"* blocks on Accessibility and Notification Listener; installing from Play Console's Internal Testing track **removes that OS restriction** so you can verify the exact end-user permission experience!
2. **Closed Testing (Mandatory for New Personal Play Accounts):**
   - If using a **personal developer account created after Nov 2023**, Google requires **12 testers opted in for 14 consecutive days** in a **Closed testing** track before enabling **Apply for Production**.
   - **Organization developer accounts** (D-U-N-S verified) can apply for Production directly after internal QA.
3. **Production Staged Rollout:**
   - Release at **10%** -> monitor Play Console **Android Vitals** (crash rate `< 1.09%`, ANR `< 0.47%`) for 48 hours -> increase to **25% -> 50% -> 100%**.

---

## 7. Pre-Submission Smoke-Test Checklist (Physical Device via Internal Testing)

- [ ] **Fresh-install Onboarding:** Complete all 7 steps (`OnboardingFlowScreen`), search an exam, grant all 7 permissions, verify **Prominent Disclosure Dialog** appears before Usage Access, Overlay, Accessibility, and Notification Access, and verify Settings stays open without bouncing back prematurely.
- [ ] **Accessibility Blocking & No PiP:** Turn on YouTube Shorts Blocker -> open a Short in YouTube -> confirm player exits completely (`exitVideoPlayerBeforeBlock`) with **no** floating PiP window remaining.
- [ ] **Daily App Limit Overlay:** Set a 1-minute limit on a test app -> exceed limit -> verify `OverlayActivity` displays Rega mascot, coach tip, breathing gate, Emergency Use counter, and `Close <App>`.
- [ ] **Focus Timer & Bundled Music:** Start a Pomodoro session -> pick each of the 6 bundled MP3s (`assets/focus_music/*.mp3`) -> switch between themes (`assets/focus_themes/*.jpg`) -> adjust volume slider -> pause/finish -> verify After-Focus Celebration & Study Stamp capture (`Scalloped`/`Circle`/`Ticket`/`Square`).
- [ ] **Notification Batching:** Enable Notification Access + Batching -> receive test notification -> confirm grouped drawer in Inbox -> test `Always Instant`, `Open`, and `Clear All Batched`.
- [ ] **Local Backup & Restore:** Export JSON snapshot in Settings -> clear app data or test import -> confirm schedules, limits, and categories restore cleanly.
- [ ] **Play Console Links Live:** Verify your Privacy Policy URL loads publicly (`HTTP 200`, no login wall) and your Unlisted YouTube demo video plays without restrictions.
