package io.github.c2k27.dms.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.monitor.AssessmentBadge
import io.github.c2k27.dms.core.monitor.UsbHidThreatClass
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.core.storage.ProtectiveResponse
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsPresetChipGrid
import io.github.c2k27.dms.ui.components.DmsToggleRow
import io.github.c2k27.dms.ui.components.SectionHeader
import io.github.c2k27.dms.ui.components.StatusBadge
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

private val AIRPLANE_PRESETS: List<Pair<String, Long>> = listOf(
    "5m" to 5L,
    "10m" to 10L,
    "15m" to 15L,
    "30m" to 30L,
    "1h" to 60L,
    "6h" to 360L,
    "12h" to 720L,
    "24h" to 1440L
)

@Composable
fun MonitoringScreen(
    state: DmsUiState,
    onUpdatePolicy: ((DmsPolicyConfig) -> DmsPolicyConfig) -> Unit,
    onToggleAirplaneResponse: (ProtectiveResponse) -> Unit,
    onRefreshAssessment: () -> Unit,
    onTrustUsbDevice: (String) -> Unit,
    onRevokeTrustedUsbDevice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomAirplaneDialog by remember { mutableStateOf(false) }
    var customMinutesInput by remember { mutableStateOf(state.policy.airplaneThresholdMinutes.toString()) }

    val isCustomAirplane = AIRPLANE_PRESETS.none { it.second == state.policy.airplaneThresholdMinutes }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Offline Signal Telemetry Strip
        item(key = "live_signals_card") {
            DmsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "OFFLINE SIGNAL ENGINE",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsTextSecondary
                    )
                    StatusBadge(
                        text = if (state.policy.monitoringServiceEnabled) "ACTIVE" else "WORKMANAGER ONLY",
                        tone = if (state.policy.monitoringServiceEnabled) BadgeTone.EMERALD else BadgeTone.AMBER
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                DmsToggleRow(
                    title = "Persistent Foreground Monitor",
                    subtitle = "Watches offline airplane mode, USB data state, connectivity drops, and ADB changes",
                    checked = state.policy.monitoringServiceEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePolicy { it.copy(monitoringServiceEnabled = enabled) }
                    },
                    testTag = "monitor_fgs_toggle"
                )
                DmsDivider()
                DmsKeyValueRow(
                    label = "Airplane Mode State",
                    value = if (state.isAirplaneModeActiveNow) "ACTIVE" else "OFF",
                    valueColor = if (state.isAirplaneModeActiveNow) DmsAmber else DmsEmerald
                )
                DmsKeyValueRow(
                    label = "USB Debugging (ADB)",
                    value = if (state.isAdbEnabledNow) "ENABLED" else "DISABLED",
                    valueColor = if (state.isAdbEnabledNow) DmsAmber else DmsEmerald
                )
                DmsKeyValueRow(
                    label = "Evaluated Risk Posture",
                    value = state.policy.currentRiskLevel.code
                )
            }
        }

        // Airplane Mode Protection Card
        item(key = "airplane_card") {
            DmsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.AirplanemodeActive,
                            contentDescription = "Airplane mode protection",
                            tint = DmsAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "AIRPLANE MODE PROTECTION",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.airplaneProtectionEnabled) "${state.policy.airplaneThresholdMinutes}M" else "OFF",
                        tone = if (state.policy.airplaneProtectionEnabled) BadgeTone.EMERALD else BadgeTone.NEUTRAL
                    )
                }

                DmsToggleRow(
                    title = "Enable Airplane Mode Threshold",
                    subtitle = "Triggers selected Level 1 protections after continuous airplane mode duration",
                    checked = state.policy.airplaneProtectionEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePolicy { it.copy(airplaneProtectionEnabled = enabled) }
                    },
                    testTag = "airplane_protection_toggle"
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "DURATION THRESHOLD",
                    style = MaterialTheme.typography.labelSmall,
                    color = DmsTextMuted
                )
                Spacer(modifier = Modifier.height(6.dp))

                DmsPresetChipGrid(
                    options = AIRPLANE_PRESETS,
                    selectedValue = state.policy.airplaneThresholdMinutes,
                    onSelect = { mins -> onUpdatePolicy { it.copy(airplaneThresholdMinutes = mins) } },
                    onCustomClick = {
                        customMinutesInput = state.policy.airplaneThresholdMinutes.toString()
                        showCustomAirplaneDialog = true
                    },
                    isCustomSelected = isCustomAirplane,
                    tagPrefix = "airplane_preset"
                )

                DmsDivider()
                Text(
                    text = "PROTECTIVE RESPONSES ON THRESHOLD",
                    style = MaterialTheme.typography.labelSmall,
                    color = DmsTextMuted
                )
                Spacer(modifier = Modifier.height(4.dp))

                ProtectiveResponse.entries.forEach { response ->
                    val checked = state.policy.airplaneResponses.contains(response)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onToggleAirplaneResponse(response) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleAirplaneResponse(response) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = DmsEmerald,
                                checkmarkColor = DmsPureBlack,
                                uncheckedColor = DmsTextSecondary
                            ),
                            modifier = Modifier.testTag("airplane_resp_${response.code}")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = response.label,
                            color = DmsTextPrimary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                DmsNoticeBanner(
                    icon = Icons.Outlined.Info,
                    title = "SAFETY INVARIANT",
                    body = "Airplane mode alone NEVER triggers full-device wipe or cryptographic key erasure. It executes reversible Level 1 containment only.",
                    tone = BadgeTone.NEUTRAL
                )
            }
        }

        // USB Connection Protection Card
        item(key = "usb_card") {
            DmsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Usb,
                            contentDescription = "USB connection protection",
                            tint = DmsTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "USB CONNECTION PROTECTION",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.usbProtectionEnabled) "ARMED" else "OFF",
                        tone = if (state.policy.usbProtectionEnabled) BadgeTone.EMERALD else BadgeTone.NEUTRAL
                    )
                }

                DmsToggleRow(
                    title = "Enable USB & ADB Monitoring",
                    subtitle = "Distinguishes charging-only cables from USB computer/host data links",
                    checked = state.policy.usbProtectionEnabled,
                    onCheckedChange = { enabled -> onUpdatePolicy { it.copy(usbProtectionEnabled = enabled) } },
                    testTag = "usb_protection_toggle"
                )
                DmsToggleRow(
                    title = "Ignore Ordinary Wall / Wireless Charging",
                    subtitle = "AC and wireless charging never trigger security alerts or vault lockdowns",
                    checked = state.policy.ignoreChargingOnly,
                    onCheckedChange = { enabled -> onUpdatePolicy { it.copy(ignoreChargingOnly = enabled) } },
                    enabled = state.policy.usbProtectionEnabled,
                    testTag = "usb_ignore_charging_toggle"
                )
                DmsToggleRow(
                    title = "Alert on USB Data / Computer Host",
                    subtitle = "Generates local alert when MTP, PTP, ADB, or USB host profile attaches",
                    checked = state.policy.alertOnUsbDataConnection,
                    onCheckedChange = { enabled -> onUpdatePolicy { it.copy(alertOnUsbDataConnection = enabled) } },
                    enabled = state.policy.usbProtectionEnabled,
                    testTag = "usb_alert_data_toggle"
                )
                DmsToggleRow(
                    title = "Auto-Lock Vault on USB Data Host",
                    subtitle = "Immediately locks vault and zeroes RAM keys upon computer data connection",
                    checked = state.policy.lockOnUsbDataConnection,
                    onCheckedChange = { enabled -> onUpdatePolicy { it.copy(lockOnUsbDataConnection = enabled) } },
                    enabled = state.policy.usbProtectionEnabled,
                    testTag = "usb_lock_data_toggle"
                )
                DmsToggleRow(
                    title = "Lock & Alert on USB Debugging (ADB) Change",
                    subtitle = "Triggers Level 1 containment if Settings.Global.ADB_ENABLED activates",
                    checked = state.policy.alertOnAdbEnabledChange,
                    onCheckedChange = { enabled -> onUpdatePolicy { it.copy(alertOnAdbEnabledChange = enabled) } },
                    enabled = state.policy.usbProtectionEnabled,
                    testTag = "usb_adb_change_toggle"
                )
            }
        }

        // BadUSB / Rubber Ducky & Spoofed USB HID Defense Card
        item(key = "badusb_hid_guard_card") {
            DmsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Keyboard,
                            contentDescription = "BadUSB HID guard",
                            tint = DmsTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "BADUSB / SPOOFED HID GUARD",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = when {
                            !state.policy.badUsbGuardEnabled -> "OFF"
                            state.policy.badUsbAutoLockEnabled -> "AUTO-LOCK"
                            else -> "ALERT ONLY"
                        },
                        tone = when {
                            !state.policy.badUsbGuardEnabled -> BadgeTone.NEUTRAL
                            state.policy.badUsbAutoLockEnabled -> BadgeTone.EMERALD
                            else -> BadgeTone.AMBER
                        }
                    )
                }

                DmsToggleRow(
                    title = "Detect Spoofed Headphone & USB Keyboards",
                    subtitle = "Inspects USB interface classes for Audio+HID keyboard spoofs, untrusted external keyboards, and automated keystroke injection bursts. Normal audio-only headphones and software keyboards are ignored.",
                    checked = state.policy.badUsbGuardEnabled,
                    onCheckedChange = { enabled -> onUpdatePolicy { it.copy(badUsbGuardEnabled = enabled) } },
                    testTag = "badusb_guard_toggle"
                )
                DmsToggleRow(
                    title = "Auto-Lock Vault on Suspicious HID / Burst",
                    subtitle = "ON: Level 1 vault lock + alert + swallow in-app burst. OFF: alert & audit log only.",
                    checked = state.policy.badUsbAutoLockEnabled,
                    onCheckedChange = { enabled -> onUpdatePolicy { it.copy(badUsbAutoLockEnabled = enabled) } },
                    enabled = state.policy.badUsbGuardEnabled,
                    testTag = "badusb_autolock_toggle"
                )

                DmsDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ATTACHED USB & KEYBOARD HARDWARE (${state.connectedHardwareDevices.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = DmsTextMuted
                    )
                    OutlinedButton(
                        onClick = onRefreshAssessment,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsBorder),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .testTag("badusb_scan_hw_button")
                    ) {
                        Text("SCAN", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                if (state.connectedHardwareDevices.isEmpty()) {
                    Text(
                        text = "No external USB peripherals or hardware keyboards currently attached.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DmsTextSecondary
                    )
                } else {
                    state.connectedHardwareDevices.forEach { hw ->
                        val badgeTone = when (hw.threatClass) {
                            UsbHidThreatClass.COMPOSITE_AUDIO_HID_SPOOF -> BadgeTone.CRIMSON
                            UsbHidThreatClass.UNTRUSTED_HID_KEYBOARD -> BadgeTone.AMBER
                            UsbHidThreatClass.TRUSTED_HARDWARE, UsbHidThreatClass.BENIGN_AUDIO -> BadgeTone.EMERALD
                            UsbHidThreatClass.BENIGN_OTHER -> BadgeTone.NEUTRAL
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = hw.label,
                                    color = DmsTextPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${hw.deviceIdKey} · ${hw.interfaceSummary}",
                                    color = if (hw.threatClass == UsbHidThreatClass.COMPOSITE_AUDIO_HID_SPOOF) DmsCrimson else DmsTextMuted,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusBadge(text = hw.threatClass.code, tone = badgeTone)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (hw.isTrusted) {
                                OutlinedButton(
                                    onClick = { onRevokeTrustedUsbDevice(hw.deviceIdKey) },
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, DmsBorder),
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                ) {
                                    Text("REVOKE TRUST", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onTrustUsbDevice(hw.deviceIdKey) },
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, DmsEmerald.copy(alpha = 0.7f)),
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                ) {
                                    Text("TRUST DEVICE", color = DmsEmerald, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }

                if (state.policy.trustedUsbDeviceIds.isNotEmpty()) {
                    DmsDivider()
                    Text(
                        text = "ALLOWLISTED HARDWARE IDS (${state.policy.trustedUsbDeviceIds.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = DmsTextMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    state.policy.trustedUsbDeviceIds.sorted().forEach { trustedId ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = trustedId,
                                color = DmsEmerald,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp
                            )
                            TextButton(
                                onClick = { onRevokeTrustedUsbDevice(trustedId) },
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            ) {
                                Text("REMOVE", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                DmsNoticeBanner(
                    icon = Icons.Outlined.Info,
                    title = "HONEST ANDROID BOUNDARY",
                    body = "DMS protects itself by inspecting USB interfaces, swallowing automated hardware keystroke bursts inside DMS, and locking the vault. Non-root Android apps cannot block USB keystrokes sent to other apps or the system lock screen.",
                    tone = BadgeTone.NEUTRAL
                )
            }
        }

        // Device Security Assessment Section
        item(key = "assessment_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Device Security Assessment",
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onRefreshAssessment,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DmsBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("monitoring_rescan_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Re-scan device posture", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("RE-SCAN", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                }
            }
        }

        items(state.securityChecks, key = { it.id }) { check ->
            val tone = when (check.badge) {
                AssessmentBadge.VERIFIED -> BadgeTone.EMERALD
                AssessmentBadge.WARNING -> BadgeTone.AMBER
                AssessmentBadge.RESTRICTED_BY_OS -> BadgeTone.NEUTRAL
            }
            DmsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = check.title,
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge(text = check.badge.label, tone = tone)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = check.value,
                    color = when (check.badge) {
                        AssessmentBadge.VERIFIED -> DmsEmerald
                        AssessmentBadge.WARNING -> DmsAmber
                        AssessmentBadge.RESTRICTED_BY_OS -> DmsTextSecondary
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = check.detail,
                    color = DmsTextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }

    if (showCustomAirplaneDialog) {
        AlertDialog(
            onDismissRequest = { showCustomAirplaneDialog = false },
            containerColor = DmsSurface,
            shape = RoundedCornerShape(8.dp),
            title = {
                Text(
                    text = "CUSTOM AIRPLANE THRESHOLD",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            },
            text = {
                OutlinedTextField(
                    value = customMinutesInput,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 6) customMinutesInput = it },
                    label = { Text("Minutes (1 – 10080)", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DmsEmerald,
                        unfocusedBorderColor = DmsBorder,
                        focusedTextColor = DmsTextPrimary,
                        unfocusedTextColor = DmsTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("airplane_custom_minutes_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = customMinutesInput.toLongOrNull()?.coerceIn(1L, 10_080L) ?: 15L
                        onUpdatePolicy { it.copy(airplaneThresholdMinutes = parsed) }
                        showCustomAirplaneDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DmsEmerald, contentColor = DmsPureBlack),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("SAVE", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomAirplaneDialog = false }) {
                    Text("CANCEL", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        )
    }
}
