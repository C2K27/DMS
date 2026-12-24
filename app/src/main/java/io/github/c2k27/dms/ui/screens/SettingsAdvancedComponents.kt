package io.github.c2k27.dms.ui.screens

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.SyncLock
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.monitor.AssessmentBadge
import io.github.c2k27.dms.core.monitor.UsbHidThreatClass
import io.github.c2k27.dms.core.protection.DuressShakeDetector
import io.github.c2k27.dms.core.protection.ShakeSampleOutcome
import io.github.c2k27.dms.core.protection.StealthMultiTapDetector
import io.github.c2k27.dms.core.storage.RiskLevel
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.DmsViewModel
import kotlinx.coroutines.delay
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsDestructiveButton
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsLogoMark
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.components.dmsTextFieldColors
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

@Composable
fun ArmDuressGestureDialog(
    gestureTitle: String,
    gestureExplanation: String,
    hasRecentBackup: Boolean,
    onDismiss: () -> Unit,
    onConfirmArm: () -> Unit
) {
    var phrase by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DmsSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Arm $gestureTitle?",
                color = DmsCrimson,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!hasRecentBackup) {
                    DmsNoticeBanner(
                        icon = Icons.Filled.Warning,
                        title = "NO RECENT BACKUP",
                        body = "Save an offline backup before arming instant wipe gestures.",
                        tone = BadgeTone.CRIMSON
                    )
                }
                Text(
                    text = gestureExplanation,
                    color = DmsTextPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "When triggered, DMS immediately destroys all local encryption keys, wipes files, logs, alerts, and timers, keeps your primary PIN, and opens a clean empty vault with zero warnings.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                DmsNoticeBanner(
                    icon = Icons.Outlined.Info,
                    title = "ZERO-TRACE LOG TRADE-OFF",
                    body = "Removing all wipe logs protects plausible deniability, but also hides tampering or accidental resets from you later.",
                    tone = BadgeTone.AMBER
                )
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it.uppercase() },
                    label = { Text("Type ARM DURESS to confirm", fontFamily = IbmPlexSansFontFamily) },
                    placeholder = { Text("ARM DURESS", fontFamily = IbmPlexMonoFontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = dmsTextFieldColors(focusedBorderColor = DmsCrimson),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_arm_duress_confirm_input")
                )
            }
        },
        confirmButton = {
            DmsDestructiveButton(
                text = "Arm Gesture",
                filled = true,
                enabled = phrase.trim() == "ARM DURESS",
                onClick = onConfirmArm,
                testTag = "settings_arm_duress_confirm_button"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily)
            }
        }
    )
}

@Composable
fun DuressDryRunTestDialog(
    onSetDryRunActive: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tapDetector = remember { StealthMultiTapDetector() }
    val shakeDetector = remember { DuressShakeDetector() }

    var tapCount by remember { mutableIntStateOf(0) }
    var tapTriggered by remember { mutableStateOf(false) }
    var shakeCount by remember { mutableIntStateOf(0) }
    var shakeSecondGateExpiresAt by remember { mutableLongStateOf(0L) }
    var shakeSecondGateCompleted by remember { mutableStateOf(false) }
    var lastMotionNote by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(shakeSecondGateExpiresAt) {
        if (shakeSecondGateExpiresAt > 0L) {
            val remaining = (shakeSecondGateExpiresAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            delay(remaining)
            if (shakeSecondGateExpiresAt > 0L && !shakeSecondGateCompleted) {
                shakeSecondGateExpiresAt = 0L
                shakeCount = 0
                lastMotionNote = "Second gate expired without emblem tap (no wipe)."
            }
        }
    }

    DisposableEffect(Unit) {
        onSetDryRunActive(true)
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val now = SystemClock.elapsedRealtime()
                when (
                    val outcome = shakeDetector.recordAccelerationDetailed(
                        ax = event.values[0],
                        ay = event.values[1],
                        az = event.values[2],
                        timestampMillis = now
                    )
                ) {
                    is ShakeSampleOutcome.Triggered -> {
                        shakeCount = DuressShakeDetector.DEFAULT_REQUIRED_PEAKS
                        shakeSecondGateCompleted = false
                        shakeSecondGateExpiresAt = now + DmsViewModel.SHAKE_SECOND_GATE_WINDOW_MS
                        lastMotionNote = "Step 1 complete! Tap the emblem above within 5s to complete Step 2."
                    }
                    is ShakeSampleOutcome.PeakRecorded -> {
                        if (shakeSecondGateExpiresAt == 0L && !shakeSecondGateCompleted) {
                            shakeCount = outcome.count
                            lastMotionNote = null
                        }
                    }
                    is ShakeSampleOutcome.DropSuppressed -> {
                        shakeCount = 0
                        lastMotionNote = "Drop or hard shock detected and ignored."
                    }
                    is ShakeSampleOutcome.SameDirectionRejected -> {
                        lastMotionNote = "One-way bump ignored (shake back and forth)."
                    }
                    is ShakeSampleOutcome.Ignored -> {
                        if (shakeSecondGateExpiresAt == 0L && !shakeSecondGateCompleted) {
                            shakeCount = shakeDetector.currentPeakCount(now)
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (sensorManager != null && accelerometer != null) {
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
            onSetDryRunActive(false)
        }
    }

    val isSecondGateArmed = shakeSecondGateExpiresAt > 0L && !shakeSecondGateCompleted

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DmsSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Practice Stealth Gestures",
                style = MaterialTheme.typography.titleLarge,
                color = DmsTextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Isolated dry-run mode. Live sensors and wipe triggers are completely disabled while this window is open, so nothing can be erased.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )

                // Emblem Practice Pad (serves both 7-tap practice AND shake second-gate practice)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(DmsSurfaceRecessed)
                        .border(
                            0.75.dp,
                            when {
                                tapTriggered || shakeSecondGateCompleted -> DmsEmerald.copy(alpha = 0.55f)
                                isSecondGateArmed -> DmsAmber.copy(alpha = 0.65f)
                                else -> DmsHairline
                            },
                            RoundedCornerShape(12.dp)
                        )
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(DmsSurfaceElevated)
                            .clickable {
                                val now = SystemClock.elapsedRealtime()
                                if (shakeSecondGateExpiresAt > now) {
                                    shakeSecondGateExpiresAt = 0L
                                    shakeSecondGateCompleted = true
                                    lastMotionNote = "2-step Shake + Tap confirmed (DRY RUN ONLY)."
                                } else {
                                    val fired = tapDetector.recordTap(now)
                                    if (fired) {
                                        tapTriggered = true
                                        tapCount = StealthMultiTapDetector.DEFAULT_REQUIRED_TAPS
                                    } else {
                                        tapTriggered = false
                                        tapCount = tapDetector.currentTapCount(now)
                                    }
                                }
                            }
                            .testTag("dry_run_tap_pad"),
                        contentAlignment = Alignment.Center
                    ) {
                        DmsLogoMark(size = 36.dp)
                    }
                    Text(
                        text = when {
                            isSecondGateArmed -> "SECOND GATE ARMED: TAP EMBLEM ONCE NOW"
                            tapTriggered -> "7-TAP DETECTED (DRY RUN ONLY)"
                            else -> "Tap emblem rapidly: $tapCount / ${StealthMultiTapDetector.DEFAULT_REQUIRED_TAPS}"
                        },
                        color = when {
                            isSecondGateArmed -> DmsAmber
                            tapTriggered -> DmsEmerald
                            else -> DmsTextPrimary
                        },
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Hardened Shake + Second-Gate Practice Readout
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(DmsSurfaceRecessed)
                        .border(
                            0.75.dp,
                            when {
                                shakeSecondGateCompleted -> DmsEmerald.copy(alpha = 0.55f)
                                isSecondGateArmed -> DmsAmber.copy(alpha = 0.65f)
                                else -> DmsHairline
                            },
                            RoundedCornerShape(12.dp)
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = when {
                            shakeSecondGateCompleted -> "SHAKE + TAP COMPLETED (DRY RUN ONLY)"
                            isSecondGateArmed -> "STEP 1 PASSED · TAP EMBLEM WITHIN 5S"
                            else -> "Shake back & forth 4x: $shakeCount / ${DuressShakeDetector.DEFAULT_REQUIRED_PEAKS}"
                        },
                        color = when {
                            shakeSecondGateCompleted -> DmsEmerald
                            isSecondGateArmed -> DmsAmber
                            else -> DmsTextPrimary
                        },
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = lastMotionNote
                            ?: "Requires 4 alternating shakes plus a lock-emblem tap within 5 seconds. Drops and one-way car bumps are filtered out.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            DmsPrimaryButton(
                text = "Done",
                onClick = onDismiss,
                testTag = "dry_run_done_button"
            )
        },
        dismissButton = {
            TextButton(
                onClick = {
                    tapDetector.reset()
                    shakeDetector.reset()
                    tapCount = 0
                    tapTriggered = false
                    shakeCount = 0
                    shakeSecondGateExpiresAt = 0L
                    shakeSecondGateCompleted = false
                    lastMotionNote = null
                }
            ) {
                Text("Reset", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily)
            }
        }
    )
}

@Composable
fun SettingsAdvancedDrawer(
    state: DmsUiState,
    onRotateMasterKeyClick: () -> Unit,
    onRefreshAssessment: () -> Unit,
    onTrustUsbDevice: (String) -> Unit,
    onRevokeTrustedUsbDevice: (String) -> Unit,
    onOpenSimulationScreen: () -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onOpenFactoryResetDialog: () -> Unit
) {
    val context = LocalContext.current
    val recentLogs = remember(state.auditRecords) {
        state.auditRecords.filterNot { it.isSimulated }.take(12)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // A. Security Activity Log
        DmsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = DmsTextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Security Activity Log", style = MaterialTheme.typography.titleSmall, color = DmsTextPrimary)
                }
                StatusBadge(text = "${recentLogs.size} EVENTS", tone = BadgeTone.NEUTRAL)
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (recentLogs.isEmpty()) {
                Text(
                    text = "No recent security events logged.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                recentLogs.forEachIndexed { idx, rec ->
                    if (idx > 0) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), thickness = 0.75.dp, color = DmsHairline)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = rec.eventCode,
                            color = DmsTextPrimary,
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            text = rec.riskLevel.code,
                            tone = when (rec.riskLevel) {
                                RiskLevel.LOW -> BadgeTone.EMERALD
                                RiskLevel.ELEVATED -> BadgeTone.AMBER
                                RiskLevel.HIGH -> BadgeTone.CRIMSON
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${DmsFormatters.formatShortTimestamp(rec.timestamp)} · ${rec.actionTaken}",
                        color = DmsTextMuted,
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 10.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            DmsNoticeBanner(
                icon = Icons.Outlined.Info,
                title = "ZERO-TRACE LOG TRADE-OFF",
                body = "Silent Wipe and stealth duress gestures clear this entire log with no wipe entry left behind. An empty log cannot tell the difference between a fresh install, tampering, or an accidental reset.",
                tone = BadgeTone.AMBER,
                modifier = Modifier.testTag("advanced_log_zero_trace_note")
            )
        }

        // B. Encryption Key Rotation
        DmsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = DmsEmerald, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Encryption Key Rotation", style = MaterialTheme.typography.titleSmall, color = DmsTextPrimary)
                }
                StatusBadge(text = "EPOCH v${state.policy.masterKeyEpoch}", tone = BadgeTone.EMERALD)
            }
            Spacer(modifier = Modifier.height(8.dp))
            DmsKeyValueRow(label = "Hardware storage", value = state.keyBackingType.label, valueColor = DmsEmerald)
            DmsDivider()
            DmsKeyValueRow(
                label = "Key fingerprint",
                value = state.policy.masterKeyFingerprint.take(16).ifBlank { "READY" }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Generates a fresh AndroidKeyStore master key, safely re-wraps all file keys, and deletes the old key without moving your files.",
                color = DmsTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(12.dp))
            DmsSecondaryButton(
                text = "Rotate Key to v${state.policy.masterKeyEpoch + 1}",
                icon = Icons.Outlined.SyncLock,
                accentTextColor = DmsEmerald,
                borderColor = DmsEmerald.copy(alpha = 0.45f),
                enabled = state.sessionActive && !state.isDecoySession && !state.isBusy,
                onClick = onRotateMasterKeyClick,
                testTag = "settings_rotate_master_key_button",
                modifier = Modifier.fillMaxWidth()
            )
        }

        // C. Connected USB Hardware & Device Security Check
        DmsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Usb, contentDescription = null, tint = DmsTextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("USB Hardware & Security Check", style = MaterialTheme.typography.titleSmall, color = DmsTextPrimary)
                }
                TextButton(
                    onClick = onRefreshAssessment,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("monitoring_rescan_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Scan hardware", tint = DmsTextSecondary, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Scan", color = DmsTextPrimary, fontFamily = IbmPlexSansFontFamily, fontSize = 13.sp)
                }
            }

            if (state.connectedHardwareDevices.isEmpty()) {
                Text(
                    text = "No external USB accessories or hardware keyboards connected.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                state.connectedHardwareDevices.forEachIndexed { idx, hw ->
                    if (idx > 0) DmsDivider()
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
                            Text(hw.label, style = MaterialTheme.typography.bodyMedium, color = DmsTextPrimary)
                            Text(hw.deviceIdKey, fontFamily = IbmPlexMonoFontFamily, fontSize = 10.5.sp, color = DmsTextMuted)
                        }
                        StatusBadge(text = hw.threatClass.code, tone = badgeTone)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (hw.isTrusted) {
                        DmsSecondaryButton(
                            text = "Remove Trust",
                            onClick = { onRevokeTrustedUsbDevice(hw.deviceIdKey) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        DmsSecondaryButton(
                            text = "Trust Accessory",
                            accentTextColor = DmsEmerald,
                            borderColor = DmsEmerald.copy(alpha = 0.45f),
                            onClick = { onTrustUsbDevice(hw.deviceIdKey) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (state.policy.trustedUsbDeviceIds.isNotEmpty()) {
                DmsDivider()
                Text("TRUSTED USB IDS", style = MaterialTheme.typography.labelSmall, color = DmsTextMuted)
                state.policy.trustedUsbDeviceIds.sorted().forEach { trustedId ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(trustedId, color = DmsEmerald, fontFamily = IbmPlexMonoFontFamily, fontSize = 11.sp)
                        TextButton(
                            onClick = { onRevokeTrustedUsbDevice(trustedId) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Remove", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily, fontSize = 12.5.sp)
                        }
                    }
                }
            }

            if (state.securityChecks.isNotEmpty()) {
                DmsDivider()
                state.securityChecks.forEachIndexed { idx, check ->
                    if (idx > 0) Spacer(modifier = Modifier.height(8.dp))
                    val tone = when (check.badge) {
                        AssessmentBadge.VERIFIED -> BadgeTone.EMERALD
                        AssessmentBadge.WARNING -> BadgeTone.AMBER
                        AssessmentBadge.RESTRICTED_BY_OS -> BadgeTone.NEUTRAL
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = check.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = DmsTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(text = check.badge.label, tone = tone)
                    }
                }
            }
        }

        // D. Safety Simulator
        DmsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Science, contentDescription = null, tint = DmsTextSecondary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Safety Rule Simulator", style = MaterialTheme.typography.titleSmall, color = DmsTextPrimary)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Test how DMS reacts to fake USB, airplane mode, or failed login events without touching your real vault.",
                color = DmsTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(12.dp))
            DmsSecondaryButton(
                text = "Open Simulator",
                icon = Icons.Outlined.Science,
                onClick = onOpenSimulationScreen,
                testTag = "settings_open_simulator_button",
                modifier = Modifier.fillMaxWidth()
            )
        }

        // E. Battery Reliability & Device Admin
        DmsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = DmsAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Device Admin & Battery", style = MaterialTheme.typography.titleSmall, color = DmsTextPrimary)
                }
                StatusBadge(
                    text = when {
                        state.isDeviceOwner -> "DEVICE OWNER"
                        state.isDeviceAdminActive -> "ADMIN ON"
                        else -> "STANDARD"
                    },
                    tone = if (state.isDeviceOwner || state.isDeviceAdminActive) BadgeTone.AMBER else BadgeTone.NEUTRAL
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Set DMS battery use to Unrestricted so Android does not pause your Dead Man's Switch timers while the screen is off. Optional Device Admin lets Emergency Lockdown turn off your screen immediately.",
                color = DmsTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(12.dp))
            DmsSecondaryButton(
                text = "Open Battery Settings",
                icon = Icons.Filled.BatteryChargingFull,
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
            Spacer(modifier = Modifier.height(10.dp))
            if (!state.isDeviceAdminActive && !state.isDeviceOwner) {
                DmsSecondaryButton(
                    text = "Enable Optional Device Admin",
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    accentTextColor = DmsAmber,
                    borderColor = DmsAmber.copy(alpha = 0.45f),
                    onClick = onRequestDeviceAdmin,
                    testTag = "settings_enable_device_admin_button",
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                DmsDestructiveButton(
                    text = "Authorized Phone Factory Reset...",
                    icon = Icons.Filled.DeleteForever,
                    onClick = onOpenFactoryResetDialog,
                    testTag = "settings_factory_reset_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // F. Honest Privacy & Android Limits Summary
        DmsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.PrivacyTip, contentDescription = null, tint = DmsEmerald, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Privacy & Android Limits", style = MaterialTheme.typography.titleSmall, color = DmsTextPrimary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "• 100% offline: zero internet permission, zero accounts, zero tracking.\n" +
                    "• Vault erasure destroys DMS encryption keys and files inside DMS only. Original copies elsewhere on your phone or cloud are unaffected.\n" +
                    "• Standard Android apps cannot run timers if force-stopped or uninstalled, and cannot block USB keyboards typed into other apps.",
                color = DmsTextSecondary,
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 19.sp
            )
        }
    }
}
