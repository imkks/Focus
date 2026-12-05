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

        if (!userExactKeyTag.isNullOrBlank()) return userExactKeyTag
        if (!userChannelTag.isNullOrBlank()) return userChannelTag

        return listOf(
            userAppTag,
            adminChannelWhitelistTag,
            adminAppWhitelistTag,
        ).firstOrNull { !it.isNullOrBlank() } ?: TAG_SCHEDULED
    }

    fun parseScheduleSlotsCsv(csv: String?): List<Int> {
        val parsed = csv.orEmpty()
            .split(',', ';')
            .mapNotNull { token ->
                val clean = token.trim()
                when {
                    clean.contains(':') -> {
                        val parts = clean.split(':')
                        val h = parts.getOrNull(0)?.toIntOrNull()
                        val m = parts.getOrNull(1)?.toIntOrNull()
                        if (h != null && m != null && h in 0..23 && m in 0..59) h * 60 + m else null
                    }
                    else -> clean.toIntOrNull()?.takeIf { it in 0..1439 }
                }
            }
            .distinct()
            .sorted()
        return parsed.ifEmpty { FocusDefaults.NB_DAILY_SCHEDULE_MINUTES.sorted() }
    }

    fun nextDigestMinutesOfDay(currentMinuteOfDay: Int, customSlotsCsv: String? = null): Int {
        val slots = parseScheduleSlotsCsv(customSlotsCsv)
        return slots.firstOrNull { it > currentMinuteOfDay } ?: slots.first()
    }

    fun delayMillisUntilNextDigest(nowMs: Long, customSlotsCsv: String? = null): Long {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMs }
        val currentMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        val slots = parseScheduleSlotsCsv(customSlotsCsv)
        val nextToday = slots.firstOrNull { it > currentMin }
        val targetCal = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMs
            if (nextToday == null) {
                add(java.util.Calendar.DAY_OF_YEAR, 1)
                set(java.util.Calendar.HOUR_OF_DAY, slots.first() / 60)
                set(java.util.Calendar.MINUTE, slots.first() % 60)
            } else {
                set(java.util.Calendar.HOUR_OF_DAY, nextToday / 60)
                set(java.util.Calendar.MINUTE, nextToday % 60)
            }
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        return (targetCal.timeInMillis - nowMs).coerceAtLeast(60_000L)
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
