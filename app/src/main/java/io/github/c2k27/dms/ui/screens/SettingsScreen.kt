package io.github.c2k27.dms.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.SyncLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.BuildConfig
import io.github.c2k27.dms.R
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.core.storage.DuressActionMode
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsDestructiveButton
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.DmsToggleRow
import io.github.c2k27.dms.ui.components.SectionHeader
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.components.dmsTextFieldColors
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsBorderSubtle
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsHairline
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsSurfaceRecessed
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.IbmPlexMonoFontFamily
import io.github.c2k27.dms.ui.theme.IbmPlexSansFontFamily
import kotlinx.coroutines.delay

private const val MONERO_DONATION_ADDRESS =
    "84mcKLoCHRAjUugKx7Ru5vQFkU671xZYac8qczU6BLtH4HRsp6JgcE5Zri1YEDgyRo2B2ex739BupUsG5jgdbyVdJt8eCVd"

@Composable
fun SettingsScreen(
    state: DmsUiState,
    onUpdatePolicy: ((DmsPolicyConfig) -> DmsPolicyConfig) -> Unit,
    onConfigurePin: (String) -> Unit,
    onConfigureDuressPin: (String, DuressActionMode) -> Unit,
    onUpdateDuressMode: (DuressActionMode) -> Unit,
    onRemoveDuressPin: () -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onExecuteAuthorizedDeviceWipe: (String) -> Unit,
    onRotateMasterKey: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showChangePinDialog by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showRotateKeyDialog by remember { mutableStateOf(false) }
    var showDuressPinDialog by remember { mutableStateOf(false) }
    var duressPinInput by remember { mutableStateOf("") }
    var duressPinConfirm by remember { mutableStateOf("") }
    var showConfirmSilentEraseDialog by remember { mutableStateOf(false) }
    var silentEraseConfirmText by remember { mutableStateOf("") }
    var showWipeDialog by remember { mutableStateOf(false) }
    var wipeConfirmToken by remember { mutableStateOf("") }
    var showMoneroSupport by remember { mutableStateOf(false) }
    var moneroAddressCopied by remember { mutableStateOf(false) }

    LaunchedEffect(moneroAddressCopied) {
        if (moneroAddressCopied) {
            delay(2500L)
            moneroAddressCopied = false
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Administrative Authentication & Screen Privacy
        item(key = "auth_settings_card") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        text = "SECURITY CONFIGURATION",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsTextMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Auth & Privacy",
                        style = MaterialTheme.typography.headlineMedium,
                        color = DmsTextPrimary
                    )
                }

                DmsCard {
                    DmsToggleRow(
                        title = "Biometric Vault Unlock",
                        subtitle = "Hardware status: ${state.biometricStatus.label} (DMS PIN always available as fallback)",
                        checked = state.policy.biometricEnabled,
                        onCheckedChange = { enabled -> onUpdatePolicy { it.copy(biometricEnabled = enabled) } },
                        testTag = "settings_biometric_toggle"
                    )
                    DmsDivider()
                    DmsToggleRow(
                        title = "Hide App in App Switcher (Recents)",
                        subtitle = "Blanks preview on Android 13+ (setRecentsScreenshotEnabled) and engages an immediate OLED privacy curtain on pause/focus loss across Android 8.0-16",
                        checked = state.policy.hideInAppSwitcherEnabled,
                        onCheckedChange = { enabled ->
                            onUpdatePolicy { it.copy(hideInAppSwitcherEnabled = enabled) }
                        },
                        testTag = "settings_hide_recents_toggle"
                    )
                    DmsDivider()
                    DmsToggleRow(
                        title = "Block Screenshots & Screen Recording",
                        subtitle = "Enforces FLAG_SECURE dynamically. Note: Android 8-12 also relies on FLAG_SECURE to block system Recents snapshots",
                        checked = state.policy.blockScreenshotsEnabled,
                        onCheckedChange = { enabled ->
                            onUpdatePolicy {
                                it.copy(
                                    blockScreenshotsEnabled = enabled,
                                    flagSecureEnabled = enabled
                                )
                            }
                        },
                        testTag = "settings_block_screenshots_toggle"
                    )
                    DmsDivider()
                    DmsToggleRow(
                        title = "Active Foreground Signal Monitoring",
                        subtitle = "Runs low-priority local monitor service for real-time USB/ADB/airplane events",
                        checked = state.policy.monitoringServiceEnabled,
                        onCheckedChange = { enabled -> onUpdatePolicy { it.copy(monitoringServiceEnabled = enabled) } },
                        testTag = "settings_monitor_service_toggle"
                    )

                    DmsDivider()
                    Spacer(modifier = Modifier.height(6.dp))

                    DmsSecondaryButton(
                        text = if (state.policy.pinConfigured) "Change Local DMS PIN" else "Configure Local DMS PIN",
                        icon = Icons.Filled.Pin,
                        onClick = {
                            newPin = ""
                            confirmPin = ""
                            showChangePinDialog = true
                        },
                        testTag = "settings_change_pin_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 1B. Master Key Lifecycle & Atomic KEK Rotation
        item(key = "master_key_rotation_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = DmsEmerald, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Master Key Lifecycle",
                            style = MaterialTheme.typography.titleMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = "EPOCH v${state.policy.masterKeyEpoch}",
                        tone = BadgeTone.EMERALD
                    )
                }

                DmsCard {
                    DmsKeyValueRow(
                        label = "Hardware backing",
                        value = state.keyBackingType.label,
                        valueColor = DmsEmerald
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "Active key epoch",
                        value = "dms_vault_master_key_v${state.policy.masterKeyEpoch}"
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "AEAD binding",
                        value = "V2 ITEM-ID AAD"
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "Key fingerprint",
                        value = state.policy.masterKeyFingerprint.take(17).ifBlank { "UNINITIALIZED" }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Rotation generates a fresh AndroidKeyStore master KEK on epoch v${state.policy.masterKeyEpoch + 1}, atomically re-wraps all per-file DEKs and encrypted metadata with v2 AAD, verifies every unwrap, and destroys the retired master key without rewriting file blobs on disk.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!state.sessionActive || state.isDecoySession) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Unlock the Vault tab to authorize Master Key rotation.",
                            color = DmsAmber,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    DmsSecondaryButton(
                        text = "Rotate Master Key to v${state.policy.masterKeyEpoch + 1}",
                        icon = Icons.Outlined.SyncLock,
                        accentTextColor = DmsEmerald,
                        borderColor = DmsEmerald.copy(alpha = 0.45f),
                        enabled = state.sessionActive && !state.isDecoySession && !state.isBusy,
                        onClick = { showRotateKeyDialog = true },
                        testTag = "settings_rotate_master_key_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 2. Duress PIN & Brute-Force Backoff Protection
        item(key = "duress_pin_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = DmsAmber, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Duress PIN & Backoff",
                            style = MaterialTheme.typography.titleMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.duressPinConfigured) "ARMED" else "NOT SET",
                        tone = if (state.policy.duressPinConfigured) BadgeTone.EMERALD else BadgeTone.NEUTRAL
                    )
                }

                DmsCard(
                    borderColor = if (state.policy.duressPinConfigured &&
                        state.policy.duressActionMode == DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE
                    ) {
                        DmsCrimson.copy(alpha = 0.45f)
                    } else {
                        DmsHairline
                    }
                ) {
                    Text(
                        text = "An optional secondary PIN (6+ digits, distinct from your primary PIN) quietly opens an empty decoy vault or executes silent Level 2A cryptographic erasure without visible warnings.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    DmsKeyValueRow(
                        label = "Duress response",
                        value = if (state.policy.duressActionMode == DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE) {
                            "SILENT KEY ERASURE"
                        } else {
                            "DECOY EMPTY VAULT"
                        },
                        valueColor = if (state.policy.duressActionMode == DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE) {
                            DmsCrimson
                        } else {
                            DmsEmerald
                        }
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "PIN backoff schedule",
                        value = "5->30s · 8->2m · 10+->10m"
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DmsSecondaryButton(
                            text = if (state.policy.duressPinConfigured) "Change Duress PIN" else "Set Duress PIN",
                            enabled = state.policy.pinConfigured,
                            onClick = {
                                duressPinInput = ""
                                duressPinConfirm = ""
                                showDuressPinDialog = true
                            },
                            testTag = "settings_set_duress_pin_button",
                            modifier = Modifier.weight(1f)
                        )

                        if (state.policy.duressPinConfigured) {
                            DmsDestructiveButton(
                                text = "Remove",
                                onClick = onRemoveDuressPin,
                                testTag = "settings_remove_duress_pin_button"
                            )
                        }
                    }

                    if (state.policy.duressPinConfigured) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val isDecoy = state.policy.duressActionMode == DuressActionMode.DECOY_EMPTY_VAULT
                            DmsSecondaryButton(
                                text = "Decoy Vault",
                                accentTextColor = if (isDecoy) DmsEmerald else DmsTextSecondary,
                                borderColor = if (isDecoy) DmsEmerald.copy(alpha = 0.55f) else DmsHairline,
                                onClick = { onUpdateDuressMode(DuressActionMode.DECOY_EMPTY_VAULT) },
                                testTag = "settings_duress_mode_decoy",
                                modifier = Modifier.weight(1f)
                            )
                            DmsSecondaryButton(
                                text = "Silent Erase",
                                accentTextColor = if (!isDecoy) DmsCrimson else DmsTextSecondary,
                                borderColor = if (!isDecoy) DmsCrimson.copy(alpha = 0.55f) else DmsHairline,
                                onClick = {
                                    if (state.policy.duressActionMode != DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE) {
                                        silentEraseConfirmText = ""
                                        showConfirmSilentEraseDialog = true
                                    }
                                },
                                testTag = "settings_duress_mode_erase",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 3. OEM Battery Optimization Guidance
        item(key = "battery_guidance_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = DmsAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "OEM Battery Optimization",
                        style = MaterialTheme.typography.titleMedium,
                        color = DmsTextPrimary
                    )
                }

                DmsCard {
                    Text(
                        text = "Aggressive OEM background killers (Samsung, Xiaomi/MIUI, Huawei, OnePlus, Oppo) may suspend WorkManager jobs and foreground monitors while the screen is off. Set DMS battery usage to Unrestricted in Android system settings for reliable offline timer enforcement.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    DmsSecondaryButton(
                        text = "Open Battery Settings",
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                        onClick = {
                            try {
                                context.startActivity(
                                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (_: Exception) {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        },
                        testTag = "settings_battery_optimization_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 4. Device Admin / Device Owner Controls
        item(key = "device_admin_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = DmsAmber, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Device Admin & Owner",
                            style = MaterialTheme.typography.titleMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = when {
                            state.isDeviceOwner -> "DEVICE OWNER"
                            state.isDeviceAdminActive -> "DEVICE ADMIN"
                            else -> "STANDARD APP"
                        },
                        tone = if (state.isDeviceOwner || state.isDeviceAdminActive) BadgeTone.AMBER else BadgeTone.NEUTRAL
                    )
                }

                DmsCard(
                    borderColor = if (state.isDeviceOwner || state.isDeviceAdminActive) {
                        DmsAmber.copy(alpha = 0.45f)
                    } else {
                        DmsHairline
                    }
                ) {
                    Text(
                        text = "Ordinary third-party Android apps cannot silently wipe a device. Optional Device Admin enables immediate screen lock (lockNow) during Panic Level 1. Full-device factory reset via DevicePolicyManager.wipeData() is strictly separated from vault erasure and requires active Device Owner or Device Admin provisioning plus explicit confirmation.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (!state.isDeviceAdminActive && !state.isDeviceOwner) {
                        DmsSecondaryButton(
                            text = "Request Optional Device Admin",
                            accentTextColor = DmsAmber,
                            borderColor = DmsAmber.copy(alpha = 0.45f),
                            onClick = onRequestDeviceAdmin,
                            testTag = "settings_enable_device_admin_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        DmsDestructiveButton(
                            text = "Authorized Full-Device Factory Reset...",
                            icon = Icons.Filled.DeleteForever,
                            onClick = {
                                wipeConfirmToken = ""
                                showWipeDialog = true
                            },
                            testTag = "settings_factory_reset_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 5. Zero Data & Zero Metadata Guarantees
        item(key = "zero_data_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.PrivacyTip, contentDescription = null, tint = DmsEmerald, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Zero Data Architecture",
                        style = MaterialTheme.typography.titleMedium,
                        color = DmsTextPrimary
                    )
                }

                DmsCard {
                    LimitationBullet(
                        title = "No Personal or Device Identifiers",
                        body = "DMS collects zero names, emails, phone numbers, contacts, accounts, IP addresses, GPS locations, device serials, or advertising IDs. No internet permission is declared."
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), thickness = 0.75.dp, color = DmsHairline)
                    LimitationBullet(
                        title = "Automatic File Metadata Scrubbing",
                        body = "On SAF import, photos, videos, and PDFs are scrubbed of EXIF, GPS, camera, author, and timestamp metadata before AES-256-GCM encryption. Internal vault filenames are cryptographically randomized and labels remain encrypted when locked."
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), thickness = 0.75.dp, color = DmsHairline)
                    LimitationBullet(
                        title = "Zero Telemetry & Minimal Encrypted Logs",
                        body = "Zero analytics, crash reporters, or proprietary SDKs. Local encrypted audit logs store only generic event codes and UTC timestamps."
                    )
                }
            }
        }

        // 6. Explicit Technical Limitations Documentation
        item(key = "limitations_card") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Technical Boundaries")
                DmsCard {
                    LimitationBullet(
                        title = "1. Force-Stop & Uninstall",
                        body = "Standard Android apps cannot execute code, receive broadcasts, or run timers after being force-stopped by the user or uninstalled."
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), thickness = 0.75.dp, color = DmsHairline)
                    LimitationBullet(
                        title = "2. Operating System Sandbox Restrictions",
                        body = "Android restricts non-privileged apps from reading certain verified-boot properties, inspecting third-party app permissions (QUERY_ALL_PACKAGES is intentionally omitted), or intercepting privileged lockscreen or SIM changes."
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), thickness = 0.75.dp, color = DmsHairline)
                    LimitationBullet(
                        title = "3. Distinguishing Seizure from Normal Use",
                        body = "Local sensors cannot guarantee distinguishing physical theft or seizure from ordinary offline travel, Faraday storage, or routine USB computer connections. DMS correlates signals to minimize false positives, not to guarantee perfect attribution."
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), thickness = 0.75.dp, color = DmsHairline)
                    LimitationBullet(
                        title = "4. Full-Device Factory Reset Scope",
                        body = "Factory resetting an entire Android device requires Device Owner or active Device Admin privileges explicitly granted by the device owner and cannot be silently executed by a normal store app."
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), thickness = 0.75.dp, color = DmsHairline)
                    LimitationBullet(
                        title = "5. Cryptographic Erasure Scope",
                        body = "Vault cryptographic erasure destroys DMS-managed AndroidKeyStore keys and local encrypted blobs only. It cannot delete original files left elsewhere on device storage, SD cards, USB drives, or cloud sync services."
                    )
                }
            }
        }

        // 7. About & Build Verification
        item(key = "about_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = DmsTextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "About DMS",
                        style = MaterialTheme.typography.titleMedium,
                        color = DmsTextPrimary
                    )
                }

                DmsCard {
                    DmsKeyValueRow(label = "Version", value = BuildConfig.VERSION_NAME)
                    DmsDivider()
                    DmsKeyValueRow(label = "Distribution channel", value = BuildConfig.DMS_DISTRIBUTION.uppercase())
                    DmsDivider()
                    DmsKeyValueRow(label = "License", value = "Apache-2.0")
                    DmsDivider()
                    DmsKeyValueRow(label = "Network permission", value = "NONE (100% OFFLINE)", valueColor = DmsEmerald)
                    DmsDivider()
                    DmsKeyValueRow(label = "Proprietary SDKs", value = "ZERO", valueColor = DmsEmerald)
                    DmsDivider()
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "DMS is free, offline, and open source. Optional Monero support is hidden unless you choose to view it.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    DmsSecondaryButton(
                        text = if (showMoneroSupport) "Hide Monero Donation" else "Show Monero Donation",
                        icon = if (showMoneroSupport) Icons.Outlined.ExpandLess else Icons.Outlined.QrCode2,
                        accentTextColor = DmsAmber,
                        borderColor = DmsAmber.copy(alpha = 0.35f),
                        onClick = { showMoneroSupport = !showMoneroSupport },
                        testTag = "settings_monero_toggle_button",
                        modifier = Modifier.fillMaxWidth()
                    )

                    AnimatedVisibility(
                        visible = showMoneroSupport,
                        enter = expandVertically(spring()) + fadeIn(),
                        exit = shrinkVertically(spring()) + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(DmsSurfaceRecessed)
                                .border(0.75.dp, DmsHairline, RoundedCornerShape(12.dp))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White)
                                    .padding(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_monero_qr),
                                    contentDescription = "Monero donation QR code",
                                    modifier = Modifier.size(188.dp)
                                )
                            }
                            Text(
                                text = "MONERO (XMR) ADDRESS",
                                style = MaterialTheme.typography.labelSmall,
                                color = DmsTextMuted
                            )
                            SelectionContainer {
                                Text(
                                    text = MONERO_DONATION_ADDRESS,
                                    color = DmsTextPrimary,
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_monero_address_text")
                                )
                            }
                            DmsSecondaryButton(
                                text = if (moneroAddressCopied) "Address Copied" else "Copy Monero Address",
                                icon = if (moneroAddressCopied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                accentTextColor = if (moneroAddressCopied) DmsEmerald else DmsTextPrimary,
                                borderColor = if (moneroAddressCopied) DmsEmerald.copy(alpha = 0.45f) else DmsBorderSubtle,
                                onClick = {
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("Monero Address", MONERO_DONATION_ADDRESS)
                                    )
                                    moneroAddressCopied = true
                                },
                                testTag = "settings_monero_copy_button",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    // Change PIN Dialog
    if (showChangePinDialog) {
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Configure DMS PIN",
                    style = MaterialTheme.typography.titleLarge,
                    color = DmsTextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 16 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("New PIN (4-16 digits)", fontFamily = IbmPlexSansFontFamily) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = dmsTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 16 && it.all(Char::isDigit)) confirmPin = it },
                        label = { Text("Confirm PIN", fontFamily = IbmPlexSansFontFamily) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = dmsTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                DmsPrimaryButton(
                    text = "Save PIN",
                    enabled = newPin.length >= 4 && newPin == confirmPin,
                    onClick = {
                        onConfigurePin(newPin)
                        showChangePinDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) {
                    Text(
                        text = "Cancel",
                        color = DmsTextSecondary,
                        fontFamily = IbmPlexSansFontFamily,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        )
    }

    // Confirm Atomic Master Key Rotation Dialog
    if (showRotateKeyDialog) {
        AlertDialog(
            onDismissRequest = { showRotateKeyDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Rotate Vault Master Key",
                    style = MaterialTheme.typography.titleLarge,
                    color = DmsTextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Generate epoch v${state.policy.masterKeyEpoch + 1} in AndroidKeyStore, re-wrap ${state.vaultItems.size} vault object key(s) and metadata records with v2 AAD, verify round-trip unwrap, and destroy epoch v${state.policy.masterKeyEpoch}?",
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "If any verification step fails, rotation aborts cleanly and your existing epoch v${state.policy.masterKeyEpoch} key remains untouched.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                DmsPrimaryButton(
                    text = "Rotate Now",
                    onClick = {
                        showRotateKeyDialog = false
                        onRotateMasterKey()
                    },
                    testTag = "settings_confirm_rotate_master_key_button"
                )
            },
            dismissButton = {
                TextButton(onClick = { showRotateKeyDialog = false }) {
                    Text(
                        text = "Cancel",
                        color = DmsTextSecondary,
                        fontFamily = IbmPlexSansFontFamily,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        )
    }

    // Configure Duress PIN Dialog
    if (showDuressPinDialog) {
        AlertDialog(
            onDismissRequest = { showDuressPinDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Configure Duress PIN",
                    style = MaterialTheme.typography.titleLarge,
                    color = DmsTextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Must be 6-16 digits and different from your primary DMS PIN. Defaults to opening a reversible Decoy Empty Vault.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = duressPinInput,
                        onValueChange = { if (it.length <= 16 && it.all(Char::isDigit)) duressPinInput = it },
                        label = { Text("Duress PIN (6-16 digits)", fontFamily = IbmPlexSansFontFamily) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = dmsTextFieldColors(focusedBorderColor = DmsAmber),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = duressPinConfirm,
                        onValueChange = { if (it.length <= 16 && it.all(Char::isDigit)) duressPinConfirm = it },
                        label = { Text("Confirm Duress PIN", fontFamily = IbmPlexSansFontFamily) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = dmsTextFieldColors(focusedBorderColor = DmsAmber),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                DmsPrimaryButton(
                    text = "Save Duress PIN",
                    enabled = duressPinInput.length >= 6 && duressPinInput == duressPinConfirm,
                    onClick = {
                        onConfigureDuressPin(duressPinInput, state.policy.duressActionMode)
                        showDuressPinDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showDuressPinDialog = false }) {
                    Text(
                        text = "Cancel",
                        color = DmsTextSecondary,
                        fontFamily = IbmPlexSansFontFamily,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        )
    }

    // Confirm Opt-In to Silent Cryptographic Erasure on Duress PIN
    if (showConfirmSilentEraseDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmSilentEraseDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Arm Silent Duress Erasure",
                    color = DmsCrimson,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DmsNoticeBanner(
                        icon = Icons.Filled.Warning,
                        title = "IRREVERSIBLE ON DURESS ENTRY",
                        body = "Entering the Duress PIN will silently destroy the AndroidKeyStore master key and overwrite all encrypted vault objects before displaying an empty vault.",
                        tone = BadgeTone.CRIMSON
                    )
                    Text(
                        text = "TYPE CONFIRM TO ENABLE SILENT CRYPTOGRAPHIC ERASURE",
                        style = MaterialTheme.typography.labelSmall,
                        color = DmsTextSecondary
                    )
                    OutlinedTextField(
                        value = silentEraseConfirmText,
                        onValueChange = { silentEraseConfirmText = it.uppercase() },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        placeholder = { Text("CONFIRM", fontFamily = IbmPlexMonoFontFamily) },
                        colors = dmsTextFieldColors(focusedBorderColor = DmsCrimson),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                DmsDestructiveButton(
                    text = "Enable Silent Erase",
                    filled = true,
                    enabled = silentEraseConfirmText.trim() == "CONFIRM",
                    onClick = {
                        showConfirmSilentEraseDialog = false
                        onUpdateDuressMode(DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE)
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showConfirmSilentEraseDialog = false }) {
                    Text(
                        text = "Cancel",
                        color = DmsTextSecondary,
                        fontFamily = IbmPlexSansFontFamily,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        )
    }

    // Authorized Factory Reset Confirmation Dialog (Strictly separated Level 2B)
    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Authorized Factory Reset",
                    color = DmsCrimson,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DmsNoticeBanner(
                        icon = Icons.Filled.Warning,
                        title = "IRREVERSIBLE FULL-DEVICE WIPE",
                        body = "Calls DevicePolicyManager.wipeData(0). This erases all user data across the entire Android device, not just DMS.",
                        tone = BadgeTone.CRIMSON
                    )
                    Text(
                        text = "TYPE CONFIRM_FACTORY_RESET TO PROCEED",
                        style = MaterialTheme.typography.labelSmall,
                        color = DmsTextSecondary
                    )
                    OutlinedTextField(
                        value = wipeConfirmToken,
                        onValueChange = { wipeConfirmToken = it.uppercase() },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        placeholder = { Text("CONFIRM_FACTORY_RESET", fontFamily = IbmPlexMonoFontFamily) },
                        colors = dmsTextFieldColors(focusedBorderColor = DmsCrimson),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                DmsDestructiveButton(
                    text = "Wipe Device",
                    filled = true,
                    enabled = wipeConfirmToken.trim() == "CONFIRM_FACTORY_RESET",
                    onClick = {
                        showWipeDialog = false
                        onExecuteAuthorizedDeviceWipe(wipeConfirmToken.trim())
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showWipeDialog = false }) {
                    Text(
                        text = "Cancel",
                        color = DmsTextSecondary,
                        fontFamily = IbmPlexSansFontFamily,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        )
    }
}

@Composable
private fun LimitationBullet(
    title: String,
    body: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = DmsTextPrimary,
            style = MaterialTheme.typography.titleSmall
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            color = DmsTextSecondary,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
