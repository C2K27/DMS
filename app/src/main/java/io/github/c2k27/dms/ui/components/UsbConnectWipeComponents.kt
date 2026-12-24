package io.github.c2k27.dms.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.protection.UsbWipePolicyEvaluator
import io.github.c2k27.dms.core.storage.UsbWipeTarget
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.theme.DmsAmber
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

/**
 * Shared opt-in USB-Connect Wipe rule panel rendered in both Protection and Settings.
 * Enforces explicit "ARM USB WIPE" confirmation, Wipe Target selection, USB Grace Delay presets,
 * Trusted Port / Charger Filter, Fallback Wipe Queue visibility, and Android OS limits disclosure.
 */
@Composable
fun UsbConnectWipeSection(
    state: DmsUiState,
    tagPrefix: String,
    onArmUsbConnectWipe: () -> Unit,
    onDisarmUsbConnectWipe: () -> Unit,
    onSetUsbWipeTarget: (UsbWipeTarget) -> Unit,
    onSetUsbWipeGraceDelay: (Int) -> Unit,
    onSetUsbWipeTrustedPortFilter: (Boolean) -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showArmDialog by remember { mutableStateOf(false) }
    var showOsLimits by remember { mutableStateOf(false) }

    val policy = state.policy
    val isArmed = policy.usbConnectWipeEnabled
    val isDeviceResetTarget = policy.usbWipeTarget == UsbWipeTarget.FULL_DEVICE_RESET

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Usb,
                    contentDescription = null,
                    tint = if (isArmed) DmsCrimson else DmsAmber,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "USB-Connect Wipe",
                    style = MaterialTheme.typography.titleMedium,
                    color = DmsTextPrimary
                )
            }
            StatusBadge(
                text = if (isArmed) "ARMED · ${policy.usbWipeTarget.shortBadge}" else "OFF",
                tone = if (isArmed) BadgeTone.CRIMSON else BadgeTone.NEUTRAL,
                modifier = Modifier.testTag("${tagPrefix}_usb_wipe_status_badge")
            )
        }

        DmsCard(
            borderColor = if (isArmed) DmsCrimson.copy(alpha = 0.45f) else DmsHairline
        ) {
            DmsToggleRow(
                title = "USB-Connect Wipe (Opt-In)",
                subtitle = "OFF by default. While vault is locked or screen is off, wipes data if an untrusted USB data host, ADB, or USB keyboard connects.",
                checked = isArmed,
                onCheckedChange = { enable ->
                    if (enable) {
                        showArmDialog = true
                    } else {
                        onDisarmUsbConnectWipe()
                    }
                },
                accentColor = DmsCrimson,
                testTag = "${tagPrefix}_usb_wipe_toggle"
            )

            if (state.usbWipeGraceRemainingMs > 0L && isArmed) {
                Spacer(modifier = Modifier.height(10.dp))
                DmsNoticeBanner(
                    icon = Icons.Filled.Warning,
                    title = "GRACE COUNTDOWN ACTIVE: ${DmsFormatters.formatCountdown(state.usbWipeGraceRemainingMs)}",
                    body = "Unlock the Vault with your primary PIN or biometrics before time runs out to cancel.",
                    tone = BadgeTone.CRIMSON
                )
            } else if (state.hasPendingFallbackUsbWipe && isArmed) {
                Spacer(modifier = Modifier.height(10.dp))
                DmsNoticeBanner(
                    icon = Icons.Filled.Warning,
                    title = "FALLBACK WIPE QUEUED",
                    body = "A pending USB wipe is stored in Device Protected Storage and will run automatically on expiry.",
                    tone = BadgeTone.CRIMSON
                )
            }

            DmsDivider()

            // Wipe Target Selector
            Text(
                text = "WIPE TARGET",
                style = MaterialTheme.typography.labelSmall,
                color = DmsTextMuted
            )
            Spacer(modifier = Modifier.height(8.dp))

            UsbWipeTargetOptionCard(
                title = "App Vault Only",
                badge = "ZERO-TRACE",
                description = UsbWipeTarget.APP_VAULT_ONLY.summary,
                selected = !isDeviceResetTarget,
                accentColor = DmsEmerald,
                onClick = { onSetUsbWipeTarget(UsbWipeTarget.APP_VAULT_ONLY) },
                testTag = "${tagPrefix}_usb_wipe_target_vault"
            )
            Spacer(modifier = Modifier.height(8.dp))
            UsbWipeTargetOptionCard(
                title = "Full Device Reset",
                badge = if (state.isDeviceAdminActive || state.isDeviceOwner) "ADMIN ACTIVE" else "NEEDS ADMIN",
                description = UsbWipeTarget.FULL_DEVICE_RESET.summary,
                selected = isDeviceResetTarget,
                accentColor = DmsCrimson,
                onClick = { onSetUsbWipeTarget(UsbWipeTarget.FULL_DEVICE_RESET) },
                testTag = "${tagPrefix}_usb_wipe_target_device"
            )

            if (isDeviceResetTarget && !state.isDeviceAdminActive && !state.isDeviceOwner) {
                Spacer(modifier = Modifier.height(8.dp))
                DmsSecondaryButton(
                    text = "Enable Device Admin for Full Reset",
                    icon = Icons.Outlined.AdminPanelSettings,
                    accentTextColor = DmsAmber,
                    borderColor = DmsAmber.copy(alpha = 0.45f),
                    onClick = onRequestDeviceAdmin,
                    testTag = "${tagPrefix}_usb_wipe_enable_admin_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            DmsDivider()

            // USB Grace Delay Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "USB GRACE DELAY",
                    style = MaterialTheme.typography.labelSmall,
                    color = DmsTextMuted
                )
                Text(
                    text = if (policy.usbWipeGraceDelaySeconds == 0) {
                        "Immediate (0s)"
                    } else {
                        "${policy.usbWipeGraceDelaySeconds}s to cancel"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (policy.usbWipeGraceDelaySeconds == 0) DmsCrimson else DmsEmerald
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Gives you time to unlock DMS with your primary PIN or biometrics after an accidental plug before erasure runs.",
                style = MaterialTheme.typography.bodySmall,
                color = DmsTextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UsbWipePolicyEvaluator.GRACE_DELAY_PRESETS_SECONDS.forEach { seconds ->
                    val label = if (seconds == 0) "0s" else "${seconds}s"
                    DmsChip(
                        label = label,
                        selected = policy.usbWipeGraceDelaySeconds == seconds,
                        onClick = { onSetUsbWipeGraceDelay(seconds) },
                        testTag = "${tagPrefix}_usb_wipe_delay_${seconds}s",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            DmsDivider()

            // Trusted Port / Charger Filter
            val allowlistNote = if (policy.trustedUsbDeviceIds.isEmpty()) {
                "Allowlist trusted USB IDs in Settings -> Advanced Tools."
            } else {
                "${policy.trustedUsbDeviceIds.size} allowlisted USB device(s) ignored."
            }
            DmsToggleRow(
                title = "Trusted Port & Charger Filter",
                subtitle = "Recommended ON. Triggers only on USB data hosts, ADB, or untrusted USB HID keyboards. Wall chargers and USB-C audio headphones are ignored. $allowlistNote",
                checked = policy.usbWipeTrustedPortFilterEnabled,
                onCheckedChange = onSetUsbWipeTrustedPortFilter,
                accentColor = DmsEmerald,
                testTag = "${tagPrefix}_usb_wipe_trusted_filter_toggle"
            )

            DmsDivider()

            // Fallback Wipe Queue & Android OS Limits disclosure
            DmsKeyValueRow(
                label = "Fallback Wipe Queue",
                value = if (state.hasPendingFallbackUsbWipe) "PENDING" else "READY (DIRECT BOOT)",
                valueColor = if (state.hasPendingFallbackUsbWipe) DmsCrimson else DmsEmerald
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "If a USB attach arrives during deep sleep or Direct Boot, or if a phone maker blocks factory reset, DMS queues and runs the zero-trace vault wipe on next wake or unlock.",
                style = MaterialTheme.typography.bodySmall,
                color = DmsTextSecondary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DmsSurfaceRecessed)
                    .border(0.75.dp, DmsHairline, RoundedCornerShape(10.dp))
                    .clickable { showOsLimits = !showOsLimits }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("${tagPrefix}_usb_wipe_os_limits_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = DmsAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Android Security Limits & Trade-Offs",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = DmsTextPrimary
                    )
                }
                Icon(
                    imageVector = if (showOsLimits) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (showOsLimits) "Hide Android security limits" else "Show Android security limits",
                    tint = DmsTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(
                visible = showOsLimits,
                enter = expandVertically(spring()) + fadeIn(),
                exit = shrinkVertically(spring()) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DmsNoticeBanner(
                        icon = Icons.Outlined.Info,
                        title = "ANDROID OS LIMITS",
                        body = "1. Kernel USB enumeration happens before user-space apps receive USB broadcasts, so no app can block low-level USB enumeration before a wipe starts.\n" +
                            "2. Full Device Reset depends on active Device Admin / policy permissions and can be restricted by phone makers or MDM profiles. DMS falls back immediately to zero-trace App Vault wipe whenever factory reset is blocked.\n" +
                            "3. Zero-trace vault wipes also remove wipe logs, which maximizes deniability but hides accidental resets or tampering from you later.",
                        tone = BadgeTone.AMBER,
                        modifier = Modifier.testTag("${tagPrefix}_usb_wipe_os_limits_banner")
                    )
                }
            }
        }
    }

    if (showArmDialog) {
        ArmUsbConnectWipeDialog(
            target = policy.usbWipeTarget,
            graceDelaySeconds = policy.usbWipeGraceDelaySeconds,
            trustedPortFilterEnabled = policy.usbWipeTrustedPortFilterEnabled,
            hasRecentBackup = policy.isBackupRecent,
            isDeviceAdminActive = state.isDeviceAdminActive || state.isDeviceOwner,
            onDismiss = { showArmDialog = false },
            onConfirmArm = {
                showArmDialog = false
                onArmUsbConnectWipe()
            }
        )
    }
}

@Composable
private fun UsbWipeTargetOptionCard(
    title: String,
    badge: String,
    description: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val borderColor = if (selected) accentColor.copy(alpha = 0.72f) else DmsHairline
    val bgColor = if (selected) accentColor.copy(alpha = 0.10f) else DmsSurfaceRecessed
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(if (selected) 1.25.dp else 0.75.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = if (selected) accentColor else DmsTextPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            StatusBadge(
                text = badge,
                tone = when {
                    selected && accentColor == DmsCrimson -> BadgeTone.CRIMSON
                    selected -> BadgeTone.EMERALD
                    else -> BadgeTone.NEUTRAL
                }
            )
        }
        Text(
            text = description,
            color = DmsTextSecondary,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
fun ArmUsbConnectWipeDialog(
    target: UsbWipeTarget,
    graceDelaySeconds: Int,
    trustedPortFilterEnabled: Boolean,
    hasRecentBackup: Boolean,
    isDeviceAdminActive: Boolean,
    onDismiss: () -> Unit,
    onConfirmArm: () -> Unit
) {
    var phraseInput by remember { mutableStateOf("") }
    val phraseMatches = phraseInput.trim() == UsbWipePolicyEvaluator.ARM_CONFIRMATION_PHRASE

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DmsSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Arm USB-Connect Wipe?",
                style = MaterialTheme.typography.titleLarge,
                color = DmsCrimson
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DmsNoticeBanner(
                    icon = Icons.Filled.Warning,
                    title = "FALSE-TRIGGER WARNING",
                    body = "Car infotainment ports, shared charging cables, USB-C hubs, and smart power banks often negotiate USB data links. Plugging into one while your vault is locked or screen is off will trigger this wipe rule.",
                    tone = BadgeTone.CRIMSON,
                    modifier = Modifier.testTag("usb_wipe_arm_false_trigger_warning")
                )

                if (!hasRecentBackup) {
                    DmsNoticeBanner(
                        icon = Icons.Filled.Warning,
                        title = "NO RECENT BACKUP",
                        body = "Export and verify an offline .dmsvault backup before arming automatic USB erasure.",
                        tone = BadgeTone.AMBER
                    )
                }

                Text(
                    text = buildString {
                        append("Target: ${target.label}. ")
                        if (target == UsbWipeTarget.FULL_DEVICE_RESET && !isDeviceAdminActive) {
                            append("Device Admin is currently OFF, so DMS will fall back immediately to zero-trace App Vault wipe until enabled. ")
                        }
                        append(
                            if (graceDelaySeconds == 0) {
                                "Grace delay: 0s (immediate wipe with no cancel window). "
                            } else {
                                "Grace delay: ${graceDelaySeconds}s (unlock with primary PIN or biometrics before expiry to cancel). "
                            }
                        )
                        append(
                            if (trustedPortFilterEnabled) {
                                "Trusted Port Filter: ON (data hosts, ADB, and untrusted USB HID only). "
                            } else {
                                "Trusted Port Filter: OFF (includes USB chargers). "
                            }
                        )
                        append("Active only while vault is locked or screen is off.")
                    },
                    color = DmsTextPrimary,
                    style = MaterialTheme.typography.bodySmall
                )

                DmsNoticeBanner(
                    icon = Icons.Outlined.Info,
                    title = "ANDROID LIMITS & ZERO-TRACE NOTE",
                    body = "User-space apps cannot block kernel USB enumeration before a wipe runs. Zero-trace vault wipes also delete activity logs, hiding accidental triggers later.",
                    tone = BadgeTone.AMBER
                )

                OutlinedTextField(
                    value = phraseInput,
                    onValueChange = { phraseInput = it.uppercase() },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    label = { Text("Type ARM USB WIPE to confirm", fontFamily = IbmPlexSansFontFamily) },
                    placeholder = { Text("ARM USB WIPE", fontFamily = IbmPlexMonoFontFamily) },
                    colors = dmsTextFieldColors(focusedBorderColor = DmsCrimson),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("usb_wipe_arm_phrase_input")
                )
            }
        },
        confirmButton = {
            DmsDestructiveButton(
                text = "Arm USB Wipe",
                filled = true,
                enabled = phraseMatches,
                onClick = onConfirmArm,
                testTag = "usb_wipe_arm_confirm_button"
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(
                    text = "Cancel",
                    color = DmsTextSecondary,
                    fontFamily = IbmPlexSansFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
            }
        }
    )
}
