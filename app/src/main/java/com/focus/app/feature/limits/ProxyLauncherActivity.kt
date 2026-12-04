package com.focus.app.feature.limits

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.focus.app.core.database.dao.AppLimitDao
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Transparent Home-forwarding trampoline (port of Regain's ProxyLauncherActivity).
 * Disabled by default in manifest until the user enables Focus as Proxy Launcher.
 */
@AndroidEntryPoint
class ProxyLauncherActivity : ComponentActivity() {

    @Inject lateinit var appLimitDao: AppLimitDao

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            val saved = appLimitDao.getSelectedLauncher()
            if (saved != null && saved.packageName != packageName) {
                runCatching {
                    val forward = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        component = ComponentName(saved.packageName, saved.activityClassName)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(forward)
                }
            }
            finish()
        }
    }
}
