package io.github.c2k27.dms.core.storage

enum class ProtectionStatus(val code: String) {
    ARMED("ARMED"),
    LOCKED("LOCKED"),
    ATTENTION("ATTENTION")
}

enum class RiskLevel(val code: String) {
    LOW("LOW"),
    ELEVATED("ELEVATED"),
    HIGH("HIGH")
}

enum class ProtectiveResponse(val code: String, val label: String) {
    LOCK_VAULT("LOCK_VAULT", "Lock DMS vault"),
    INVALIDATE_SESSIONS("INVALIDATE_SESSIONS", "Invalidate active sessions"),
    REQUIRE_FRESH_AUTH("REQUIRE_FRESH_AUTH", "Require fresh authentication"),
    HIDE_SENSITIVE_INFO("HIDE_SENSITIVE_INFO", "Hide sensitive previews & notifications"),
    CLEAR_CLIPBOARD_AND_TEMP("CLEAR_CLIPBOARD_AND_TEMP", "Clear clipboard & temporary cache"),
    GENERATE_LOCAL_ALERT("GENERATE_LOCAL_ALERT", "Generate local security alert"),
    LOG_EVENT("LOG_EVENT", "Log encrypted audit event"),
    LOCK_DEVICE_SCREEN("LOCK_DEVICE_SCREEN", "Lock device screen (Device Admin)")
}

enum class BackupReminderSchedule(val label: String, val intervalDays: Long) {
    WEEKLY("Weekly", 7L),
    MONTHLY("Monthly", 30L),
    QUARTERLY("Quarterly", 90L),
    YEARLY("Yearly", 365L),
    CUSTOM("Custom", 14L)
}

enum class TimerExpirationResponse(val label: String) {
    LOCK_AND_INVALIDATE("Lock Vault & Invalidate Sessions"),
    CRYPTOGRAPHIC_VAULT_ERASURE("Cryptographic Vault Erasure (Destroy Keys)")
}

enum class VaultSessionMode {
    LOCKED,
    PRIMARY_UNLOCKED,
    DECOY_VAULT,
    POST_SILENT_WIPE
}

enum class BackupHealthStatus(val badgeLabel: String) {
    HEALTHY("HEALTHY"),
    UNTESTED("UNTESTED"),
    NEEDS_BACKUP("NO BACKUP"),
    FAILED("CHECK FAILED")
}

enum class DuressActionMode(
    val code: String,
    val label: String,
    val shortBadge: String,
    val summary: String
) {
    DECOY_EMPTY_VAULT(
        code = "DECOY_EMPTY_VAULT",
        label = "Decoy Vault (Safe & Reversible)",
        shortBadge = "DECOY VAULT",
        summary = "Opens a separate decoy vault that you can stock with realistic everyday notes or files. Your real files, keys, timers, and logs stay untouched until you unlock with your primary PIN."
    ),
    SILENT_CRYPTOGRAPHIC_ERASE(
        code = "SILENT_CRYPTOGRAPHIC_ERASE",
        label = "Silent Wipe (Permanent & Zero-Trace)",
        shortBadge = "SILENT WIPE",
        summary = "Immediately destroys local keys, vault files, and activity logs, resets timers, keeps your primary PIN, and opens a clean empty vault with zero warnings."
    )
}

enum class UsbWipeTarget(
    val code: String,
    val label: String,
    val shortBadge: String,
    val summary: String
) {
    APP_VAULT_ONLY(
        code = "APP_VAULT_ONLY",
        label = "App Vault Only (Zero-Trace)",
        shortBadge = "VAULT ONLY",
        summary = "Destroys all local vault keys, encrypted files, and activity logs, resets DMS timers, and keeps your primary PIN."
    ),
    FULL_DEVICE_RESET(
        code = "FULL_DEVICE_RESET",
        label = "Full Device Reset (Device Admin)",
        shortBadge = "DEVICE RESET",
        summary = "Requests an Android factory reset via Device Admin / policy. If Device Admin is missing or blocked by your phone maker, DMS falls back immediately to a zero-trace App Vault wipe."
    )
}

enum class VaultCategoryFilter(val label: String) {
    ALL("ALL"),
    PHOTOS("PHOTOS"),
    NOTES("NOTES"),
    DOCS("DOCS"),
    VIDEO("VIDEO");

    fun matches(mimeType: String): Boolean {
        val m = mimeType.lowercase()
        return when (this) {
            ALL -> true
            PHOTOS -> m.startsWith("image/")
            NOTES -> m.startsWith("text/")
            VIDEO -> m.startsWith("video/")
            DOCS -> m.contains("pdf") ||
                m.contains("document") ||
                m.contains("msword") ||
                m.contains("spreadsheet") ||
                m.contains("presentation") ||
                m == "application/octet-stream"
        }
    }
}

object PinLockoutPolicy {
    fun computeLockoutDurationMs(failedAttempts: Int): Long = when {
        failedAttempts >= 10 -> 600_000L
        failedAttempts >= 8 -> 120_000L
        failedAttempts >= 5 -> 30_000L
        else -> 0L
    }

    fun remainingLockoutMs(lockoutUntilMillis: Long, nowMillis: Long): Long {
        if (lockoutUntilMillis <= 0L) return 0L
        return (lockoutUntilMillis - nowMillis).coerceAtLeast(0L)
    }
}

data class DmsPolicyConfig(

    val isVaultLocked: Boolean = true,
    val requireFreshAuth: Boolean = true,
    val hideSensitivePreviews: Boolean = true,
    val monitoringServiceEnabled: Boolean = true,
    val flagSecureEnabled: Boolean = true,
    val hideInAppSwitcherEnabled: Boolean = true,
    val blockScreenshotsEnabled: Boolean = true,
    val biometricEnabled: Boolean = true,
    val pinConfigured: Boolean = false,
    val pinSaltBase64: String = "",
    val pinHashBase64: String = "",
    val duressPinConfigured: Boolean = false,
    val duressPinSaltBase64: String = "",
    val duressPinHashBase64: String = "",
    val duressActionMode: DuressActionMode = DuressActionMode.DECOY_EMPTY_VAULT,
    val duressLogoTapGestureEnabled: Boolean = false,
    val duressShakeGestureEnabled: Boolean = false,
    val failedAuthCount: Int = 0,
    val pinLockoutUntilMillis: Long = 0L,
    val masterKeyFingerprint: String = "",
    val masterKeyEpoch: Int = 1,

    val airplaneProtectionEnabled: Boolean = true,
    val airplaneThresholdMinutes: Long = 15L,
    val airplaneStartedAtMillis: Long = 0L,
    val airplaneResponses: Set<ProtectiveResponse> = setOf(
        ProtectiveResponse.LOCK_VAULT,
        ProtectiveResponse.INVALIDATE_SESSIONS,
        ProtectiveResponse.REQUIRE_FRESH_AUTH,
        ProtectiveResponse.HIDE_SENSITIVE_INFO,
        ProtectiveResponse.GENERATE_LOCAL_ALERT,
        ProtectiveResponse.LOG_EVENT
    ),

    val usbProtectionEnabled: Boolean = true,
    val ignoreChargingOnly: Boolean = true,
    val alertOnUsbDataConnection: Boolean = true,
    val lockOnUsbDataConnection: Boolean = true,
    val alertOnAdbEnabledChange: Boolean = true,
    val badUsbGuardEnabled: Boolean = true,
    val badUsbAutoLockEnabled: Boolean = true,
    val trustedUsbDeviceIds: Set<String> = emptySet(),

    val usbConnectWipeEnabled: Boolean = false,
    val usbWipeTarget: UsbWipeTarget = UsbWipeTarget.APP_VAULT_ONLY,
    val usbWipeGraceDelaySeconds: Int = 10,
    val usbWipeTrustedPortFilterEnabled: Boolean = true,
    val usbWipePendingDeadlineMillis: Long = 0L,
    val usbWipePendingReason: String = "",

    val lastAuthTimestamp: Long = System.currentTimeMillis(),
    val lastActivityTimestamp: Long = System.currentTimeMillis(),
    val inactivityLockEnabled: Boolean = true,
    val inactivityLockMinutes: Long = 15L,
    val inactivityEraseEnabled: Boolean = false,
    val inactivityEraseMinutes: Long = 43_200L,
    val preEraseWarningEnabled: Boolean = true,
    val preEraseWarningLeadMinutes: Long = 1_440L,
    val preEraseWarningSentForAuthTimestamp: Long = 0L,

    val panicTapLockVault: Boolean = true,
    val panicTapClearClipboard: Boolean = true,
    val panicTapClearTempData: Boolean = true,
    val panicTapHidePreviews: Boolean = true,
    val panicTapLockDeviceScreen: Boolean = false,

    val backupReminderSchedule: BackupReminderSchedule = BackupReminderSchedule.MONTHLY,
    val customBackupReminderDays: Long = 14L,
    val lastBackupTimestamp: Long = 0L,
    val lastBackupSha256: String = "",
    val lastBackupFileCount: Int = 0,
    val recoveryKeyFingerprint: String = "",
    val lastRestoreTestTimestamp: Long = 0L,
    val lastBackupVerifiedTimestamp: Long = 0L,
    val lastBackupVerifiedFileCount: Int = 0,
    val lastBackupVerifiedFormatVersion: Int = 0,
    val lastBackupHealthPassed: Boolean = false,

    val currentRiskLevel: RiskLevel = RiskLevel.LOW,
    val lastAttentionReason: String = "",
    val quickSetupDismissed: Boolean = false
) {
    val lastAnyBackupTestTimestamp: Long
        get() = maxOf(lastBackupVerifiedTimestamp, lastRestoreTestTimestamp)

    val isBackupRecent: Boolean
        get() {
            if (lastBackupTimestamp <= 0L) return false
            val days = if (backupReminderSchedule == BackupReminderSchedule.CUSTOM) {
                customBackupReminderDays.coerceAtLeast(1L)
            } else {
                backupReminderSchedule.intervalDays
            }
            val maxAgeMs = days * 24L * 60L * 60L * 1000L
            return (System.currentTimeMillis() - lastBackupTimestamp) <= maxAgeMs
        }

    val backupHealthStatus: BackupHealthStatus
        get() = when {
            lastBackupVerifiedTimestamp > 0L && !lastBackupHealthPassed -> BackupHealthStatus.FAILED
            lastBackupTimestamp <= 0L && lastAnyBackupTestTimestamp <= 0L -> BackupHealthStatus.NEEDS_BACKUP
            lastAnyBackupTestTimestamp <= 0L -> BackupHealthStatus.UNTESTED
            lastBackupTimestamp > 0L && lastAnyBackupTestTimestamp < lastBackupTimestamp -> BackupHealthStatus.UNTESTED
            else -> BackupHealthStatus.HEALTHY
        }

    val effectivePreEraseWarningLeadMs: Long
        get() {
            val eraseMs = inactivityEraseMinutes.coerceAtLeast(5L) * 60_000L
            val configuredLeadMs = preEraseWarningLeadMinutes.coerceAtLeast(1L) * 60_000L
            return minOf(configuredLeadMs, eraseMs / 2L).coerceAtLeast(60_000L)
        }

    val effectiveProtectionStatus: ProtectionStatus
        get() = when {
            currentRiskLevel == RiskLevel.HIGH || lastAttentionReason.isNotBlank() -> ProtectionStatus.ATTENTION
            isVaultLocked -> ProtectionStatus.LOCKED
            else -> ProtectionStatus.ARMED
        }
}
