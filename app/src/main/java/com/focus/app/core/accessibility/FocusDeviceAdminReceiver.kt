package com.focus.app.core.accessibility

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * Device Admin receiver enforcing uninstall friction when Uninstall Protection is enabled.
 */
class FocusDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Disabling Focus Device Admin removes uninstall protection."
    }
}
