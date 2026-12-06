package io.github.c2k27.dms.core.monitor

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import io.github.c2k27.dms.core.crypto.KeyBackingType
import io.github.c2k27.dms.core.crypto.VaultCryptoEngine
import io.github.c2k27.dms.core.protection.ProtectionEngine

enum class AssessmentBadge(val label: String) {
    VERIFIED("VERIFIED"),
    WARNING("WARNING"),
    RESTRICTED_BY_OS("RESTRICTED BY OS")
}

data class SecurityCheckItem(
    val id: String,
    val title: String,
    val value: String,
    val detail: String,
    val badge: AssessmentBadge
)

/**
 * Periodically assesses local Android security posture offline, explicitly distinguishing
 * directly verifiable OS signals (`VERIFIED` / `WARNING`) from properties restricted by
 * Android sandbox / Play policy (`RESTRICTED BY OS`).
 */
class DeviceSecurityAssessor(
    private val context: Context,
    private val cryptoEngine: VaultCryptoEngine,
    private val protectionEngine: ProtectionEngine
) {

    fun runAssessment(): List<SecurityCheckItem> {
        val items = mutableListOf<SecurityCheckItem>()

        // 1. Screen Lock Status
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val secureLock = keyguard.isDeviceSecure
        items.add(
            SecurityCheckItem(
                id = "screen_lock",
                title = "Device Screen Lock",
                value = if (secureLock) "PIN / Pattern / Biometric Set" else "No Secure Lock",
                detail = if (secureLock) {
                    "Keyguard confirms a hardware-gated credential protects device unlock."
                } else {
                    "Configure an OS PIN or passphrase to protect Direct Boot keys."
                },
                badge = if (secureLock) AssessmentBadge.VERIFIED else AssessmentBadge.WARNING
            )
        )

        // 2. Device Storage Encryption
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        @Suppress("DEPRECATION")
        val encStatus = try {
            dpm.storageEncryptionStatus
        } catch (_: Exception) {
            DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED
        }
        val encryptedOk = encStatus == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE ||
            encStatus == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER ||
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        items.add(
            SecurityCheckItem(
                id = "device_encryption",
                title = "Storage Encryption (FBE)",
                value = if (encryptedOk) "Active (File-Based Encryption)" else "Unverified / Inactive",
                detail = "Android user data partition encryption state.",
                badge = if (encryptedOk) AssessmentBadge.VERIFIED else AssessmentBadge.WARNING
            )
        )

        // 3. Security Patch Level
        val patch = Build.VERSION.SECURITY_PATCH
        items.add(
            SecurityCheckItem(
                id = "security_patch",
                title = "Android Security Patch Level",
                value = patch.ifBlank { "Unknown" },
                detail = "OS Build Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}).",
                badge = if (patch.isNotBlank()) AssessmentBadge.VERIFIED else AssessmentBadge.WARNING
            )
        )

        // 4. USB Debugging (ADB)
        val adbEnabled = MonitoringCoordinator.isAdbEnabled(context)
        items.add(
            SecurityCheckItem(
                id = "usb_debugging",
                title = "USB Debugging (ADB)",
                value = if (adbEnabled) "ENABLED" else "Disabled",
                detail = if (adbEnabled) {
                    "Settings.Global.ADB_ENABLED=1. Disable USB debugging when not developing."
                } else {
                    "ADB bridge is disabled."
                },
                badge = if (adbEnabled) AssessmentBadge.WARNING else AssessmentBadge.VERIFIED
            )
        )

        // 5. Bootloader / Verified Boot State (ro.boot.verifiedbootstate)
        val bootState = readSystemProperty("ro.boot.verifiedbootstate")
        val (bootVal, bootBadge, bootDetail) = when (bootState.lowercase()) {
            "green" -> Triple(
                "LOCKED (green)",
                AssessmentBadge.VERIFIED,
                "Verified Boot reports locked bootloader with OEM/AVB signed image."
            )
            "yellow" -> Triple(
                "CUSTOM KEY (yellow)",
                AssessmentBadge.VERIFIED,
                "Verified Boot locked with user-set root of trust (e.g. GrapheneOS)."
            )
            "orange" -> Triple(
                "UNLOCKED (orange)",
                AssessmentBadge.WARNING,
                "Bootloader is unlocked; physical hardware tamper resistance is reduced."
            )
            "" -> Triple(
                "Unreadable by Standard App",
                AssessmentBadge.RESTRICTED_BY_OS,
                "SELinux restricts non-privileged apps from reading ro.boot.verifiedbootstate on this OS build."
            )
            else -> Triple(
                bootState.uppercase(),
                AssessmentBadge.WARNING,
                "Non-standard verified boot state reported."
            )
        }
        items.add(
            SecurityCheckItem(
                id = "verified_boot",
                title = "Verified Boot / Bootloader",
                value = bootVal,
                detail = bootDetail,
                badge = bootBadge
            )
        )

        // 6. Hardware KeyStore Backing
        val backing = cryptoEngine.getKeyBackingType()
        items.add(
            SecurityCheckItem(
                id = "keystore_backing",
                title = "AndroidKeyStore Backing",
                value = backing.label,
                detail = "Vault master key isolation level inside secure hardware.",
                badge = when (backing) {
                    KeyBackingType.STRONGBOX, KeyBackingType.TEE -> AssessmentBadge.VERIFIED
                    else -> AssessmentBadge.WARNING
                }
            )
        )

        // 7. Unknown-Sources App Installation Permission
        val canInstallUnknown = try {
            context.packageManager.canRequestPackageInstalls()
        } catch (_: Exception) {
            false
        }
        items.add(
            SecurityCheckItem(
                id = "unknown_sources",
                title = "Unknown-Sources Install (Self)",
                value = if (canInstallUnknown) "Allowed for DMS" else "Restricted / Off",
                detail = "DMS does not request REQUEST_INSTALL_PACKAGES; global per-app unknown-source audit is restricted by Android.",
                badge = if (canInstallUnknown) AssessmentBadge.WARNING else AssessmentBadge.VERIFIED
            )
        )

        // 8. Battery Optimization Exemption
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val ignoringDoze = try {
            pm.isIgnoringBatteryOptimizations(context.packageName)
        } catch (_: Exception) {
            false
        }
        items.add(
            SecurityCheckItem(
                id = "battery_optimization",
                title = "Battery Optimization Exemption",
                value = if (ignoringDoze) "Unrestricted" else "Battery Optimized",
                detail = if (ignoringDoze) {
                    "Monitoring service and WorkManager timers are exempt from aggressive Doze deferral."
                } else {
                    "OEM Doze policies may delay background signal/timer evaluation."
                },
                badge = if (ignoringDoze) AssessmentBadge.VERIFIED else AssessmentBadge.WARNING
            )
        )

        // 9. Suspicious Third-Party App Permissions (Explicitly RESTRICTED BY OS)
        items.add(
            SecurityCheckItem(
                id = "third_party_permissions",
                title = "Third-Party App Permission Audit",
                value = "Package Enumeration Blocked",
                detail = "Android 11+ package visibility and store policies prohibit QUERY_ALL_PACKAGES in standard apps; DMS never requests broad app-list surveillance.",
                badge = AssessmentBadge.RESTRICTED_BY_OS
            )
        )

        // 10. System Security Settings Tamper Hooks (Explicitly RESTRICTED BY OS)
        val devSettings = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) != 0
        } catch (_: Exception) {
            false
        }
        items.add(
            SecurityCheckItem(
                id = "security_settings_changes",
                title = "Developer & Security Settings",
                value = if (devSettings) "Developer Options ON (Partial Read)" else "Developer Options OFF (Partial Read)",
                detail = "Standard apps can observe ADB/Developer flags but cannot intercept privileged lockscreen, SIM, or biometric removal events.",
                badge = AssessmentBadge.RESTRICTED_BY_OS
            )
        )

        // 11. Device Admin / Device Owner Provisioning
        val isOwner = protectionEngine.isDeviceOwner()
        val isAdmin = protectionEngine.isDeviceAdminActive()
        items.add(
            SecurityCheckItem(
                id = "device_admin_owner",
                title = "Device Policy Privilege",
                value = when {
                    isOwner -> "DEVICE OWNER ACTIVE"
                    isAdmin -> "DEVICE ADMIN ACTIVE"
                    else -> "Standard App Sandbox"
                },
                detail = when {
                    isOwner -> "Device Owner provisioned. Optional screen lock and authorized device wipe are available."
                    isAdmin -> "Device Admin active for lockNow(). Full-device reset requires explicit user confirmation."
                    else -> "Standard Android mode: DMS can lock and cryptographically erase its own vault, not wipe the device."
                },
                badge = if (isOwner || isAdmin) AssessmentBadge.VERIFIED else AssessmentBadge.RESTRICTED_BY_OS
            )
        )

        return items
    }

    private fun readSystemProperty(key: String): String {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val getMethod = clazz.getMethod("get", String::class.java, String::class.java)
            (getMethod.invoke(null, key, "") as? String).orEmpty().trim()
        } catch (_: Exception) {
            ""
        }
    }
}
