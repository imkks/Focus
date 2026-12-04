package com.focus.app.core.notifications

import com.focus.app.core.config.FocusDefaults
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure JVM port of Regain's NotificationListener 3-step pipeline & 6-tier COALESCE tagger (LT8/g;->c).
 */
@Singleton
class NotificationTagEngine @Inject constructor() {

    companion object {
        const val TAG_INSTANT = "instant"
        const val TAG_SCHEDULED = "scheduled"
        const val TAG_PROTECTED_INSTANT = "protected_instant"

        const val FEATURE_NOTIFICATION_BATCHING = "NOTIFICATION_BATCHING"

        val KEY_LEVEL_EXEMPT_PACKAGES = listOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
            "com.instagram.android",
            "com.discord",
            "org.telegram.messenger",
        )

        val WHATSAPP_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
        )

        private val EXEMPT_CATEGORIES = setOf("call", "alarm", "transport")
    }

    /**
     * Step 1: C68 / Focus Mode notification suppression check.
     */
    fun shouldSuppressForFocusMode(
        packageName: String,
        ownPackage: String,
        isClearable: Boolean,
        isOngoing: Boolean,
        category: String?,
        isFocusSessionActive: Boolean,
        isNotificationsBlocked: Boolean,
        isPausedOrOnBreak: Boolean,
        isPkgBlocked: Boolean,
    ): Boolean {
        if (packageName == ownPackage) return false
        if (!isClearable || isOngoing) return false
        if (category != null && category.lowercase() in EXEMPT_CATEGORIES) return false
        if (!isFocusSessionActive || !isNotificationsBlocked || isPausedOrOnBreak) return false
        return isPkgBlocked
    }

    /**
     * Step 3: 6-tier COALESCE tag resolution:
     * (1) user(pkg, channel, key) -> (2) user(pkg, channel, '') -> (3) user(pkg, '', '')
     * -> (4) admin(pkg, channel, whitelist=1) -> (5) admin(pkg, '', whitelist=1) -> (6) 'scheduled'
     */
    fun resolveSixTierTag(
        packageName: String,
        channelId: String?,
        notificationKey: String,
        notificationId: Int,
        isOngoing: Boolean,
        isSystemNonLauncherApp: Boolean,
        userExactKeyTag: String?,
        userChannelTag: String?,
        userAppTag: String?,
        adminChannelWhitelistTag: String?,
        adminAppWhitelistTag: String?,
    ): String {
        if (isOngoing || isSystemNonLauncherApp) {
            return TAG_INSTANT
        }
        if (packageName in WHATSAPP_PACKAGES &&
            notificationId in FocusDefaults.NB_WHATSAPP_INSTANT_ALLOWED_IDS
        ) {
            return TAG_INSTANT
        }
        if (packageName in WHATSAPP_PACKAGES &&
            channelId != null &&
            channelId.contains("silent_notifications", ignoreCase = true)
        ) {
            return TAG_SCHEDULED
        }

        return listOf(
            userExactKeyTag,
            userChannelTag,
            userAppTag,
            adminChannelWhitelistTag,
            adminAppWhitelistTag,
        ).firstOrNull { !it.isNullOrBlank() } ?: TAG_SCHEDULED
    }

    fun nextDigestMinutesOfDay(currentMinuteOfDay: Int): Int {
        val slots = FocusDefaults.NB_DAILY_SCHEDULE_MINUTES.sorted()
        return slots.firstOrNull { it > currentMinuteOfDay } ?: slots.first()
    }

    fun formatMinutesSlot(minutesOfDay: Int): String {
        return "%02d:%02d".format(minutesOfDay / 60, minutesOfDay % 60)
    }

    fun isListenerLikelyDead(
        lastNotificationHistoryTs: Long?,
        nowMs: Long,
    ): Boolean {
        if (lastNotificationHistoryTs == null) return true
        return (nowMs - lastNotificationHistoryTs) > FocusDefaults.MILLIS_IN_DAY
    }
}
