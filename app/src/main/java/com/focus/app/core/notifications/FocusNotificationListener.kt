package com.focus.app.core.notifications

import android.app.Notification
import android.app.PendingIntent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.focus.app.core.database.dao.FeatureStatusDao
import com.focus.app.core.database.dao.FocusDao
import com.focus.app.core.database.dao.NotificationDao
import com.focus.app.core.database.entity.NotificationCurrentTagEntity
import com.focus.app.core.database.entity.NotificationHistoryEntity
import com.focus.app.core.database.entity.NotificationMetaEntity
import com.focus.app.core.focus.FocusRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Port of Regain's NotificationListener 3-step pipeline:
 * 1. C68 / Focus Mode notification suppression
 * 2. Notification Batching gate
 * 3. 6-tier COALESCE tag resolution & scheduled inbox batching
 */
@AndroidEntryPoint
class FocusNotificationListener : NotificationListenerService() {

    @Inject lateinit var tagEngine: NotificationTagEngine
    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var focusDao: FocusDao
    @Inject lateinit var featureStatusDao: FeatureStatusDao
    @Inject lateinit var notificationDao: NotificationDao

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private val cachedContentIntents = ConcurrentHashMap<String, PendingIntent>()

        fun getCachedIntent(key: String): PendingIntent? = cachedContentIntents[key]
        fun removeCachedIntent(key: String) {
            cachedContentIntents.remove(key)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        val pkg = posted.packageName ?: return
        val notification = posted.notification ?: return
        val key = posted.key ?: return
        val extras = notification.extras

        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.channelId ?: ""
        } else {
            ""
        }
        val groupKey = posted.groupKey
        val category = notification.category
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
        val isClearable = posted.isClearable
        val notifId = posted.id
        val postTime = posted.postTime

        scope.launch {
            runCatching {
                val now = System.currentTimeMillis()
                val snapshot = focusRepository.getActiveFocusSessionSnapshot(now)
                val activeSession = focusDao.getActiveSession()
                val blockNotifsInSession = activeSession?.isNotificationsBlocked == true ||
                    snapshot.isActive

                val isPkgBlocked = pkg in snapshot.blockedApps || pkg in snapshot.restrictedApps

                // Step 1: C68 / Focus Mode suppression
                if (tagEngine.shouldSuppressForFocusMode(
                        packageName = pkg,
                        ownPackage = packageName,
                        isClearable = isClearable,
                        isOngoing = isOngoing,
                        category = category,
                        isFocusSessionActive = snapshot.isActive,
                        isNotificationsBlocked = blockNotifsInSession,
                        isPausedOrOnBreak = snapshot.isPaused || snapshot.isOnBreak,
                        isPkgBlocked = isPkgBlocked,
                    )
                ) {
                    cancelNotification(key)
                    return@runCatching
                }

                // Always record history timestamp for dead-listener health checks
                notificationDao.insertHistory(
                    NotificationHistoryEntity(
                        appId = pkg,
                        channelId = channelId,
                        key = key,
                        title = title ?: pkg,
                        postTime = postTime,
                    ),
                )

                // Step 2: Check Notification Batching gate
                val nbStatus = featureStatusDao.getById(NotificationTagEngine.FEATURE_NOTIFICATION_BATCHING)
                if (nbStatus?.isEnabled != true) return@runCatching
                val pauseUntil = nbStatus.pauseExpiryTime
                if (pauseUntil != null && now < pauseUntil) return@runCatching
                if (pkg == packageName) return@runCatching

                // Step 3: 6-tier tag resolution
                val isSystemNonLauncher = isSystemNonLauncherApp(pkg)
                val userExactKeyTag = notificationDao.getUserTag(pkg, channelId, key)
                val userChannelTag = notificationDao.getUserTag(pkg, channelId, "")
                val userAppTag = notificationDao.getUserTag(pkg, "", "")
                val adminChannelTag = notificationDao.getAdminWhitelistedTag(pkg, channelId)
                val adminAppTag = notificationDao.getAdminWhitelistedTag(pkg, "")

                val resolvedTag = tagEngine.resolveSixTierTag(
                    packageName = pkg,
                    channelId = channelId,
                    notificationKey = key,
                    notificationId = notifId,
                    isOngoing = isOngoing,
                    isSystemNonLauncherApp = isSystemNonLauncher,
                    userExactKeyTag = userExactKeyTag,
                    userChannelTag = userChannelTag,
                    userAppTag = userAppTag,
                    adminChannelWhitelistTag = adminChannelTag,
                    adminAppWhitelistTag = adminAppTag,
                )

                notificationDao.upsertCurrentTag(
                    NotificationCurrentTagEntity(
                        packageName = pkg,
                        channelId = channelId,
                        notificationKey = key,
                        tag = resolvedTag,
                        createdAt = now,
                        modifiedAt = now,
                    ),
                )

                if (resolvedTag == NotificationTagEngine.TAG_SCHEDULED && isClearable) {
                    notification.contentIntent?.let { cachedContentIntents[key] = it }
                    notificationDao.upsertMeta(
                        NotificationMetaEntity(
                            key = key,
                            id = notifId,
                            title = title,
                            text = text,
                            expandedText = bigText,
                            category = category,
                            packageName = pkg,
                            postTime = postTime,
                            channelId = channelId,
                            tag = resolvedTag,
                            groupKey = groupKey,
                            subText = subText,
                            bigText = bigText,
                            isClearable = isClearable,
                            isDismissed = false,
                            createdAt = now,
                            modifiedAt = now,
                        ),
                    )
                    cancelNotification(key)
                }
            }
        }
    }

    private fun isSystemNonLauncherApp(pkg: String): Boolean {
        return runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val hasLauncher = packageManager.getLaunchIntentForPackage(pkg) != null
            isSystem && !hasLauncher
        }.getOrDefault(false)
    }
}
