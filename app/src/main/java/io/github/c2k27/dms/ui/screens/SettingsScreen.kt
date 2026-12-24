package io.github.c2k27.dms.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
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
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.DmsToggleRow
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
    onSetDuressLogoTapEnabled: (Boolean) -> Unit,
    onSetDuressShakeEnabled: (Boolean) -> Unit,
    onSetDuressDryRunActive: (Boolean) -> Unit,
    onOpenBackupScreen: () -> Unit,
    onOpenSimulationScreen: () -> Unit,
    onRefreshAssessment: () -> Unit,
    onTrustUsbDevice: (String) -> Unit,
    onRevokeTrustedUsbDevice: (String) -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onExecuteAuthorizedDeviceWipe: (String) -> Unit,
    onRotateMasterKey: () -> Unit,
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
    var pendingArmGesture by remember { mutableStateOf<String?>(null) } // "logo" or "shake"
    var showDryRunDialog by remember { mutableStateOf(false) }

    var showAdvancedSection by remember { mutableStateOf(false) }
    var showRotateKeyDialog by remember { mutableStateOf(false) }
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
        // 1. Everyday Lock & Screen Privacy
        item(key = "settings_privacy") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        text = "PREFERENCES",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsTextMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = DmsTextPrimary
                    )
                }

                DmsCard {
                    DmsToggleRow(
                        title = "Fingerprint / Face Unlock",
                        subtitle = "Use device biometrics to open your vault faster (your PIN always works too)",
                        checked = state.policy.biometricEnabled,
                        onCheckedChange = { enabled -> onUpdatePolicy { it.copy(biometricEnabled = enabled) } },
                        testTag = "settings_biometric_toggle"
                    )
                    DmsDivider()
                    DmsToggleRow(
                        title = "Hide Preview in Recent Apps",
                        subtitle = "Covers DMS with a blank privacy screen when switching apps",
                        checked = state.policy.hideInAppSwitcherEnabled,
                        onCheckedChange = { enabled ->
                            onUpdatePolicy { it.copy(hideInAppSwitcherEnabled = enabled) }
                        },
                        testTag = "settings_hide_recents_toggle"
                    )
                    DmsDivider()
                    DmsToggleRow(
                        title = "Block Screenshots & Screen Recording",
                        subtitle = "Prevents screenshots or screen recorders from capturing your vault",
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
                    Spacer(modifier = Modifier.height(6.dp))
                    DmsSecondaryButton(
                        text = if (state.policy.pinConfigured) "Change Vault PIN" else "Create Vault PIN",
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

        // 2. Offline Backup & Restore Shortcut
        item(key = "settings_backup") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, tint = DmsEmerald, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Offline Backup", style = MaterialTheme.typography.titleMedium, color = DmsTextPrimary)
                    }
                    StatusBadge(
                        text = if (state.policy.isBackupRecent) "UP TO DATE" else "NOT RECENT",
                        tone = if (state.policy.isBackupRecent) BadgeTone.EMERALD else BadgeTone.AMBER
                    )
                }

                DmsCard {
                    Text(
                        text = if (state.policy.lastBackupTimestamp > 0L) {
                            "Last backup saved ${DmsFormatters.formatShortTimestamp(state.policy.lastBackupTimestamp)} (${state.policy.lastBackupFileCount} file(s))."
                        } else {
                            "Save an encrypted backup file to a USB drive or folder so you never lose access if your vault is wiped."
                        },
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    DmsSecondaryButton(
                        text = "Open Backup & Restore",
                        icon = Icons.Outlined.Backup,
                        onClick = onOpenBackupScreen,
                        testTag = "settings_open_backup_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 3. Duress PIN & Opt-In Stealth Wipe Gestures
        item(key = "settings_duress") {
            val anyDuressArmed = state.policy.duressPinConfigured ||
                state.policy.duressLogoTapGestureEnabled ||
                state.policy.duressShakeGestureEnabled
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = DmsAmber, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Duress & Stealth Wipe", style = MaterialTheme.typography.titleMedium, color = DmsTextPrimary)
                    }
                    StatusBadge(
                        text = if (anyDuressArmed) "ARMED" else "OFF",
                        tone = if (anyDuressArmed) BadgeTone.AMBER else BadgeTone.NEUTRAL
                    )
                }

                DmsCard(
                    borderColor = if (state.policy.duressLogoTapGestureEnabled ||
                        state.policy.duressShakeGestureEnabled ||
                        (state.policy.duressPinConfigured && state.policy.duressActionMode == DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE)
                    ) {
                        DmsCrimson.copy(alpha = 0.45f)
                    } else {
                        DmsHairline
                    }
                ) {
                    Text(
                        text = "Set a separate Duress PIN or opt-in stealth gesture to open an empty vault or silently wipe all keys, files, logs, alerts, and timers with zero warnings.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(modifier = Modifier.height(12.dp))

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
                        val isDecoy = state.policy.duressActionMode == DuressActionMode.DECOY_EMPTY_VAULT
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DmsSecondaryButton(
                                text = "Decoy Vault",
                                accentTextColor = if (isDecoy) DmsEmerald else DmsTextSecondary,
                                borderColor = if (isDecoy) DmsEmerald.copy(alpha = 0.55f) else DmsHairline,
                                onClick = { onUpdateDuressMode(DuressActionMode.DECOY_EMPTY_VAULT) },
                                testTag = "settings_duress_mode_decoy",
                                modifier = Modifier.weight(1f)
                            )
                            DmsSecondaryButton(
                                text = "Silent Wipe",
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

                    DmsDivider()

                    DmsToggleRow(
                        title = "Lock-Logo 7-Tap Wipe",
                        subtitle = "Rapidly tap the lock screen emblem 7 times in 2.5 seconds with zero visual cues to silently wipe and reset",
                        checked = state.policy.duressLogoTapGestureEnabled,
                        onCheckedChange = { enable ->
                            if (enable) {
                                pendingArmGesture = "logo"
                            } else {
                                onSetDuressLogoTapEnabled(false)
                            }
                        },
                        accentColor = DmsCrimson,
                        testTag = "settings_duress_logo_tap_toggle"
                    )

                    DmsDivider()

                    DmsToggleRow(
                        title = "Shake Phone to Wipe",
                        subtitle = "Shake firmly 3 times in 1.2 seconds while DMS is open on screen (paused when phone is in pocket)",
                        checked = state.policy.duressShakeGestureEnabled,
                        onCheckedChange = { enable ->
                            if (enable) {
                                pendingArmGesture = "shake"
                            } else {
                                onSetDuressShakeEnabled(false)
                            }
                        },
                        accentColor = DmsCrimson,
                        testTag = "settings_duress_shake_toggle"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    DmsSecondaryButton(
                        text = "Practice Gestures (Safe Dry Run)",
                        icon = Icons.Outlined.Vibration,
                        onClick = { showDryRunDialog = true },
                        testTag = "settings_duress_dry_run_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 4. Collapsible Advanced Drawer (Closed by Default)
        item(key = "settings_advanced_toggle") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DmsCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { showAdvancedSection = !showAdvancedSection }
                            .testTag("settings_advanced_drawer_toggle"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = DmsTextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Advanced Tools",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DmsTextPrimary
                                )
                                Text(
                                    text = "Activity log, key rotation, USB allowlist, simulator, device admin",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DmsTextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = if (showAdvancedSection) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = if (showAdvancedSection) "Hide advanced tools" else "Show advanced tools",
                            tint = DmsTextSecondary
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showAdvancedSection,
                    enter = expandVertically(spring()) + fadeIn(),
                    exit = shrinkVertically(spring()) + fadeOut()
                ) {
                    SettingsAdvancedDrawer(
                        state = state,
                        onRotateMasterKeyClick = { showRotateKeyDialog = true },
                        onRefreshAssessment = onRefreshAssessment,
                        onTrustUsbDevice = onTrustUsbDevice,
                        onRevokeTrustedUsbDevice = onRevokeTrustedUsbDevice,
                        onOpenSimulationScreen = onOpenSimulationScreen,
                        onRequestDeviceAdmin = onRequestDeviceAdmin,
                        onOpenFactoryResetDialog = {
                            wipeConfirmToken = ""
                            showWipeDialog = true
                        }
                    )
                }
            }
        }

        // 5. About DMS & Optional Monero Support
        item(key = "settings_about") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = DmsTextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("About DMS", style = MaterialTheme.typography.titleMedium, color = DmsTextPrimary)
                }

                DmsCard {
                    DmsKeyValueRow(label = "Version", value = BuildConfig.VERSION_NAME)
                    DmsDivider()
                    DmsKeyValueRow(label = "License", value = "Apache-2.0 (Open Source)")
                    DmsDivider()
                    DmsKeyValueRow(label = "Network access", value = "NONE (100% OFFLINE)", valueColor = DmsEmerald)
                    DmsDivider()
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "DMS is free, offline, and open source. Optional Monero support stays hidden unless you tap below.",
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

    // Dialog 1: Change PIN
    if (showChangePinDialog) {
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Change Vault PIN", style = MaterialTheme.typography.titleLarge, color = DmsTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 16 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("New PIN (4 to 16 digits)", fontFamily = IbmPlexSansFontFamily) },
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
                    Text("Cancel", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily)
                }
            }
        )
    }

    // Dialog 2: Set Duress PIN
    if (showDuressPinDialog) {
        AlertDialog(
            onDismissRequest = { showDuressPinDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Set Duress PIN", style = MaterialTheme.typography.titleLarge, color = DmsTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Choose a 6 to 16 digit PIN different from your main vault PIN.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = duressPinInput,
                        onValueChange = { if (it.length <= 16 && it.all(Char::isDigit)) duressPinInput = it },
                        label = { Text("Duress PIN (6 to 16 digits)", fontFamily = IbmPlexSansFontFamily) },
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
                    Text("Cancel", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily)
                }
            }
        )
    }

    // Dialog 3: Confirm Silent Wipe for Duress PIN
    if (showConfirmSilentEraseDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmSilentEraseDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Arm Silent Wipe Mode?", color = DmsCrimson, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Entering your Duress PIN will permanently wipe all local encryption keys, vault files, activity logs, alerts, and timers, then open a clean empty vault with zero warnings.",
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = silentEraseConfirmText,
                        onValueChange = { silentEraseConfirmText = it.uppercase() },
                        label = { Text("Type DURESS ERASE to confirm", fontFamily = IbmPlexSansFontFamily) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = dmsTextFieldColors(focusedBorderColor = DmsCrimson),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                DmsDestructiveButton(
                    text = "Arm Silent Wipe",
                    filled = true,
                    enabled = silentEraseConfirmText.trim() == "DURESS ERASE",
                    onClick = {
                        onUpdateDuressMode(DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE)
                        showConfirmSilentEraseDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showConfirmSilentEraseDialog = false }) {
                    Text("Cancel", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily)
                }
            }
        )
    }

    // Dialog 4: Arm Stealth Gesture Confirmation
    pendingArmGesture?.let { target ->
        ArmDuressGestureDialog(
            gestureTitle = if (target == "logo") "Lock-Logo 7-Tap Wipe" else "Shake-to-Wipe",
            gestureExplanation = if (target == "logo") {
                "Tapping the lock screen DMS emblem 7 times within 2.5 seconds will trigger an instant silent wipe with zero ripples or confirmation prompts."
            } else {
                "Shaking your phone firmly 3 times within 1.2 seconds while DMS is open on screen will trigger an instant silent wipe with zero prompts."
            },
            hasRecentBackup = state.policy.isBackupRecent,
            onDismiss = { pendingArmGesture = null },
            onConfirmArm = {
                if (target == "logo") {
                    onSetDuressLogoTapEnabled(true)
                } else {
                    onSetDuressShakeEnabled(true)
                }
                pendingArmGesture = null
            }
        )
    }

    // Dialog 5: Safe Dry-Run Practice Modal
    if (showDryRunDialog) {
        DuressDryRunTestDialog(
            onSetDryRunActive = onSetDuressDryRunActive,
            onDismiss = { showDryRunDialog = false }
        )
    }

    // Dialog 6: Master Key Rotation Confirm
    if (showRotateKeyDialog) {
        AlertDialog(
            onDismissRequest = { showRotateKeyDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Rotate Encryption Key?", style = MaterialTheme.typography.titleLarge, color = DmsTextPrimary) },
            text = {
                Text(
                    text = "Generate key v${state.policy.masterKeyEpoch + 1}, re-wrap ${state.vaultItems.size} file key(s), verify everything unlocks cleanly, and delete old key v${state.policy.masterKeyEpoch}?",
                    color = DmsTextPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                DmsPrimaryButton(
                    text = "Rotate Key",
                    onClick = {
                        showRotateKeyDialog = false
                        onRotateMasterKey()
                    },
                    testTag = "settings_confirm_rotate_master_key_button"
                )
            },
            dismissButton = {
                TextButton(onClick = { showRotateKeyDialog = false }) {
                    Text("Cancel", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily)
                }
            }
        )
    }

    // Dialog 7: Authorized Device Factory Reset
    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Factory Reset Phone?", color = DmsCrimson, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "This asks Android DevicePolicyManager to erase the entire phone. This cannot be undone.",
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = wipeConfirmToken,
                        onValueChange = { wipeConfirmToken = it.uppercase() },
                        label = { Text("Type CONFIRM_FACTORY_RESET", fontFamily = IbmPlexSansFontFamily) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = dmsTextFieldColors(focusedBorderColor = DmsCrimson),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                DmsDestructiveButton(
                    text = "Factory Reset",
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
                    Text("Cancel", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily)
                }
            }
        )
    }
}
