package io.github.c2k27.dms.core.protection

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * Optional Device Admin Receiver for DMS.
 * Strictly separated from standard vault encryption/erasure:
 * - Enables optional lockNow() during emergency panic protection.
 * - Enables explicitly authorized wipeData() ONLY when provisioned as Device Admin/Device Owner
 *   and confirmed by the user.
 */
class DmsDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }
}
