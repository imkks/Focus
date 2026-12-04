package com.focus.app.core.config

/**
 * Verified behavioral constants and default thresholds ported from Regain's
 * rc_defaults.xml and compiled bytecode. All features are unlocked (no Pro gates).
 */
object FocusDefaults {
    // Monitoring & Usage Sync
    const val CHECK_APP_INTERVAL_MS = 900L
    const val ACCESSIBILITY_HEARTBEAT_STALE_MS = 5_000L
    const val MONITOR_HEARTBEAT_DB_INTERVAL_MS = 1_800_000L
    const val FOREGROUND_CACHE_FULL_REFRESH_TTL_MS = 45_001L
    const val EVENT_DATA_EXPIRY_DAYS = 30
    const val EVENT_USAGE_LOOKBACK_LIMIT = 3
    const val TODAY_USAGE_CACHE_TTL_MS = 60_000L
    const val EVENT_SYNC_RESET_EXPIRY_MINS = 30L
    const val SERVICE_CHECK_INTERVAL_MINUTES = 10L
    const val SERVICE_FIXING_CHECK_INTERVAL_MINUTES = 60L
    const val MILLIS_IN_DAY = 86_400_000L

    // App Limits & Doom-Scroll Detection
    const val DEFAULT_APP_LIMIT_MINS = 30
    const val APP_LIMIT_SUGGESTION_RATIO = 0.75
    const val APP_LIMIT_SUGGESTION_MIN_MINS = 20
    const val APP_LIMIT_REACHED_WAIT_SECS = 7
    const val SNOOZE_EXPIRY_GUARD_SECS = 11L
    const val EMERGENCY_USE_DURATION_MS = 300_000L // 5 min
    const val IGNORE_LIMIT_SNOOZE_MS = 600_000L // 10 min
    const val ONE_MORE_MIN_SNOOZE_MS = 60_000L // 1 min
    const val NUDGE_EXPIRY_DAYS = 3L
    const val REGA_OVERLAY_COOLDOWN_MS = 1_800_000L // 30 min
    val SNOOZE_CHIPS_MINS = listOf(1, 2, 5, 10, 20)
    val SNOOZE_WAIT_MILLIS_BY_MIN = mapOf(
        1 to 1_000L,
        2 to 3_000L,
        5 to 3_000L,
        10 to 7_000L,
        20 to 7_000L,
    )
    val DOOM_SCROLL_MINUTES = listOf(30, 20, 10)
    val DOOM_SCROLL_WAIT_SECS = listOf(7, 5, 3)
    const val DOOM_SCROLL_THRESHOLD = 0.8

    // Focus Timer & Pomodoro
    const val DEFAULT_TIMER_DURATION_MS = 1_500_000L // 25 min
    const val DEFAULT_BREAK_DURATION_MS = 300_000L // 5 min
    const val DEFAULT_LONG_BREAK_DURATION_MS = 600_000L // 10 min
    const val DEFAULT_BREAKS_ALLOWED = 1
    const val DEFAULT_POMODORO_ROUNDS_PER_CYCLE = 3
    const val MAX_SESSION_STATS_DURATION_MS = 28_800_000L // 8h anomaly cap
    const val MIN_SESSION_APP_USAGE_MS = 6_000L
    const val FT_INACTIVITY_THRESHOLD_HOURS = 2L
    val CONFETTI_MILESTONE_PERCENTAGES = listOf(25, 50, 60, 75, 90)

    // Streaks
    const val STREAK_MIN_SESSION_MS = 300_000L // 5 min
    const val STREAK_REPAIR_SESSION_MS = 1_800_000L // 30 min
    const val STREAK_FREEZES_PER_ISO_WEEK = 2
    const val STREAK_REPAIR_WINDOW_DAYS = 3L
    const val STUDY_GOAL_BACKFILL_MAX_DAYS = 370L

    // Study Stamps
    const val STUDY_STAMP_MAX_CAPTION_LENGTH = 160
    const val STUDY_STAMP_FULL_MAX_EDGE_PX = 1080
    const val STUDY_STAMP_THUMB_MAX_EDGE_PX = 256
    const val STUDY_STAMP_FULL_WEBP_QUALITY = 82
    const val STUDY_STAMP_THUMB_WEBP_QUALITY = 70

    // AI Coach
    val AI_COACH_MORNING_HOURS = setOf(6, 7, 8, 9, 10, 11)
    val AI_COACH_EVENING_HOURS = setOf(17, 18, 19, 20, 21)
    val AI_COACH_NIGHT_HOURS = setOf(22, 23, 0, 1, 2, 3, 4)
    const val AI_COACH_LOW_MIN = 0
    const val AI_COACH_LOW_MAX = 20
    const val AI_COACH_HIGH_MIN = 60
    const val AI_COACH_HIGH_MAX = 1440
    const val AI_COACH_MONEY_PROMPT_WEIGHT = 0.33
    const val AI_COACH_SMALL_RESPONSE_LIMIT = 90

    // Notification Batching
    val NB_DAILY_SCHEDULE_MINUTES = listOf(540, 780, 1020, 1320) // 09:00, 13:00, 17:00, 22:00
    const val NB_INBOX_EXPIRY_DAYS = 2L
    const val NB_HISTORY_EXPIRY_DAYS = 30L
    val NB_WHATSAPP_INSTANT_ALLOWED_IDS = setOf(4)

    // Accessibility & In-App Blocking
    const val MAX_TREE_WALK_NODES = 2000
    const val SPATIAL_MERGE_THRESHOLD_PX = 10
    const val SHORTS_COLUMN_RIGHT_EDGE_RATIO = 0.75
    const val SHORTS_MIN_MATCHES = 3
    const val SHORTS_OVERLAY_COOLDOWN_MS = 1_000L

    // Pre-selected distracting apps (from rc_defaults.xml)
    val PRE_SELECTED_DISTRACTING_APPS = listOf(
        "com.google.android.youtube",
        "com.instagram.android",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.instagram.lite",
        "com.instagram.barcelona",
        "com.snapchat.android",
        "com.twitter.android",
        "com.ss.android.ugc.trill",
        "com.reddit.frontpage",
        "tv.twitch.android.app",
        "com.linkedin.android",
        "com.zhiliaoapp.musically",
        "app.revanced.android.youtube",
        "app.rvx.android.youtube",
    )

    // Eligible YouTube variants for Shorts blocking & Productive Mode (c.L / c.U)
    val YOUTUBE_PACKAGES = setOf(
        "com.google.android.youtube",
        "app.revanced.android.youtube",
        "app.rvx.android.youtube",
        "com.gold.android.youtube",
        "app.rex.android.youtube",
        "com.rvx.android.youtube",
        "com.rve.android.youtube",
        "com.gbox.com.google.android.youtube",
        "com.ktd.android.youtube",
    )

    // Eligible Browsers for Website blocking & Productive Mode (c.c / c.f)
    val BROWSER_PACKAGES = setOf(
        "com.android.chrome",
        "com.brave.browser",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.duckduckgo.mobile.android",
        "org.mozilla.firefox",
        "com.sec.android.app.sbrowser",
        "com.zoho.primeum.stable",
    )

    // Whitelisted activity classes & self overlays (Lwu/b.j)
    val OVERLAY_WHITELIST_CLASS_NAMES = setOf(
        "com.whatsapp.voipcalling.VoipActivityV2",
        "com.whatsapp.calling.ui.VoipActivityV3",
        "org.chromium.chrome.browser.customtabs.TranslucentCustomTabActivity",
        "com.miui.permcenter.privacymanager.SpecialPermissionInterceptActivity",
        "com.focus.app.feature.limits.OverlayActivity",
        "com.focus.app.feature.limits.ProxyLauncherActivity",
        "com.focus.app.feature.blocking.ContentBlockActivity",
        "com.focus.app.feature.blocking.BlockProtectionActivity",
        "com.focus.app.feature.focus.FTOverlayActivity",
    )

    val UNSUPPORTED_APPS = setOf(
        "com.mygate.user",
        "com.android.systemui",
    )

    val LAUNCHER_PACKAGE_TOKENS = listOf("launcher", "quickstep", "trebuchet")
    val RECENTS_CLASS_OR_PKG_TOKENS = listOf("recents", "recentapps", "overview", "fallbackrecents")
    val SETTINGS_APP_LOCK_TOKENS = listOf(
        "accesscontrol", "appunlock", "applock", "biometric", "credential", "fingerprint", "password",
    )
}
