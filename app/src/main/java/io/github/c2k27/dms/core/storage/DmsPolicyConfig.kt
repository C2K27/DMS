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

data class DmsPolicyConfig(
    // Protection state
    val isVaultLocked: Boolean = true,
    val requireFreshAuth: Boolean = true,
    val hideSensitivePreviews: Boolean = true,
    val monitoringServiceEnabled: Boolean = true,
    val flagSecureEnabled: Boolean = true,
    val biometricEnabled: Boolean = true,
    val pinConfigured: Boolean = false,
    val pinSaltBase64: String = "",
    val pinHashBase64: String = "",
    val failedAuthCount: Int = 0,
    val masterKeyFingerprint: String = "",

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

    // USB Connection Protection
    val usbProtectionEnabled: Boolean = true,
    val ignoreChargingOnly: Boolean = true,
    val alertOnUsbDataConnection: Boolean = true,
    val lockOnUsbDataConnection: Boolean = true,
    val alertOnAdbEnabledChange: Boolean = true,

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
    val lastAttentionReason: String = ""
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
