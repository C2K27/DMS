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

enum class DuressActionMode(val code: String, val label: String) {
    DECOY_EMPTY_VAULT("DECOY_EMPTY_VAULT", "Open Decoy Empty Vault (Default)"),
    SILENT_CRYPTOGRAPHIC_ERASE("SILENT_CRYPTOGRAPHIC_ERASE", "Silent Cryptographic Vault Erasure")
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
        failedAttempts >= 10 -> 600_000L // 10 minutes
        failedAttempts >= 8 -> 120_000L  // 2 minutes
        failedAttempts >= 5 -> 30_000L   // 30 seconds
        else -> 0L
    }

    fun remainingLockoutMs(lockoutUntilMillis: Long, nowMillis: Long): Long {
        if (lockoutUntilMillis <= 0L) return 0L
        return (lockoutUntilMillis - nowMillis).coerceAtLeast(0L)
    }
}

data class DmsPolicyConfig(
    // Protection state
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

    // Airplane Mode Protection (never triggers full-device wipe alone)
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

    // USB Connection & BadUSB / Rubber Ducky HID Protection
    val usbProtectionEnabled: Boolean = true,
    val ignoreChargingOnly: Boolean = true,
    val alertOnUsbDataConnection: Boolean = true,
    val lockOnUsbDataConnection: Boolean = true,
    val alertOnAdbEnabledChange: Boolean = true,
    val badUsbGuardEnabled: Boolean = true,
    val badUsbAutoLockEnabled: Boolean = true,
    val trustedUsbDeviceIds: Set<String> = emptySet(),

    // Protection Timers (anchored to lastAuthTimestamp)
    val lastAuthTimestamp: Long = System.currentTimeMillis(),
    val lastActivityTimestamp: Long = System.currentTimeMillis(),
    val inactivityLockEnabled: Boolean = true,
    val inactivityLockMinutes: Long = 15L,
    val inactivityEraseEnabled: Boolean = false,
    val inactivityEraseMinutes: Long = 43_200L, // 30 days default when enabled

    // Panic Button Customization (Tap = Level 1 reversible)
    val panicTapLockVault: Boolean = true,
    val panicTapClearClipboard: Boolean = true,
    val panicTapClearTempData: Boolean = true,
    val panicTapHidePreviews: Boolean = true,
    val panicTapLockDeviceScreen: Boolean = false,

    // Backup & Recovery tracking
    val backupReminderSchedule: BackupReminderSchedule = BackupReminderSchedule.MONTHLY,
    val customBackupReminderDays: Long = 14L,
    val lastBackupTimestamp: Long = 0L,
    val lastBackupSha256: String = "",
    val lastBackupFileCount: Int = 0,
    val recoveryKeyFingerprint: String = "",
    val lastRestoreTestTimestamp: Long = 0L,

    // Current runtime risk summary
    val currentRiskLevel: RiskLevel = RiskLevel.LOW,
    val lastAttentionReason: String = "",
    val quickSetupDismissed: Boolean = false
) {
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

    val effectiveProtectionStatus: ProtectionStatus
        get() = when {
            currentRiskLevel == RiskLevel.HIGH || lastAttentionReason.isNotBlank() -> ProtectionStatus.ATTENTION
            isVaultLocked -> ProtectionStatus.LOCKED
            else -> ProtectionStatus.ARMED
        }
}
