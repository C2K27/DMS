package io.github.c2k27.dms.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.c2k27.dms.core.protection.DirectBootUsbWipeSnapshot
import io.github.c2k27.dms.core.protection.PendingFallbackUsbWipe
import io.github.c2k27.dms.core.protection.UsbWipePolicyEvaluator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dmsDataStore: DataStore<Preferences> by preferencesDataStore(name = "dms_policy_store")

class DmsPreferencesRepository(private val context: Context) {

    private object Keys {
        val IS_VAULT_LOCKED = booleanPreferencesKey("is_vault_locked")
        val REQUIRE_FRESH_AUTH = booleanPreferencesKey("require_fresh_auth")
        val HIDE_SENSITIVE_PREVIEWS = booleanPreferencesKey("hide_sensitive_previews")
        val MONITORING_SERVICE_ENABLED = booleanPreferencesKey("monitoring_service_enabled")
        val FLAG_SECURE_ENABLED = booleanPreferencesKey("flag_secure_enabled")
        val HIDE_IN_APP_SWITCHER = booleanPreferencesKey("hide_in_app_switcher")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PIN_CONFIGURED = booleanPreferencesKey("pin_configured")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val DURESS_PIN_CONFIGURED = booleanPreferencesKey("duress_pin_configured")
        val DURESS_PIN_SALT = stringPreferencesKey("duress_pin_salt")
        val DURESS_PIN_HASH = stringPreferencesKey("duress_pin_hash")
        val DURESS_ACTION_MODE = stringPreferencesKey("duress_action_mode")
        val DURESS_LOGO_TAP_GESTURE_ENABLED = booleanPreferencesKey("duress_logo_tap_gesture_enabled")
        val DURESS_SHAKE_GESTURE_ENABLED = booleanPreferencesKey("duress_shake_gesture_enabled")
        val FAILED_AUTH_COUNT = intPreferencesKey("failed_auth_count")
        val PIN_LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until")
        val MASTER_KEY_FINGERPRINT = stringPreferencesKey("master_key_fingerprint")
        val MASTER_KEY_EPOCH = intPreferencesKey("master_key_epoch")

        val AIRPLANE_ENABLED = booleanPreferencesKey("airplane_enabled")
        val AIRPLANE_THRESHOLD_MIN = longPreferencesKey("airplane_threshold_min")
        val AIRPLANE_STARTED_AT = longPreferencesKey("airplane_started_at")
        val AIRPLANE_RESPONSES = stringSetPreferencesKey("airplane_responses")

        val USB_ENABLED = booleanPreferencesKey("usb_enabled")
        val IGNORE_CHARGING_ONLY = booleanPreferencesKey("ignore_charging_only")
        val ALERT_USB_DATA = booleanPreferencesKey("alert_usb_data")
        val LOCK_USB_DATA = booleanPreferencesKey("lock_usb_data")
        val ALERT_ADB_CHANGE = booleanPreferencesKey("alert_adb_change")
        val BADUSB_GUARD_ENABLED = booleanPreferencesKey("badusb_guard_enabled")
        val BADUSB_AUTO_LOCK_ENABLED = booleanPreferencesKey("badusb_auto_lock_enabled")
        val TRUSTED_USB_DEVICE_IDS = stringSetPreferencesKey("trusted_usb_device_ids")

        val USB_WIPE_ENABLED = booleanPreferencesKey("usb_wipe_enabled")
        val USB_WIPE_TARGET = stringPreferencesKey("usb_wipe_target")
        val USB_WIPE_GRACE_SECONDS = intPreferencesKey("usb_wipe_grace_seconds")
        val USB_WIPE_TRUSTED_PORT_FILTER = booleanPreferencesKey("usb_wipe_trusted_port_filter")
        val USB_WIPE_PENDING_DEADLINE = longPreferencesKey("usb_wipe_pending_deadline")
        val USB_WIPE_PENDING_REASON = stringPreferencesKey("usb_wipe_pending_reason")

        val LAST_AUTH_TS = longPreferencesKey("last_auth_ts")
        val LAST_ACTIVITY_TS = longPreferencesKey("last_activity_ts")
        val INACTIVITY_LOCK_ENABLED = booleanPreferencesKey("inactivity_lock_enabled")
        val INACTIVITY_LOCK_MIN = longPreferencesKey("inactivity_lock_min")
        val INACTIVITY_ERASE_ENABLED = booleanPreferencesKey("inactivity_erase_enabled")
        val INACTIVITY_ERASE_MIN = longPreferencesKey("inactivity_erase_min")
        val PRE_ERASE_WARNING_ENABLED = booleanPreferencesKey("pre_erase_warning_enabled")
        val PRE_ERASE_WARNING_LEAD_MIN = longPreferencesKey("pre_erase_warning_lead_min")
        val PRE_ERASE_WARNING_SENT_FOR_AUTH_TS = longPreferencesKey("pre_erase_warning_sent_for_auth_ts")

        val PANIC_LOCK_VAULT = booleanPreferencesKey("panic_lock_vault")
        val PANIC_CLEAR_CLIPBOARD = booleanPreferencesKey("panic_clear_clipboard")
        val PANIC_CLEAR_TEMP = booleanPreferencesKey("panic_clear_temp")
        val PANIC_HIDE_PREVIEWS = booleanPreferencesKey("panic_hide_previews")
        val PANIC_LOCK_SCREEN = booleanPreferencesKey("panic_lock_screen")

        val BACKUP_SCHEDULE = stringPreferencesKey("backup_schedule")
        val CUSTOM_BACKUP_DAYS = longPreferencesKey("custom_backup_days")
        val LAST_BACKUP_TS = longPreferencesKey("last_backup_ts")
        val LAST_BACKUP_SHA256 = stringPreferencesKey("last_backup_sha256")
        val LAST_BACKUP_COUNT = intPreferencesKey("last_backup_count")
        val RECOVERY_KEY_FINGERPRINT = stringPreferencesKey("recovery_key_fingerprint")
        val LAST_RESTORE_TEST_TS = longPreferencesKey("last_restore_test_ts")
        val LAST_BACKUP_VERIFIED_TS = longPreferencesKey("last_backup_verified_ts")
        val LAST_BACKUP_VERIFIED_COUNT = intPreferencesKey("last_backup_verified_count")
        val LAST_BACKUP_VERIFIED_FORMAT = intPreferencesKey("last_backup_verified_format")
        val LAST_BACKUP_HEALTH_PASSED = booleanPreferencesKey("last_backup_health_passed")

        val CURRENT_RISK_LEVEL = stringPreferencesKey("current_risk_level")
        val LAST_ATTENTION_REASON = stringPreferencesKey("last_attention_reason")
        val QUICK_SETUP_DISMISSED = booleanPreferencesKey("quick_setup_dismissed")
    }

    val policyFlow: Flow<DmsPolicyConfig> = context.dmsDataStore.data.map { prefs ->
        val defaultConfig = DmsPolicyConfig()
        val responses = prefs[Keys.AIRPLANE_RESPONSES]?.mapNotNull { code ->
            ProtectiveResponse.entries.firstOrNull { it.code == code }
        }?.toSet() ?: defaultConfig.airplaneResponses

        val backupSchedule = prefs[Keys.BACKUP_SCHEDULE]?.let { name ->
            BackupReminderSchedule.entries.firstOrNull { it.name == name }
        } ?: defaultConfig.backupReminderSchedule

        val riskLevel = prefs[Keys.CURRENT_RISK_LEVEL]?.let { code ->
            RiskLevel.entries.firstOrNull { it.code == code }
        } ?: RiskLevel.LOW

        val duressMode = prefs[Keys.DURESS_ACTION_MODE]?.let { code ->
            DuressActionMode.entries.firstOrNull { it.code == code }
        } ?: DuressActionMode.DECOY_EMPTY_VAULT

        val usbWipeTarget = prefs[Keys.USB_WIPE_TARGET]?.let { code ->
            UsbWipeTarget.entries.firstOrNull { it.code == code }
        } ?: UsbWipeTarget.APP_VAULT_ONLY

        val legacyFlagSecure = prefs[Keys.FLAG_SECURE_ENABLED] ?: defaultConfig.flagSecureEnabled
        val blockScreenshots = prefs[Keys.BLOCK_SCREENSHOTS] ?: legacyFlagSecure
        val hideInAppSwitcher = prefs[Keys.HIDE_IN_APP_SWITCHER] ?: legacyFlagSecure

        DmsPolicyConfig(
            isVaultLocked = prefs[Keys.IS_VAULT_LOCKED] ?: defaultConfig.isVaultLocked,
            requireFreshAuth = prefs[Keys.REQUIRE_FRESH_AUTH] ?: defaultConfig.requireFreshAuth,
            hideSensitivePreviews = prefs[Keys.HIDE_SENSITIVE_PREVIEWS] ?: defaultConfig.hideSensitivePreviews,
            monitoringServiceEnabled = prefs[Keys.MONITORING_SERVICE_ENABLED] ?: defaultConfig.monitoringServiceEnabled,
            flagSecureEnabled = blockScreenshots,
            hideInAppSwitcherEnabled = hideInAppSwitcher,
            blockScreenshotsEnabled = blockScreenshots,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: defaultConfig.biometricEnabled,
            pinConfigured = prefs[Keys.PIN_CONFIGURED] ?: false,
            pinSaltBase64 = prefs[Keys.PIN_SALT] ?: "",
            pinHashBase64 = prefs[Keys.PIN_HASH] ?: "",
            duressPinConfigured = prefs[Keys.DURESS_PIN_CONFIGURED] ?: false,
            duressPinSaltBase64 = prefs[Keys.DURESS_PIN_SALT] ?: "",
            duressPinHashBase64 = prefs[Keys.DURESS_PIN_HASH] ?: "",
            duressActionMode = duressMode,
            duressLogoTapGestureEnabled = prefs[Keys.DURESS_LOGO_TAP_GESTURE_ENABLED] ?: false,
            duressShakeGestureEnabled = prefs[Keys.DURESS_SHAKE_GESTURE_ENABLED] ?: false,
            failedAuthCount = prefs[Keys.FAILED_AUTH_COUNT] ?: 0,
            pinLockoutUntilMillis = prefs[Keys.PIN_LOCKOUT_UNTIL] ?: 0L,
            masterKeyFingerprint = prefs[Keys.MASTER_KEY_FINGERPRINT] ?: "",
            masterKeyEpoch = (prefs[Keys.MASTER_KEY_EPOCH] ?: 1).coerceAtLeast(1),
            airplaneProtectionEnabled = prefs[Keys.AIRPLANE_ENABLED] ?: defaultConfig.airplaneProtectionEnabled,
            airplaneThresholdMinutes = prefs[Keys.AIRPLANE_THRESHOLD_MIN] ?: defaultConfig.airplaneThresholdMinutes,
            airplaneStartedAtMillis = prefs[Keys.AIRPLANE_STARTED_AT] ?: 0L,
            airplaneResponses = responses,
            usbProtectionEnabled = prefs[Keys.USB_ENABLED] ?: defaultConfig.usbProtectionEnabled,
            ignoreChargingOnly = prefs[Keys.IGNORE_CHARGING_ONLY] ?: defaultConfig.ignoreChargingOnly,
            alertOnUsbDataConnection = prefs[Keys.ALERT_USB_DATA] ?: defaultConfig.alertOnUsbDataConnection,
            lockOnUsbDataConnection = prefs[Keys.LOCK_USB_DATA] ?: defaultConfig.lockOnUsbDataConnection,
            alertOnAdbEnabledChange = prefs[Keys.ALERT_ADB_CHANGE] ?: defaultConfig.alertOnAdbEnabledChange,
            badUsbGuardEnabled = prefs[Keys.BADUSB_GUARD_ENABLED] ?: defaultConfig.badUsbGuardEnabled,
            badUsbAutoLockEnabled = prefs[Keys.BADUSB_AUTO_LOCK_ENABLED] ?: defaultConfig.badUsbAutoLockEnabled,
            trustedUsbDeviceIds = prefs[Keys.TRUSTED_USB_DEVICE_IDS] ?: emptySet(),
            usbConnectWipeEnabled = prefs[Keys.USB_WIPE_ENABLED] ?: false,
            usbWipeTarget = usbWipeTarget,
            usbWipeGraceDelaySeconds = UsbWipePolicyEvaluator.clampGraceDelaySeconds(
                prefs[Keys.USB_WIPE_GRACE_SECONDS] ?: defaultConfig.usbWipeGraceDelaySeconds
            ),
            usbWipeTrustedPortFilterEnabled = prefs[Keys.USB_WIPE_TRUSTED_PORT_FILTER] ?: true,
            usbWipePendingDeadlineMillis = prefs[Keys.USB_WIPE_PENDING_DEADLINE] ?: 0L,
            usbWipePendingReason = prefs[Keys.USB_WIPE_PENDING_REASON] ?: "",
            lastAuthTimestamp = prefs[Keys.LAST_AUTH_TS] ?: System.currentTimeMillis(),
            lastActivityTimestamp = prefs[Keys.LAST_ACTIVITY_TS] ?: System.currentTimeMillis(),
            inactivityLockEnabled = prefs[Keys.INACTIVITY_LOCK_ENABLED] ?: defaultConfig.inactivityLockEnabled,
            inactivityLockMinutes = prefs[Keys.INACTIVITY_LOCK_MIN] ?: defaultConfig.inactivityLockMinutes,
            inactivityEraseEnabled = prefs[Keys.INACTIVITY_ERASE_ENABLED] ?: defaultConfig.inactivityEraseEnabled,
            inactivityEraseMinutes = prefs[Keys.INACTIVITY_ERASE_MIN] ?: defaultConfig.inactivityEraseMinutes,
            preEraseWarningEnabled = prefs[Keys.PRE_ERASE_WARNING_ENABLED] ?: defaultConfig.preEraseWarningEnabled,
            preEraseWarningLeadMinutes = (prefs[Keys.PRE_ERASE_WARNING_LEAD_MIN] ?: defaultConfig.preEraseWarningLeadMinutes).coerceAtLeast(1L),
            preEraseWarningSentForAuthTimestamp = prefs[Keys.PRE_ERASE_WARNING_SENT_FOR_AUTH_TS] ?: 0L,
            panicTapLockVault = prefs[Keys.PANIC_LOCK_VAULT] ?: defaultConfig.panicTapLockVault,
            panicTapClearClipboard = prefs[Keys.PANIC_CLEAR_CLIPBOARD] ?: defaultConfig.panicTapClearClipboard,
            panicTapClearTempData = prefs[Keys.PANIC_CLEAR_TEMP] ?: defaultConfig.panicTapClearTempData,
            panicTapHidePreviews = prefs[Keys.PANIC_HIDE_PREVIEWS] ?: defaultConfig.panicTapHidePreviews,
            panicTapLockDeviceScreen = prefs[Keys.PANIC_LOCK_SCREEN] ?: defaultConfig.panicTapLockDeviceScreen,
            backupReminderSchedule = backupSchedule,
            customBackupReminderDays = prefs[Keys.CUSTOM_BACKUP_DAYS] ?: defaultConfig.customBackupReminderDays,
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP_TS] ?: 0L,
            lastBackupSha256 = prefs[Keys.LAST_BACKUP_SHA256] ?: "",
            lastBackupFileCount = prefs[Keys.LAST_BACKUP_COUNT] ?: 0,
            recoveryKeyFingerprint = prefs[Keys.RECOVERY_KEY_FINGERPRINT] ?: "",
            lastRestoreTestTimestamp = prefs[Keys.LAST_RESTORE_TEST_TS] ?: 0L,
            lastBackupVerifiedTimestamp = prefs[Keys.LAST_BACKUP_VERIFIED_TS] ?: 0L,
            lastBackupVerifiedFileCount = prefs[Keys.LAST_BACKUP_VERIFIED_COUNT] ?: 0,
            lastBackupVerifiedFormatVersion = prefs[Keys.LAST_BACKUP_VERIFIED_FORMAT] ?: 0,
            lastBackupHealthPassed = prefs[Keys.LAST_BACKUP_HEALTH_PASSED] ?: false,
            currentRiskLevel = riskLevel,
            lastAttentionReason = prefs[Keys.LAST_ATTENTION_REASON] ?: "",
            quickSetupDismissed = prefs[Keys.QUICK_SETUP_DISMISSED] ?: false
        )
    }

    suspend fun getPolicySnapshot(): DmsPolicyConfig = policyFlow.first()

    suspend fun updatePolicy(transform: (DmsPolicyConfig) -> DmsPolicyConfig) {
        val current = getPolicySnapshot()
        val next = transform(current)
        context.dmsDataStore.edit { prefs ->
            prefs[Keys.IS_VAULT_LOCKED] = next.isVaultLocked
            prefs[Keys.REQUIRE_FRESH_AUTH] = next.requireFreshAuth
            prefs[Keys.HIDE_SENSITIVE_PREVIEWS] = next.hideSensitivePreviews
            prefs[Keys.MONITORING_SERVICE_ENABLED] = next.monitoringServiceEnabled
            prefs[Keys.FLAG_SECURE_ENABLED] = next.blockScreenshotsEnabled
            prefs[Keys.HIDE_IN_APP_SWITCHER] = next.hideInAppSwitcherEnabled
            prefs[Keys.BLOCK_SCREENSHOTS] = next.blockScreenshotsEnabled
            prefs[Keys.BIOMETRIC_ENABLED] = next.biometricEnabled
            prefs[Keys.PIN_CONFIGURED] = next.pinConfigured
            prefs[Keys.PIN_SALT] = next.pinSaltBase64
            prefs[Keys.PIN_HASH] = next.pinHashBase64
            prefs[Keys.DURESS_PIN_CONFIGURED] = next.duressPinConfigured
            prefs[Keys.DURESS_PIN_SALT] = next.duressPinSaltBase64
            prefs[Keys.DURESS_PIN_HASH] = next.duressPinHashBase64
            prefs[Keys.DURESS_ACTION_MODE] = next.duressActionMode.code
            prefs[Keys.DURESS_LOGO_TAP_GESTURE_ENABLED] = next.duressLogoTapGestureEnabled
            prefs[Keys.DURESS_SHAKE_GESTURE_ENABLED] = next.duressShakeGestureEnabled
            prefs[Keys.FAILED_AUTH_COUNT] = next.failedAuthCount
            prefs[Keys.PIN_LOCKOUT_UNTIL] = next.pinLockoutUntilMillis
            prefs[Keys.MASTER_KEY_FINGERPRINT] = next.masterKeyFingerprint
            prefs[Keys.MASTER_KEY_EPOCH] = next.masterKeyEpoch.coerceAtLeast(1)

            prefs[Keys.AIRPLANE_ENABLED] = next.airplaneProtectionEnabled
            prefs[Keys.AIRPLANE_THRESHOLD_MIN] = next.airplaneThresholdMinutes
            prefs[Keys.AIRPLANE_STARTED_AT] = next.airplaneStartedAtMillis
            prefs[Keys.AIRPLANE_RESPONSES] = next.airplaneResponses.map { it.code }.toSet()

            prefs[Keys.USB_ENABLED] = next.usbProtectionEnabled
            prefs[Keys.IGNORE_CHARGING_ONLY] = next.ignoreChargingOnly
            prefs[Keys.ALERT_USB_DATA] = next.alertOnUsbDataConnection
            prefs[Keys.LOCK_USB_DATA] = next.lockOnUsbDataConnection
            prefs[Keys.ALERT_ADB_CHANGE] = next.alertOnAdbEnabledChange
            prefs[Keys.BADUSB_GUARD_ENABLED] = next.badUsbGuardEnabled
            prefs[Keys.BADUSB_AUTO_LOCK_ENABLED] = next.badUsbAutoLockEnabled
            prefs[Keys.TRUSTED_USB_DEVICE_IDS] = next.trustedUsbDeviceIds

            prefs[Keys.USB_WIPE_ENABLED] = next.usbConnectWipeEnabled
            prefs[Keys.USB_WIPE_TARGET] = next.usbWipeTarget.code
            prefs[Keys.USB_WIPE_GRACE_SECONDS] = UsbWipePolicyEvaluator.clampGraceDelaySeconds(next.usbWipeGraceDelaySeconds)
            prefs[Keys.USB_WIPE_TRUSTED_PORT_FILTER] = next.usbWipeTrustedPortFilterEnabled
            prefs[Keys.USB_WIPE_PENDING_DEADLINE] = next.usbWipePendingDeadlineMillis
            prefs[Keys.USB_WIPE_PENDING_REASON] = next.usbWipePendingReason

            prefs[Keys.LAST_AUTH_TS] = next.lastAuthTimestamp
            prefs[Keys.LAST_ACTIVITY_TS] = next.lastActivityTimestamp
            prefs[Keys.INACTIVITY_LOCK_ENABLED] = next.inactivityLockEnabled
            prefs[Keys.INACTIVITY_LOCK_MIN] = next.inactivityLockMinutes
            prefs[Keys.INACTIVITY_ERASE_ENABLED] = next.inactivityEraseEnabled
            prefs[Keys.INACTIVITY_ERASE_MIN] = next.inactivityEraseMinutes
            prefs[Keys.PRE_ERASE_WARNING_ENABLED] = next.preEraseWarningEnabled
            prefs[Keys.PRE_ERASE_WARNING_LEAD_MIN] = next.preEraseWarningLeadMinutes.coerceAtLeast(1L)
            prefs[Keys.PRE_ERASE_WARNING_SENT_FOR_AUTH_TS] = next.preEraseWarningSentForAuthTimestamp

            prefs[Keys.PANIC_LOCK_VAULT] = next.panicTapLockVault
            prefs[Keys.PANIC_CLEAR_CLIPBOARD] = next.panicTapClearClipboard
            prefs[Keys.PANIC_CLEAR_TEMP] = next.panicTapClearTempData
            prefs[Keys.PANIC_HIDE_PREVIEWS] = next.panicTapHidePreviews
            prefs[Keys.PANIC_LOCK_SCREEN] = next.panicTapLockDeviceScreen

            prefs[Keys.BACKUP_SCHEDULE] = next.backupReminderSchedule.name
            prefs[Keys.CUSTOM_BACKUP_DAYS] = next.customBackupReminderDays
            prefs[Keys.LAST_BACKUP_TS] = next.lastBackupTimestamp
            prefs[Keys.LAST_BACKUP_SHA256] = next.lastBackupSha256
            prefs[Keys.LAST_BACKUP_COUNT] = next.lastBackupFileCount
            prefs[Keys.RECOVERY_KEY_FINGERPRINT] = next.recoveryKeyFingerprint
            prefs[Keys.LAST_RESTORE_TEST_TS] = next.lastRestoreTestTimestamp
            prefs[Keys.LAST_BACKUP_VERIFIED_TS] = next.lastBackupVerifiedTimestamp
            prefs[Keys.LAST_BACKUP_VERIFIED_COUNT] = next.lastBackupVerifiedFileCount
            prefs[Keys.LAST_BACKUP_VERIFIED_FORMAT] = next.lastBackupVerifiedFormatVersion
            prefs[Keys.LAST_BACKUP_HEALTH_PASSED] = next.lastBackupHealthPassed

            prefs[Keys.CURRENT_RISK_LEVEL] = next.currentRiskLevel.code
            prefs[Keys.LAST_ATTENTION_REASON] = next.lastAttentionReason
            prefs[Keys.QUICK_SETUP_DISMISSED] = next.quickSetupDismissed
        }
        syncDirectBootUsbWipeConfig(next)
    }

    private fun directBootPrefs() = context
        .createDeviceProtectedStorageContext()
        .getSharedPreferences("dms_direct_boot", Context.MODE_PRIVATE)

    fun syncDirectBootUsbWipeConfig(policy: DmsPolicyConfig) {
        try {
            directBootPrefs().edit()
                .putBoolean("usb_wipe_armed", policy.usbConnectWipeEnabled)
                .putString("usb_wipe_target", policy.usbWipeTarget.code)
                .putInt("usb_wipe_grace_sec", UsbWipePolicyEvaluator.clampGraceDelaySeconds(policy.usbWipeGraceDelaySeconds))
                .putBoolean("usb_wipe_trusted_filter", policy.usbWipeTrustedPortFilterEnabled)
                .apply()
            if (!policy.usbConnectWipeEnabled) {
                clearFallbackUsbWipe()
            }
        } catch (_: Exception) {
        }
    }

    fun getDirectBootUsbWipeConfig(): DirectBootUsbWipeSnapshot {
        val prefs = directBootPrefs()
        val targetCode = prefs.getString("usb_wipe_target", UsbWipeTarget.APP_VAULT_ONLY.code)
        val target = UsbWipeTarget.entries.firstOrNull { it.code == targetCode }
            ?: UsbWipeTarget.APP_VAULT_ONLY
        return DirectBootUsbWipeSnapshot(
            armed = prefs.getBoolean("usb_wipe_armed", false),
            target = target,
            graceDelaySeconds = UsbWipePolicyEvaluator.clampGraceDelaySeconds(
                prefs.getInt("usb_wipe_grace_sec", UsbWipePolicyEvaluator.DEFAULT_GRACE_DELAY_SECONDS)
            ),
            trustedPortFilterEnabled = prefs.getBoolean("usb_wipe_trusted_filter", true)
        )
    }

    fun enqueueFallbackUsbWipe(entry: PendingFallbackUsbWipe) {
        val prefs = directBootPrefs()
        val existingDeadline = prefs.getLong("fallback_usb_wipe_deadline", 0L)

        val effectiveDeadline = if (existingDeadline > 0L) {
            minOf(existingDeadline, entry.deadlineMillis)
        } else {
            entry.deadlineMillis
        }
        prefs.edit()
            .putBoolean("fallback_usb_wipe_pending", true)
            .putString("fallback_usb_wipe_event", entry.eventCode)
            .putString("fallback_usb_wipe_detail", entry.detail)
            .putLong("fallback_usb_wipe_ts", entry.triggerTimestampMillis)
            .putLong("fallback_usb_wipe_deadline", effectiveDeadline)
            .putString("fallback_usb_wipe_target", entry.target.code)
            .putBoolean("fallback_usb_wipe_direct_boot_or_blocked", entry.queuedDuringDirectBootOrBlocked)
            .apply()
    }

    fun peekFallbackUsbWipe(): PendingFallbackUsbWipe? {
        val prefs = directBootPrefs()
        if (!prefs.getBoolean("fallback_usb_wipe_pending", false)) return null
        val targetCode = prefs.getString("fallback_usb_wipe_target", UsbWipeTarget.APP_VAULT_ONLY.code)
        val target = UsbWipeTarget.entries.firstOrNull { it.code == targetCode }
            ?: UsbWipeTarget.APP_VAULT_ONLY
        return PendingFallbackUsbWipe(
            eventCode = prefs.getString("fallback_usb_wipe_event", "USB_DATA_CONNECTED") ?: "USB_DATA_CONNECTED",
            detail = prefs.getString("fallback_usb_wipe_detail", "Pending USB-Connect Wipe") ?: "Pending USB-Connect Wipe",
            triggerTimestampMillis = prefs.getLong("fallback_usb_wipe_ts", 0L),
            deadlineMillis = prefs.getLong("fallback_usb_wipe_deadline", 0L),
            target = target,
            queuedDuringDirectBootOrBlocked = prefs.getBoolean("fallback_usb_wipe_direct_boot_or_blocked", false)
        )
    }

    fun clearFallbackUsbWipe() {
        directBootPrefs().edit()
            .remove("fallback_usb_wipe_pending")
            .remove("fallback_usb_wipe_event")
            .remove("fallback_usb_wipe_detail")
            .remove("fallback_usb_wipe_ts")
            .remove("fallback_usb_wipe_deadline")
            .remove("fallback_usb_wipe_target")
            .remove("fallback_usb_wipe_direct_boot_or_blocked")
            .apply()
    }

    fun recordDirectBootEvent(eventCode: String, timestamp: Long = System.currentTimeMillis()) {
        val prefs = directBootPrefs()
        prefs.edit()
            .putString("pending_boot_event", eventCode)
            .putLong("pending_boot_ts", timestamp)
            .apply()
    }

    fun consumePendingDirectBootEvent(): Pair<String, Long>? {
        val prefs = directBootPrefs()
        val code = prefs.getString("pending_boot_event", null) ?: return null
        val ts = prefs.getLong("pending_boot_ts", 0L)
        prefs.edit().remove("pending_boot_event").remove("pending_boot_ts").apply()
        return code to ts
    }
}
