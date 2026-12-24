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

/**
 * Protection Engine (core.protection):
 * - Level 1 (Automatic / Standard Android): Lock vault, zero session RAM keys, clear temp files,
 *   clear clipboard, hide previews/notifications, require fresh auth, optional lockNow().
 * - Level 2A (Vault Cryptographic Erasure): Destroy AndroidKeyStore master key + overwrite &
 *   delete vault files + clear metadata.
 * - Level 2B (Full-Device Factory Reset): Strictly separated; DevicePolicyManager.wipeData()
 *   ONLY when Device Admin/Owner is explicitly provisioned and confirmed.
 */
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

    /**
     * Level 1: Reversible Automatic / Panic Protection (Standard Android)
     */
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

    /**
     * Level 2A: Irreversible Cryptographic Vault Erasure (Standard Android).
     * Destroys AndroidKeyStore master key so all per-file wrapped keys become permanently
     * unrecoverable, overwrites and deletes encrypted vault blobs on disk, and clears metadata.
     */
    suspend fun executeVaultCryptographicErasure(reason: String): ProtectionExecutionReport {
        val executed = mutableListOf<String>()

        // 1. Destroy AndroidKeyStore master key immediately
        cryptoEngine.destroyMasterKey()
        executed.add("MASTER_KEY_DESTROYED")

        // 2. Overwrite and remove all encrypted vault files on local app storage
        val vaultDir = File(context.filesDir, "dms_vault")
        if (vaultDir.exists()) {
            val random = SecureRandom()
            vaultDir.listFiles()?.forEach { file ->
                overwriteAndDelete(file, random)
            }
            vaultDir.deleteRecursively()
        }
        executed.add("CIPHERTEXT_PURGED")

        // 3. Remove Room vault file metadata & wrapped key blobs
        vaultFileDao.deleteAll()
        executed.add("METADATA_WIPED")

        // 4. Clear temporary cache, clipboard, notifications, and reset lock state
        clearTemporaryDecryptedFiles()
        clearClipboardSafely()
        cancelSensitiveNotifications()
        executed.add("TEMP_AND_CLIPBOARD_PURGED")

        // 5. Re-provision a fresh empty master key on the next epoch for future vault use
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

    /**
     * Stealth Duress Cryptographic Erasure & Dead Man's Switch State Reset:
     * - Destroys ALL AndroidKeyStore master keys across epochs and the audit log key.
     * - Overwrites and deletes every encrypted local vault blob and clears Room vault + audit tables.
     * - Clears temporary caches, clipboard, notifications, pending direct-boot markers, and risk window.
     * - Resets Dead Man's Switch timers, backup metadata, and attention/risk state to clean baseline
     *   while preserving the user's primary PIN and app preferences.
     * - Starts a clean, unremarkable empty vault session with zero audit trace or red warning banners.
     */
    suspend fun executeStealthDuressWipeAndReset(
        riskEngine: RiskAssessmentEngine? = null,
        openCleanEmptySession: Boolean = true
    ): ProtectionExecutionReport {
        val executed = mutableListOf<String>()

        // 1. Destroy all epoch-versioned AndroidKeyStore master keys, audit key, and volatile RAM session keys
        cryptoEngine.destroyMasterKey()
        cryptoEngine.destroyAuditKey()
        executed.add("ALL_KEYS_DESTROYED")

        // 2. Overwrite and remove all encrypted vault ciphertext blobs on private storage
        val vaultDir = File(context.filesDir, "dms_vault")
        if (vaultDir.exists()) {
            val random = SecureRandom()
            vaultDir.listFiles()?.forEach { file ->
                overwriteAndDelete(file, random)
            }
            vaultDir.deleteRecursively()
        }
        executed.add("CIPHERTEXT_PURGED")

        // 3. Wipe Room vault records and encrypted audit trail completely (no wipe record logged)
        vaultFileDao.deleteAll()
        auditEngine.clearAllRecords()
        executed.add("VAULT_AND_AUDIT_WIPED")

        // 4. Scrub temp files, clipboard, notifications, direct-boot queue, and risk signal window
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

        // 5. Re-provision a fresh clean epoch-1 master key and audit key
        cryptoEngine.setActiveMasterKeyEpoch(1)
        cryptoEngine.ensureMasterKey()
        cryptoEngine.ensureAuditKey()
        val freshFingerprint = cryptoEngine.generateKeyFingerprint()
        if (openCleanEmptySession) {
            cryptoEngine.startAuthenticatedSession()
        }

        // 6. Reset Dead Man's Switch state cleanly while preserving primary PIN & privacy preferences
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
                currentRiskLevel = RiskLevel.LOW,
                lastAttentionReason = ""
            )
        }
        executed.add("DMS_STATE_RESET")

        return ProtectionExecutionReport(executed)
    }

    /**
     * Executes the opt-in USB-Connect Wipe rule according to the selected Wipe Target:
     * - APP_VAULT_ONLY: runs zero-trace cryptographic vault, key, and audit wipe.
     * - FULL_DEVICE_RESET: attempts Android DevicePolicyManager.wipeData(0). If Device Admin
     *   is inactive or blocked by OEM/MDM policy (SecurityException / runtime failure), falls back
     *   immediately to zero-trace App Vault wipe so local secrets are never left exposed.
     */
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
                    // OEM / Android policy blocked wipeData(): fall back immediately to zero-trace App Vault wipe
                } catch (_: Exception) {
                    // Unexpected DPM failure: fall back immediately to zero-trace App Vault wipe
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

    /**
     * Level 2B: Full-Device Factory Reset (Strictly separated; requires Device Owner or active
     * Device Admin privileges and explicit user confirmation).
     */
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
            // Best-effort clipboard scrub
        }
    }

    fun cancelSensitiveNotifications() {
        try {
            NotificationManagerCompat.from(context).cancel(ALERT_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    fun cancelUsbGraceNotification() {
        try {
            NotificationManagerCompat.from(context).cancel(USB_WIPE_NOTIFICATION_ID)
        } catch (_: Exception) {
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
