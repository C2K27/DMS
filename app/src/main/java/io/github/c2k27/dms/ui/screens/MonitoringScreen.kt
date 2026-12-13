package io.github.c2k27.dms.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.DmsToggleRow
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.components.dmsTextFieldColors
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsHairline
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.IbmPlexMonoFontFamily
import io.github.c2k27.dms.ui.theme.IbmPlexSansFontFamily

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
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Live Offline Signal Engine Header & Panel
        item(key = "live_signals_card") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "OFFLINE SIGNAL ENGINE",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsTextMuted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Device Signals",
                            style = MaterialTheme.typography.headlineMedium,
                            color = DmsTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    StatusBadge(
                        text = if (state.policy.monitoringServiceEnabled) "ACTIVE" else "WORKMANAGER ONLY",
                        tone = if (state.policy.monitoringServiceEnabled) BadgeTone.EMERALD else BadgeTone.AMBER,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                DmsCard {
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
                        label = "Airplane mode state",
                        value = if (state.isAirplaneModeActiveNow) "ACTIVE" else "OFF",
                        valueColor = if (state.isAirplaneModeActiveNow) DmsAmber else DmsEmerald
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "USB debugging (ADB)",
                        value = if (state.isAdbEnabledNow) "ENABLED" else "DISABLED",
                        valueColor = if (state.isAdbEnabledNow) DmsAmber else DmsEmerald
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "Evaluated risk posture",
                        value = state.policy.currentRiskLevel.code
                    )
                }
            }
        }

        // 2. Airplane Mode Protection
        item(key = "airplane_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            text = "Airplane Mode Guard",
                            style = MaterialTheme.typography.titleMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.airplaneProtectionEnabled) "${state.policy.airplaneThresholdMinutes}M" else "OFF",
                        tone = if (state.policy.airplaneProtectionEnabled) BadgeTone.EMERALD else BadgeTone.NEUTRAL
                    )
                }

                DmsCard {
                    DmsToggleRow(
                        title = "Enable Airplane Mode Threshold",
                        subtitle = "Triggers selected Level 1 protections after continuous airplane mode duration",
                        checked = state.policy.airplaneProtectionEnabled,
                        onCheckedChange = { enabled ->
                            onUpdatePolicy { it.copy(airplaneProtectionEnabled = enabled) }
                        },
                        testTag = "airplane_protection_toggle"
                    )

                    DmsDivider()
                    Text(
                        text = "DURATION THRESHOLD",
                        style = MaterialTheme.typography.labelSmall,
                        color = DmsTextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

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
                    Spacer(modifier = Modifier.height(6.dp))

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
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    DmsNoticeBanner(
                        icon = Icons.Outlined.Info,
                        title = "SAFETY INVARIANT",
                        body = "Airplane mode alone never triggers full-device wipe or cryptographic key erasure. It executes reversible Level 1 containment only.",
                        tone = BadgeTone.NEUTRAL
                    )
                }
            }
        }

        // 3. USB Connection Protection
        item(key = "usb_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Usb,
                            contentDescription = "USB connection protection",
                            tint = DmsTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "USB Connection Guard",
                            style = MaterialTheme.typography.titleMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.usbProtectionEnabled) "ARMED" else "OFF",
                        tone = if (state.policy.usbProtectionEnabled) BadgeTone.EMERALD else BadgeTone.NEUTRAL
                    )
                }

                DmsCard {
                    DmsToggleRow(
                        title = "Enable USB & ADB Monitoring",
                        subtitle = "Distinguishes charging-only cables from USB computer/host data links",
                        checked = state.policy.usbProtectionEnabled,
                        onCheckedChange = { enabled -> onUpdatePolicy { it.copy(usbProtectionEnabled = enabled) } },
                        testTag = "usb_protection_toggle"
                    )
                    DmsDivider()
                    DmsToggleRow(
                        title = "Ignore Ordinary Wall / Wireless Charging",
                        subtitle = "AC and wireless charging never trigger security alerts or vault lockdowns",
                        checked = state.policy.ignoreChargingOnly,
                        onCheckedChange = { enabled -> onUpdatePolicy { it.copy(ignoreChargingOnly = enabled) } },
                        enabled = state.policy.usbProtectionEnabled,
                        testTag = "usb_ignore_charging_toggle"
                    )
                    DmsDivider()
                    DmsToggleRow(
                        title = "Alert on USB Data / Computer Host",
                        subtitle = "Generates local alert when MTP, PTP, ADB, or USB host profile attaches",
                        checked = state.policy.alertOnUsbDataConnection,
                        onCheckedChange = { enabled -> onUpdatePolicy { it.copy(alertOnUsbDataConnection = enabled) } },
                        enabled = state.policy.usbProtectionEnabled,
                        testTag = "usb_alert_data_toggle"
                    )
                    DmsDivider()
                    DmsToggleRow(
                        title = "Auto-Lock Vault on USB Data Host",
                        subtitle = "Immediately locks vault and zeroes RAM keys upon computer data connection",
                        checked = state.policy.lockOnUsbDataConnection,
                        onCheckedChange = { enabled -> onUpdatePolicy { it.copy(lockOnUsbDataConnection = enabled) } },
                        enabled = state.policy.usbProtectionEnabled,
                        testTag = "usb_lock_data_toggle"
                    )
                    DmsDivider()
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
        }

        // 4. BadUSB / Rubber Ducky & Spoofed USB HID Defense
        item(key = "badusb_hid_guard_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Keyboard,
                            contentDescription = "BadUSB HID guard",
                            tint = DmsTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "BadUSB & Spoofed HID",
                            style = MaterialTheme.typography.titleMedium,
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

                DmsCard {
                    DmsToggleRow(
                        title = "Detect Spoofed Headphone & USB Keyboards",
                        subtitle = "Inspects USB interface classes for Audio+HID keyboard spoofs, untrusted external keyboards, and automated keystroke injection bursts. Normal audio-only headphones and software keyboards are ignored.",
                        checked = state.policy.badUsbGuardEnabled,
                        onCheckedChange = { enabled -> onUpdatePolicy { it.copy(badUsbGuardEnabled = enabled) } },
                        testTag = "badusb_guard_toggle"
                    )
                    DmsDivider()
                    DmsToggleRow(
                        title = "Auto-Lock Vault on Suspicious HID / Burst",
                        subtitle = "ON: Level 1 vault lock, alert, and swallow in-app burst. OFF: alert and audit log only.",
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
                            text = "ATTACHED HARDWARE (${state.connectedHardwareDevices.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = DmsTextMuted
                        )
                        TextButton(
                            onClick = onRefreshAssessment,
                            modifier = Modifier.testTag("badusb_scan_hw_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Scan attached USB hardware",
                                tint = DmsTextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Scan",
                                color = DmsTextPrimary,
                                fontFamily = IbmPlexSansFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    if (state.connectedHardwareDevices.isEmpty()) {
                        Text(
                            text = "No external USB peripherals or hardware keyboards currently attached.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DmsTextSecondary
                        )
                    } else {
                        state.connectedHardwareDevices.forEachIndexed { idx, hw ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    thickness = 0.75.dp,
                                    color = DmsHairline
                                )
                            }
                            val badgeTone = when (hw.threatClass) {
                                UsbHidThreatClass.COMPOSITE_AUDIO_HID_SPOOF -> BadgeTone.CRIMSON
                                UsbHidThreatClass.UNTRUSTED_HID_KEYBOARD -> BadgeTone.AMBER
                                UsbHidThreatClass.TRUSTED_HARDWARE, UsbHidThreatClass.BENIGN_AUDIO -> BadgeTone.EMERALD
                                UsbHidThreatClass.BENIGN_OTHER -> BadgeTone.NEUTRAL
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = hw.label,
                                        color = DmsTextPrimary,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${hw.deviceIdKey}  ·  ${hw.interfaceSummary}",
                                        color = if (hw.threatClass == UsbHidThreatClass.COMPOSITE_AUDIO_HID_SPOOF) DmsCrimson else DmsTextMuted,
                                        fontFamily = IbmPlexMonoFontFamily,
                                        fontSize = 10.5.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusBadge(text = hw.threatClass.code, tone = badgeTone)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                if (hw.isTrusted) {
                                    DmsSecondaryButton(
                                        text = "Revoke Trust",
                                        onClick = { onRevokeTrustedUsbDevice(hw.deviceIdKey) }
                                    )
                                } else {
                                    DmsSecondaryButton(
                                        text = "Trust Device",
                                        accentTextColor = DmsEmerald,
                                        borderColor = DmsEmerald.copy(alpha = 0.45f),
                                        onClick = { onTrustUsbDevice(hw.deviceIdKey) }
                                    )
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
                        Spacer(modifier = Modifier.height(6.dp))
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
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 11.5.sp
                                )
                                TextButton(
                                    onClick = { onRevokeTrustedUsbDevice(trustedId) },
                                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                ) {
                                    Text(
                                        text = "Remove",
                                        color = DmsTextSecondary,
                                        fontFamily = IbmPlexSansFontFamily,
                                        fontSize = 12.5.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    DmsNoticeBanner(
                        icon = Icons.Outlined.Info,
                        title = "ANDROID PLATFORM BOUNDARY",
                        body = "DMS protects itself by inspecting USB interfaces, swallowing automated hardware keystroke bursts inside DMS, and locking the vault. Non-root Android apps cannot block USB keystrokes sent to other apps or the system lock screen.",
                        tone = BadgeTone.NEUTRAL
                    )
                }
            }
        }

        // 5. Consolidated Single-Panel Hairline-Divided Device Security Assessment
        item(key = "assessment_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Device Security Assessment",
                        style = MaterialTheme.typography.titleMedium,
                        color = DmsTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRefreshAssessment,
                        modifier = Modifier.testTag("monitoring_rescan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Re-scan device posture",
                            tint = DmsTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Re-scan",
                            color = DmsTextPrimary,
                            fontFamily = IbmPlexSansFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }
                }

                DmsCard {
                    state.securityChecks.forEachIndexed { idx, check ->
                        if (idx > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 12.dp),
                                thickness = 0.75.dp,
                                color = DmsHairline
                            )
                        }
                        val tone = when (check.badge) {
                            AssessmentBadge.VERIFIED -> BadgeTone.EMERALD
                            AssessmentBadge.WARNING -> BadgeTone.AMBER
                            AssessmentBadge.RESTRICTED_BY_OS -> BadgeTone.NEUTRAL
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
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
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = check.value,
                                color = when (check.badge) {
                                    AssessmentBadge.VERIFIED -> DmsEmerald
                                    AssessmentBadge.WARNING -> DmsAmber
                                    AssessmentBadge.RESTRICTED_BY_OS -> DmsTextSecondary
                                },
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = check.detail,
                                color = DmsTextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomAirplaneDialog) {
        AlertDialog(
            onDismissRequest = { showCustomAirplaneDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Custom Airplane Threshold",
                    style = MaterialTheme.typography.titleLarge,
                    color = DmsTextPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = customMinutesInput,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 6) customMinutesInput = it },
                    label = { Text("Minutes (1-10080)", fontFamily = IbmPlexSansFontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("airplane_custom_minutes_input")
                )
            },
            confirmButton = {
                DmsPrimaryButton(
                    text = "Save",
                    onClick = {
                        val parsed = customMinutesInput.toLongOrNull()?.coerceIn(1L, 10_080L) ?: 15L
                        onUpdatePolicy { it.copy(airplaneThresholdMinutes = parsed) }
                        showCustomAirplaneDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showCustomAirplaneDialog = false }) {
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
