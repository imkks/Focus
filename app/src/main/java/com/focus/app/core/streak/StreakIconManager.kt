package com.focus.app.core.streak

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Applies the selected dynamic launcher icon across the 28 manifest <activity-alias> components
 * while deferring component swaps until the app moves to background so Launcher isn't restarted mid-use.
 */
@Singleton
class StreakIconManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val iconSelector: StreakIconSelector,
    private val prefs: SharedPreferences,
) {

    companion object {
        private const val KEY_ACTIVE_ICON = "ACTIVE_STREAK_ICON_ALIAS"
        private const val KEY_SHOWN_PREFIX = "ICON_SHOWN_COUNT_"
    }

    @Volatile
    private var isForegrounded: Boolean = false

    @Volatile
    private var pendingAlias: StreakIconAlias? = null

    private val _activeIcon = MutableStateFlow(loadSavedIcon())
    val activeIcon: StateFlow<StreakIconAlias> = _activeIcon.asStateFlow()

    fun setForeground(foreground: Boolean) {
        val wasForeground = isForegrounded
        isForegrounded = foreground
        if (wasForeground && !foreground) {
            pendingAlias?.let { alias ->
                pendingAlias = null
                applyIconAlias(alias)
            }
        }
    }

    fun evaluateAndScheduleIcon(
        streak: StudyStreakSnapshot,
        epochDay: Long,
        hourOfDay: Int,
        daysInactive: Int,
    ): StreakIconAlias {
        if (!iconSelector.isDeviceSupportedForDynamicIcons(Build.VERSION.SDK_INT, Build.MANUFACTURER)) {
            return StreakIconAlias.DEFAULT
        }
        val shownCounts = StreakIconAlias.entries.associateWith {
            prefs.getInt(KEY_SHOWN_PREFIX + it.aliasSuffix, 0)
        }
        val target = iconSelector.chooseIcon(
            streak = streak,
            epochDay = epochDay,
            hourOfDay = hourOfDay,
            daysInactive = daysInactive,
            shownCounts = shownCounts,
        )
        if (isForegrounded) {
            pendingAlias = target
        } else {
            applyIconAlias(target)
        }
        return target
    }

    fun applyIconAlias(target: StreakIconAlias) {
        if (!iconSelector.isDeviceSupportedForDynamicIcons(Build.VERSION.SDK_INT, Build.MANUFACTURER)) {
            return
        }
        val pm = context.packageManager
        val pkg = context.packageName
        StreakIconAlias.entries.forEach { alias ->
            val desiredState = if (alias == target) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            val cn = ComponentName(pkg, alias.fullComponentClassName("com.focus.app"))
            runCatching {
                if (pm.getComponentEnabledSetting(cn) != desiredState) {
                    pm.setComponentEnabledSetting(cn, desiredState, PackageManager.DONT_KILL_APP)
                }
            }
        }
        val prevCount = prefs.getInt(KEY_SHOWN_PREFIX + target.aliasSuffix, 0)
        prefs.edit()
            .putString(KEY_ACTIVE_ICON, target.aliasSuffix)
            .putInt(KEY_SHOWN_PREFIX + target.aliasSuffix, prevCount + 1)
            .apply()
        _activeIcon.value = target
    }

    private fun loadSavedIcon(): StreakIconAlias {
        val saved = prefs.getString(KEY_ACTIVE_ICON, StreakIconAlias.DEFAULT.aliasSuffix)
        return StreakIconAlias.entries.firstOrNull { it.aliasSuffix == saved } ?: StreakIconAlias.DEFAULT
    }
}
