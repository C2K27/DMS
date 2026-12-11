package io.github.c2k27.dms.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.BuildConfig
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsToggleRow
import io.github.c2k27.dms.ui.components.SectionHeader
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.core.storage.DuressActionMode
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsBorder
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSurface
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.JetBrainsMonoFontFamily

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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showChangePinDialog by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showDuressPinDialog by remember { mutableStateOf(false) }
    var duressPinInput by remember { mutableStateOf("") }
    var duressPinConfirm by remember { mutableStateOf("") }
    var showConfirmSilentEraseDialog by remember { mutableStateOf(false) }
    var silentEraseConfirmText by remember { mutableStateOf("") }
    var showWipeDialog by remember { mutableStateOf(false) }
    var wipeConfirmToken by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Administrative Authentication & Screen Privacy
        item(key = "auth_settings_card") {
            DmsCard {
                Text(
                    text = "ADMINISTRATIVE AUTH & PRIVACY",
                    style = MaterialTheme.typography.labelMedium,
                    color = DmsTextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))

                DmsToggleRow(
                    title = "Biometric Vault Unlock",
                    subtitle = "Hardware status: ${state.biometricStatus.label} (DMS PIN always available as fallback)",
                    checked = state.policy.biometricEnabled,
                    onCheckedChange = { enabled -> onUpdatePolicy { it.copy(biometricEnabled = enabled) } },
                    testTag = "settings_biometric_toggle"
                )
                DmsToggleRow(
                    title = "Hide App in App Switcher (Recents)",
                    subtitle = "Blanks preview on Android 13+ (setRecentsScreenshotEnabled) and engages an immediate OLED privacy curtain on pause/focus loss across Android 8.0–16",
                    checked = state.policy.hideInAppSwitcherEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePolicy { it.copy(hideInAppSwitcherEnabled = enabled) }
                    },
                    testTag = "settings_hide_recents_toggle"
                )
                DmsToggleRow(
                    title = "Block Screenshots & Screen Recording",
                    subtitle = "Enforces FLAG_SECURE dynamically. Note: Android 8–12 also relies on FLAG_SECURE to block system Recents snapshots",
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
                DmsToggleRow(
                    title = "Active Foreground Signal Monitoring",
                    subtitle = "Runs low-priority local monitor service for real-time USB/ADB/airplane events",
                    checked = state.policy.monitoringServiceEnabled,
                    onCheckedChange = { enabled -> onUpdatePolicy { it.copy(monitoringServiceEnabled = enabled) } },
                    testTag = "settings_monitor_service_toggle"
                )

                DmsDivider()

                OutlinedButton(
                    onClick = {
                        newPin = ""
                        confirmPin = ""
                        showChangePinDialog = true
                    },
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DmsBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("settings_change_pin_button")
                ) {
                    Icon(Icons.Filled.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.policy.pinConfigured) "CHANGE LOCAL DMS PIN" else "CONFIGURE LOCAL DMS PIN",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // 1B. Duress PIN & Brute-Force Backoff Protection
        item(key = "duress_pin_card") {
            DmsCard(
                borderColor = if (state.policy.duressPinConfigured &&
                    state.policy.duressActionMode == DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE
                ) {
                    DmsCrimson.copy(alpha = 0.65f)
                } else {
                    DmsBorder
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = DmsAmber, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DURESS PIN & BRUTE-FORCE BACKOFF",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.duressPinConfigured) "ARMED" else "NOT SET",
                        tone = if (state.policy.duressPinConfigured) BadgeTone.EMERALD else BadgeTone.NEUTRAL
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "An optional secondary PIN (6+ digits, distinct from your primary PIN) quietly opens an empty decoy vault or executes silent Level 2A cryptographic erasure without visible warnings.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                DmsKeyValueRow(
                    label = "Duress Response",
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
                DmsKeyValueRow(
                    label = "PIN Backoff Schedule",
                    value = "5→30s · 8→2m · 10+→10m"
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            duressPinInput = ""
                            duressPinConfirm = ""
                            showDuressPinDialog = true
                        },
                        enabled = state.policy.pinConfigured,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsBorder),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_set_duress_pin_button")
                    ) {
                        Text(
                            text = if (state.policy.duressPinConfigured) "CHANGE DURESS PIN" else "SET DURESS PIN",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp
                        )
                    }

                    if (state.policy.duressPinConfigured) {
                        OutlinedButton(
                            onClick = onRemoveDuressPin,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, DmsCrimson.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_remove_duress_pin_button")
                        ) {
                            Text("REMOVE", color = DmsCrimson, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                        }
                    }
                }

                if (state.policy.duressPinConfigured) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isDecoy = state.policy.duressActionMode == DuressActionMode.DECOY_EMPTY_VAULT
                        OutlinedButton(
                            onClick = { onUpdateDuressMode(DuressActionMode.DECOY_EMPTY_VAULT) },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (isDecoy) DmsEmerald else DmsBorder),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("settings_duress_mode_decoy")
                        ) {
                            Text(
                                text = "DECOY VAULT",
                                color = if (isDecoy) DmsEmerald else DmsTextSecondary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (state.policy.duressActionMode != DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE) {
                                    silentEraseConfirmText = ""
                                    showConfirmSilentEraseDialog = true
                                }
                            },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (!isDecoy) DmsCrimson else DmsBorder),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("settings_duress_mode_erase")
                        ) {
                            Text(
                                text = "SILENT ERASE",
                                color = if (!isDecoy) DmsCrimson else DmsTextSecondary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        // 2. OEM Battery Optimization Guidance
        item(key = "battery_guidance_card") {
            DmsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = DmsAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "OEM BATTERY OPTIMIZATION GUIDANCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsTextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Aggressive OEM background killers (Samsung, Xiaomi/MIUI, Huawei, OnePlus, Oppo) may suspend WorkManager jobs and foreground monitors while the screen is off. Set DMS battery usage to 'Unrestricted' in Android system settings for reliable offline timer enforcement.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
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
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DmsBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("settings_battery_optimization_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("OPEN BATTERY OPTIMIZATION SETTINGS", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            }
        }

        // 3. Device Admin / Device Owner Controls (Strictly Separated from Vault Erasure)
        item(key = "device_admin_card") {
            DmsCard(
                borderColor = if (state.isDeviceOwner || state.isDeviceAdminActive) {
                    DmsAmber.copy(alpha = 0.6f)
                } else {
                    DmsBorder
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = DmsAmber, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DEVICE ADMIN / OWNER CONTROLS",
                            style = MaterialTheme.typography.labelMedium,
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

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Ordinary third-party Android apps CANNOT silently wipe a device. Optional Device Admin enables immediate screen lock (lockNow) during Panic Level 1. Full-device factory reset via DevicePolicyManager.wipeData() is strictly separated from vault erasure and requires active Device Owner or Device Admin provisioning plus explicit confirmation.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (!state.isDeviceAdminActive && !state.isDeviceOwner) {
                    OutlinedButton(
                        onClick = onRequestDeviceAdmin,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsAmber.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_enable_device_admin_button")
                    ) {
                        Text("REQUEST OPTIONAL DEVICE ADMIN", color = DmsAmber, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            wipeConfirmToken = ""
                            showWipeDialog = true
                        },
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsCrimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_factory_reset_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = DmsCrimson, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("AUTHORIZED FULL-DEVICE FACTORY RESET...", color = DmsCrimson, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                    }
                }
            }
        }

        // 4. Zero Data & Zero Metadata Guarantees
        item(key = "zero_data_card") {
            DmsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.PrivacyTip, contentDescription = null, tint = DmsEmerald, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ZERO DATA & ZERO METADATA ARCHITECTURE",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsEmerald
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LimitationBullet(
                    title = "No Personal or Device Identifiers",
                    body = "DMS collects zero names, emails, phone numbers, contacts, accounts, IP addresses, GPS locations, device serials, or advertising IDs. No internet permission is declared."
                )
                LimitationBullet(
                    title = "Automatic File Metadata Scrubbing",
                    body = "On SAF import, photos, videos, and PDFs are scrubbed of EXIF, GPS, camera, author, and timestamp metadata before AES-256-GCM encryption. Internal vault filenames are cryptographically randomized and labels remain encrypted when locked."
                )
                LimitationBullet(
                    title = "Zero Telemetry & Minimal Encrypted Logs",
                    body = "Zero analytics, crash reporters, or proprietary SDKs. Local encrypted audit logs store only generic event codes and UTC timestamps."
                )
            }
        }

        // 5. Explicit Technical Limitations Documentation
        item(key = "limitations_header") {
            SectionHeader(title = "Technical Limitations & Boundaries")
        }

        item(key = "limitations_card") {
            DmsCard {
                LimitationBullet(
                    title = "1. Force-Stop & Uninstall",
                    body = "Standard Android apps cannot execute code, receive broadcasts, or run timers after being force-stopped by the user or uninstalled."
                )
                LimitationBullet(
                    title = "2. Operating System Sandbox & Event Restrictions",
                    body = "Android restricts non-privileged apps from reading certain verified-boot properties, inspecting third-party app permissions (QUERY_ALL_PACKAGES is intentionally omitted), or intercepting privileged lockscreen/SIM changes."
                )
                LimitationBullet(
                    title = "3. Distinguishing Seizure from Normal Use",
                    body = "Local sensors cannot guarantee distinguishing physical theft or seizure from ordinary offline travel, Faraday storage, or routine USB computer connections. DMS correlates signals to minimize false positives, not to guarantee perfect attribution."
                )
                LimitationBullet(
                    title = "4. Full-Device Factory Reset Scope",
                    body = "Factory resetting an entire Android device requires Device Owner or active Device Admin privileges explicitly granted by the device owner and cannot be silently executed by a normal store app."
                )
                LimitationBullet(
                    title = "5. Cryptographic Erasure Scope",
                    body = "Vault cryptographic erasure destroys DMS-managed AndroidKeyStore keys and local encrypted blobs only. It cannot delete original files left elsewhere on device storage, SD cards, USB drives, or cloud sync services."
                )
            }
        }

        // 6. About & Build Verification
        item(key = "about_card") {
            DmsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = DmsTextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ABOUT DMS", style = MaterialTheme.typography.labelMedium, color = DmsTextSecondary)
                }
                Spacer(modifier = Modifier.height(6.dp))
                DmsKeyValueRow(label = "Version", value = BuildConfig.VERSION_NAME)
                DmsKeyValueRow(label = "Distribution Channel", value = BuildConfig.DMS_DISTRIBUTION.uppercase())
                DmsKeyValueRow(label = "License", value = "Apache-2.0")
                DmsKeyValueRow(label = "Network Permission", value = "NONE (100% OFFLINE)", valueColor = DmsEmerald)
                DmsKeyValueRow(label = "Proprietary SDKs", value = "ZERO", valueColor = DmsEmerald)
            }
        }
    }

    // Change PIN Dialog
    if (showChangePinDialog) {
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            containerColor = DmsSurface,
            shape = RoundedCornerShape(8.dp),
            title = {
                Text("CONFIGURE DMS PIN", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 16 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("New PIN (4–16 digits)", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DmsEmerald,
                            unfocusedBorderColor = DmsBorder,
                            focusedTextColor = DmsTextPrimary,
                            unfocusedTextColor = DmsTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 16 && it.all(Char::isDigit)) confirmPin = it },
                        label = { Text("Confirm PIN", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DmsEmerald,
                            unfocusedBorderColor = DmsBorder,
                            focusedTextColor = DmsTextPrimary,
                            unfocusedTextColor = DmsTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfigurePin(newPin)
                        showChangePinDialog = false
                    },
                    enabled = newPin.length >= 4 && newPin == confirmPin,
                    colors = ButtonDefaults.buttonColors(containerColor = DmsEmerald, contentColor = DmsPureBlack),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("SAVE PIN", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) {
                    Text("CANCEL", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        )
    }

    // Configure Duress PIN Dialog
    if (showDuressPinDialog) {
        AlertDialog(
            onDismissRequest = { showDuressPinDialog = false },
            containerColor = DmsSurface,
            shape = RoundedCornerShape(8.dp),
            title = {
                Text("CONFIGURE DURESS PIN", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Must be 6–16 digits and different from your primary DMS PIN. Defaults to opening a reversible Decoy Empty Vault.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = duressPinInput,
                        onValueChange = { if (it.length <= 16 && it.all(Char::isDigit)) duressPinInput = it },
                        label = { Text("Duress PIN (6–16 digits)", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DmsAmber,
                            unfocusedBorderColor = DmsBorder,
                            focusedTextColor = DmsTextPrimary,
                            unfocusedTextColor = DmsTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = duressPinConfirm,
                        onValueChange = { if (it.length <= 16 && it.all(Char::isDigit)) duressPinConfirm = it },
                        label = { Text("Confirm Duress PIN", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DmsAmber,
                            unfocusedBorderColor = DmsBorder,
                            focusedTextColor = DmsTextPrimary,
                            unfocusedTextColor = DmsTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfigureDuressPin(duressPinInput, state.policy.duressActionMode)
                        showDuressPinDialog = false
                    },
                    enabled = duressPinInput.length >= 6 && duressPinInput == duressPinConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = DmsEmerald, contentColor = DmsPureBlack),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("SAVE DURESS PIN", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDuressPinDialog = false }) {
                    Text("CANCEL", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        )
    }

    // Confirm Opt-In to Silent Cryptographic Erasure on Duress PIN
    if (showConfirmSilentEraseDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmSilentEraseDialog = false },
            containerColor = DmsSurface,
            shape = RoundedCornerShape(8.dp),
            title = {
                Text("ARM SILENT DURESS ERASURE", color = DmsCrimson, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DmsNoticeBanner(
                        icon = Icons.Filled.Warning,
                        title = "IRREVERSIBLE ON DURESS ENTRY",
                        body = "Entering the Duress PIN will silently destroy the AndroidKeyStore master key and overwrite all encrypted vault objects before displaying an empty vault.",
                        tone = BadgeTone.CRIMSON
                    )
                    Text(
                        text = "Type CONFIRM to enable silent cryptographic erasure:",
                        style = MaterialTheme.typography.labelSmall,
                        color = DmsTextSecondary
                    )
                    OutlinedTextField(
                        value = silentEraseConfirmText,
                        onValueChange = { silentEraseConfirmText = it.uppercase() },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DmsCrimson,
                            unfocusedBorderColor = DmsBorder,
                            focusedTextColor = DmsTextPrimary,
                            unfocusedTextColor = DmsTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmSilentEraseDialog = false
                        onUpdateDuressMode(DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE)
                    },
                    enabled = silentEraseConfirmText.trim() == "CONFIRM",
                    colors = ButtonDefaults.buttonColors(containerColor = DmsCrimson, contentColor = DmsTextPrimary),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("ENABLE SILENT ERASE", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmSilentEraseDialog = false }) {
                    Text("CANCEL", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        )
    }

    // Authorized Factory Reset Confirmation Dialog (Strictly separated Level 2B)
    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            containerColor = DmsSurface,
            shape = RoundedCornerShape(8.dp),
            title = {
                Text("AUTHORIZED FACTORY RESET", color = DmsCrimson, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DmsNoticeBanner(
                        icon = Icons.Filled.Warning,
                        title = "IRREVERSIBLE FULL-DEVICE WIPE",
                        body = "Calls DevicePolicyManager.wipeData(0). This erases ALL user data across the entire Android device, not just DMS.",
                        tone = BadgeTone.CRIMSON
                    )
                    Text(
                        text = "Type CONFIRM_FACTORY_RESET to proceed:",
                        style = MaterialTheme.typography.labelSmall,
                        color = DmsTextSecondary
                    )
                    OutlinedTextField(
                        value = wipeConfirmToken,
                        onValueChange = { wipeConfirmToken = it.uppercase() },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DmsCrimson,
                            unfocusedBorderColor = DmsBorder,
                            focusedTextColor = DmsTextPrimary,
                            unfocusedTextColor = DmsTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWipeDialog = false
                        onExecuteAuthorizedDeviceWipe(wipeConfirmToken.trim())
                    },
                    enabled = wipeConfirmToken.trim() == "CONFIRM_FACTORY_RESET",
                    colors = ButtonDefaults.buttonColors(containerColor = DmsCrimson, contentColor = DmsTextPrimary),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("WIPE DEVICE", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeDialog = false }) {
                    Text("CANCEL", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily)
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
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = body,
            color = DmsTextSecondary,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}
