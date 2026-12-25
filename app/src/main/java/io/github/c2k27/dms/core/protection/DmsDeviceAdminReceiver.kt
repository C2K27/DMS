package io.github.c2k27.dms.core.protection

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class DmsDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }
}
