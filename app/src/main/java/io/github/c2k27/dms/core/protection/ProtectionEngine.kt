package io.github.c2k27.dms.core.protection

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.c2k27.dms.MainActivity
import io.github.c2k27.dms.R
import io.github.c2k27.dms.core.audit.AuditEngine
import io.github.c2k27.dms.core.crypto.VaultCryptoEngine
import io.github.c2k27.dms.core.policy.PolicyAction
import io.github.c2k27.dms.core.risk.RiskAssessmentEngine
import io.github.c2k27.dms.core.storage.DmsPreferencesRepository
import io.github.c2k27.dms.core.storage.RiskLevel
import io.github.c2k27.dms.core.storage.UsbWipeTarget
import io.github.c2k27.dms.core.storage.VaultFileDao
import java.io.File
import java.security.SecureRandom

sealed class DeviceWipeResult {
    data object Dispatched : DeviceWipeResult()
    data class NotAuthorized(val reason: String) : DeviceWipeResult()
    data class Failed(val error: String) : DeviceWipeResult()
}

data class ProtectionExecutionReport(
    val executedActions: List<String>,
    val screenLockedViaAdmin: Boolean = false
)

class ProtectionEngine(
    private val context: Context,
    private val cryptoEngine: VaultCryptoEngine,
    private val preferences: DmsPreferencesRepository,
    private val vaultFileDao: VaultFileDao,
    private val auditEngine: AuditEngine,
    private val deviceWipeInvoker: ((Int) -> Unit)? = null
) {
    companion object {
        const val CHANNEL_MONITOR = "dms_monitor_channel"
        const val CHANNEL_ALERTS = "dms_alerts_channel"
        const val ALERT_NOTIFICATION_ID = 4102
        const val USB_WIPE_NOTIFICATION_ID = 4103
        const val PRE_ERASE_WARNING_NOTIFICATION_ID = 4104
    }

    private val devicePolicyManager: DevicePolicyManager =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    private fun invokeDevicePolicyWipe(flags: Int) {
        deviceWipeInvoker?.invoke(flags) ?: devicePolicyManager.wipeData(flags)
    }

    val adminComponent: ComponentName =
        ComponentName(context, DmsDeviceAdminReceiver::class.java)

    fun ensureNotificationChannels() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR,
            context.getString(R.string.notification_channel_monitor_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_monitor_desc)
            lockscreenVisibility = NotificationCompat.VISIBILITY_SECRET
            setShowBadge(false)
        }
        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            context.getString(R.string.notification_channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_alerts_desc)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }
        nm.createNotificationChannel(monitorChannel)
        nm.createNotificationChannel(alertsChannel)
    }

    fun isDeviceAdminActive(): Boolean = try {
        devicePolicyManager.isAdminActive(adminComponent)
    } catch (_: Exception) {
        false
    }

    fun isDeviceOwner(): Boolean = try {
        devicePolicyManager.isDeviceOwnerApp(context.packageName)
    } catch (_: Exception) {
        false
    }

    fun createEnableDeviceAdminIntent(): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getString(R.string.device_admin_description)
            )
        }
    }

    suspend fun executeLevel1Protection(
        actions: Set<PolicyAction>,
        reason: String,
        riskLevel: RiskLevel,
        eventCode: String = "LEVEL1_PROTECT"
    ): ProtectionExecutionReport {
        val executed = mutableListOf<String>()
        var screenLocked = false

        if (actions.contains(PolicyAction.INVALIDATE_SESSIONS) || actions.contains(PolicyAction.LOCK_VAULT)) {
            cryptoEngine.clearSessionKeys()
            executed.add("SESSION_KEYS_ZEROED")
        }

        if (actions.contains(PolicyAction.CLEAR_CLIPBOARD_AND_TEMP)) {
            clearClipboardSafely()
            clearTemporaryDecryptedFiles()
            executed.add("CLIPBOARD_AND_TEMP_CLEARED")
        }

        if (actions.contains(PolicyAction.HIDE_SENSITIVE_PREVIEWS)) {
            cancelSensitiveNotifications()
            executed.add("PREVIEWS_HIDDEN")
        }

        if (actions.contains(PolicyAction.LOCK_VAULT) || actions.contains(PolicyAction.REQUIRE_FRESH_AUTH)) {
            preferences.updatePolicy { cfg ->
                cfg.copy(
                    isVaultLocked = true,
                    requireFreshAuth = true,
                    hideSensitivePreviews = cfg.hideSensitivePreviews || actions.contains(PolicyAction.HIDE_SENSITIVE_PREVIEWS)
                )
            }
            executed.add("VAULT_LOCKED")
        }

        if (actions.contains(PolicyAction.LOCK_DEVICE_SCREEN) && isDeviceAdminActive()) {
            try {
                devicePolicyManager.lockNow()
                screenLocked = true
                executed.add("DEVICE_SCREEN_LOCKED")
            } catch (_: SecurityException) {
                executed.add("SCREEN_LOCK_UNAVAILABLE")
            }
        }

        if (actions.contains(PolicyAction.GENERATE_LOCAL_ALERT)) {
            postLocalSecurityAlert(
                title = "DMS Protection Triggered",
                body = "Local security action applied. Open DMS to inspect status."
            )
            executed.add("LOCAL_ALERT_POSTED")
        }

        if (actions.contains(PolicyAction.LOG_AUDIT_EVENT)) {
            auditEngine.recordEvent(
                eventCode = eventCode,
                riskLevel = riskLevel,
                actionTaken = executed.joinToString("+").ifBlank { "LOG_ONLY" },
                detail = reason
            )
        }

        return ProtectionExecutionReport(executed, screenLocked)
    }

    suspend fun executeVaultCryptographicErasure(reason: String): ProtectionExecutionReport {
        val executed = mutableListOf<String>()

        cryptoEngine.destroyMasterKey()
        executed.add("MASTER_KEY_DESTROYED")

        val vaultDir = File(context.filesDir, "dms_vault")
        if (vaultDir.exists()) {
            val random = SecureRandom()
            vaultDir.listFiles()?.forEach { file ->
                overwriteAndDelete(file, random)
            }
            vaultDir.deleteRecursively()
        }
        executed.add("CIPHERTEXT_PURGED")

        vaultFileDao.deleteAll()
        executed.add("METADATA_WIPED")

        clearTemporaryDecryptedFiles()
        clearClipboardSafely()
        cancelSensitiveNotifications()
        executed.add("TEMP_AND_CLIPBOARD_PURGED")

        val previousEpoch = preferences.getPolicySnapshot().masterKeyEpoch
        val nextEpoch = (previousEpoch + 1).coerceAtLeast(1)
        cryptoEngine.setActiveMasterKeyEpoch(nextEpoch)
        cryptoEngine.ensureMasterKey()
        val newFingerprint = cryptoEngine.generateKeyFingerprint()
        preferences.updatePolicy { cfg ->
            cfg.copy(
                isVaultLocked = true,
                requireFreshAuth = true,
                masterKeyFingerprint = newFingerprint,
                masterKeyEpoch = nextEpoch,
                preEraseWarningSentForAuthTimestamp = 0L,
                currentRiskLevel = RiskLevel.HIGH,
                lastAttentionReason = "Vault cryptographically erased ($reason)"
            )
        }

        auditEngine.recordEvent(
            eventCode = "VAULT_CRYPTO_ERASED",
            riskLevel = RiskLevel.HIGH,
            actionTaken = executed.joinToString("+"),
            detail = "Master key destroyed and local vault files purged. Reason: $reason. External copies are unaffected."
        )

        return ProtectionExecutionReport(executed)
    }

    suspend fun executeStealthDuressWipeAndReset(
        riskEngine: RiskAssessmentEngine? = null,
        openCleanEmptySession: Boolean = true
    ): ProtectionExecutionReport {
        val executed = mutableListOf<String>()

        cryptoEngine.destroyMasterKey()
        cryptoEngine.destroyAuditKey()
        executed.add("ALL_KEYS_DESTROYED")

        val vaultDir = File(context.filesDir, "dms_vault")
        if (vaultDir.exists()) {
            val random = SecureRandom()
            vaultDir.listFiles()?.forEach { file ->
                overwriteAndDelete(file, random)
            }
            vaultDir.deleteRecursively()
        }
        executed.add("CIPHERTEXT_PURGED")

        vaultFileDao.deleteAll()
        auditEngine.clearAllRecords()
        executed.add("VAULT_AND_AUDIT_WIPED")

        clearTemporaryDecryptedFiles()
        clearClipboardSafely()
        cancelSensitiveNotifications()
        cancelUsbGraceNotification()
        riskEngine?.clearWindow()
        try {
            preferences.consumePendingDirectBootEvent()
            preferences.clearFallbackUsbWipe()
        } catch (_: Exception) {
        }
        executed.add("DMS_RUNTIME_CLEARED")

        cryptoEngine.setActiveMasterKeyEpoch(1)
        cryptoEngine.ensureMasterKey()
        cryptoEngine.ensureAuditKey()
        val freshFingerprint = cryptoEngine.generateKeyFingerprint()
        if (openCleanEmptySession) {
            cryptoEngine.startAuthenticatedSession()
        }

        val now = System.currentTimeMillis()
        preferences.updatePolicy { cfg ->
            cfg.copy(
                isVaultLocked = !openCleanEmptySession,
                requireFreshAuth = !openCleanEmptySession,
                failedAuthCount = 0,
                pinLockoutUntilMillis = 0L,
                masterKeyEpoch = 1,
                masterKeyFingerprint = freshFingerprint,
                airplaneStartedAtMillis = 0L,
                lastAuthTimestamp = now,
                lastActivityTimestamp = now,
                lastBackupTimestamp = 0L,
                lastBackupSha256 = "",
                lastBackupFileCount = 0,
                recoveryKeyFingerprint = "",
                lastRestoreTestTimestamp = 0L,
                lastBackupVerifiedTimestamp = 0L,
                lastBackupVerifiedFileCount = 0,
                lastBackupVerifiedFormatVersion = 0,
                lastBackupHealthPassed = false,
                usbWipePendingDeadlineMillis = 0L,
                usbWipePendingReason = "",
                preEraseWarningSentForAuthTimestamp = 0L,
                currentRiskLevel = RiskLevel.LOW,
                lastAttentionReason = ""
            )
        }
        executed.add("DMS_STATE_RESET")

        return ProtectionExecutionReport(executed)
    }

    suspend fun executeUsbConnectWipe(
        target: UsbWipeTarget,
        reason: String,
        riskEngine: RiskAssessmentEngine? = null,
        openCleanEmptySession: Boolean = false
    ): UsbWipeExecutionResult {
        cancelUsbGraceNotification()

        if (target == UsbWipeTarget.FULL_DEVICE_RESET) {
            val authorized = isDeviceAdminActive() || isDeviceOwner()
            if (authorized) {
                try {
                    preferences.clearFallbackUsbWipe()
                    preferences.updatePolicy { cfg ->
                        cfg.copy(
                            usbWipePendingDeadlineMillis = 0L,
                            usbWipePendingReason = ""
                        )
                    }
                    invokeDevicePolicyWipe(0)
                    return UsbWipeExecutionResult.DeviceResetDispatched(
                        detail = "DevicePolicyManager factory reset dispatched ($reason)"
                    )
                } catch (_: SecurityException) {

                } catch (_: Exception) {

                }
            }

            executeStealthDuressWipeAndReset(
                riskEngine = riskEngine,
                openCleanEmptySession = openCleanEmptySession
            )
            return UsbWipeExecutionResult.VaultWiped(
                fallbackFromDeviceReset = true,
                detail = "Full Device Reset unavailable or blocked; zero-trace App Vault wipe executed ($reason)"
            )
        }

        executeStealthDuressWipeAndReset(
            riskEngine = riskEngine,
            openCleanEmptySession = openCleanEmptySession
        )
        return UsbWipeExecutionResult.VaultWiped(
            fallbackFromDeviceReset = false,
            detail = "Zero-trace App Vault wipe executed ($reason)"
        )
    }

    suspend fun executeAuthorizedDeviceWipe(explicitConfirmationToken: String): DeviceWipeResult {
        if (explicitConfirmationToken != "CONFIRM_FACTORY_RESET") {
            return DeviceWipeResult.NotAuthorized("Explicit confirmation token missing.")
        }
        if (!isDeviceAdminActive() && !isDeviceOwner()) {
            return DeviceWipeResult.NotAuthorized(
                "Standard Android apps cannot wipe a device. Device Admin or Device Owner provisioning is required."
            )
        }
        auditEngine.recordEvent(
            eventCode = "DEVICE_WIPE_DISPATCH",
            riskLevel = RiskLevel.HIGH,
            actionTaken = "DPM_WIPE_DATA",
            detail = "User-confirmed authorized factory reset requested via DevicePolicyManager."
        )
        return try {
            invokeDevicePolicyWipe(0)
            DeviceWipeResult.Dispatched
        } catch (e: SecurityException) {
            DeviceWipeResult.NotAuthorized("OS denied wipeData(): ${e.message ?: "requires Device Owner/Admin privilege"}")
        } catch (e: Exception) {
            DeviceWipeResult.Failed(e.message ?: "Factory reset invocation failed")
        }
    }

    fun clearTemporaryDecryptedFiles() {
        val random = SecureRandom()
        listOf("dms_temp", "dms_camera_capture", "dms_ram_pdf").forEach { dirName ->
            val tempDir = File(context.cacheDir, dirName)
            if (tempDir.exists()) {
                tempDir.listFiles()?.forEach { overwriteAndDelete(it, random) }
                tempDir.deleteRecursively()
            }
        }
    }

    fun clearClipboardSafely() {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                clipboard.clearPrimaryClip()
            } else {
                clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        } catch (_: Exception) {

        }
    }

    fun cancelSensitiveNotifications() {
        try {
            NotificationManagerCompat.from(context).cancel(ALERT_NOTIFICATION_ID)
            NotificationManagerCompat.from(context).cancel(PRE_ERASE_WARNING_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    fun cancelUsbGraceNotification() {
        try {
            NotificationManagerCompat.from(context).cancel(USB_WIPE_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    fun cancelPreEraseWarningNotification() {
        try {
            NotificationManagerCompat.from(context).cancel(PRE_ERASE_WARNING_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    fun postPreEraseWarningNotification(remainingMs: Long, hideSensitivePreviews: Boolean) {
        ensureNotificationChannels()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            PRE_ERASE_WARNING_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val totalMinutes = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
        val countdownLabel = when {
            totalMinutes >= 1_440L -> "${totalMinutes / 1_440L}d ${(totalMinutes % 1_440L) / 60L}h"
            totalMinutes >= 60L -> "${totalMinutes / 60L}h ${totalMinutes % 60L}m"
            else -> "${totalMinutes}m"
        }
        val title = if (hideSensitivePreviews) {
            "DMS Check-In Reminder"
        } else {
            "Auto-Erase in $countdownLabel"
        }
        val body = if (hideSensitivePreviews) {
            "Open DMS and unlock to refresh your offline check-in timer."
        } else {
            "Unlock DMS or check in before time runs out to keep your local vault."
        }
        val visibility = if (hideSensitivePreviews) {
            NotificationCompat.VISIBILITY_SECRET
        } else {
            NotificationCompat.VISIBILITY_PRIVATE
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(visibility)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(PRE_ERASE_WARNING_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    fun postUsbGraceCountdownNotification(remainingSeconds: Int, target: UsbWipeTarget) {
        ensureNotificationChannels()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            USB_WIPE_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val secs = remainingSeconds.coerceAtLeast(1)
        val targetLabel = if (target == UsbWipeTarget.FULL_DEVICE_RESET) "Device Reset" else "Vault Wipe"
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("USB $targetLabel in ${secs}s")
            .setContentText("Open DMS and unlock with your primary PIN or biometrics to cancel.")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(USB_WIPE_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    fun postLocalSecurityAlert(title: String, body: String) {
        ensureNotificationChannels()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ALERT_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun overwriteAndDelete(file: File, random: SecureRandom) {
        try {
            if (file.isFile && file.length() > 0L) {
                val overwriteLen = file.length().coerceAtMost(256 * 1024L).toInt()
                val noise = ByteArray(overwriteLen).also { random.nextBytes(it) }
                file.outputStream().use { it.write(noise) }
            }
        } catch (_: Exception) {
        } finally {
            file.delete()
        }
    }
}
