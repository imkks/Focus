package com.focus.app.core.monitor

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.focus.app.core.database.dao.AppLimitDao
import com.focus.app.core.database.entity.UserSelectedLauncherEntity
import com.focus.app.feature.limits.ProxyLauncherActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ports Regain's ProxyLauncher setup, real-launcher capture (priority != -1000),
 * and onResume enabled-state sync (LNr/i.q, LC0/d.h, LXo/s.v, LHc/a).
 */
@Singleton
class ProxyLauncherManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appLimitDao: AppLimitDao,
) {

    fun resolveCurrentHomeComponent(): ComponentName? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        } ?: return null

        if (info.priority == -1000) return null // Disambiguation resolver
        val activityInfo = info.activityInfo ?: return null
        return ComponentName(activityInfo.packageName, activityInfo.name)
    }

    fun isFocusDefaultLauncher(): Boolean {
        return resolveCurrentHomeComponent()?.packageName == context.packageName
    }

    fun setProxyLauncherEnabled(enabled: Boolean) {
        val component = ComponentName(context, ProxyLauncherActivity::class.java)
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        context.packageManager.setComponentEnabledSetting(
            component,
            state,
            PackageManager.DONT_KILL_APP,
        )
    }

    suspend fun prepareAndOpenHomeChooser(): Intent = withContext(Dispatchers.IO) {
        val current = resolveCurrentHomeComponent()
        if (current != null && current.packageName != context.packageName) {
            appLimitDao.upsertSelectedLauncher(
                UserSelectedLauncherEntity(
                    id = 1,
                    packageName = current.packageName,
                    activityClassName = current.className,
                ),
            )
        }
        setProxyLauncherEnabled(true)
        Intent(Settings.ACTION_HOME_SETTINGS)
    }

    fun syncProxyLauncherEnabledState() {
        setProxyLauncherEnabled(isFocusDefaultLauncher())
    }
}
