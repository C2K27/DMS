package io.github.c2k27.dms.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import io.github.c2k27.dms.core.storage.BackupHealthStatus
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.core.storage.DuressActionMode
import io.github.c2k27.dms.core.storage.UsbWipeTarget
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DecoyVaultStockingSection
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsDestructiveButton
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsLogoMark
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.DmsSectionTitleRow
import io.github.c2k27.dms.ui.components.DmsToggleRow
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.components.UsbConnectWipeSection
import io.github.c2k27.dms.ui.components.dmsTextFieldColors
import io.github.c2k27.dms.ui.components.spatialGlass
import io.github.c2k27.dms.ui.components.spatialPressScale
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsBorderSubtle
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsDialogSurface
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
    onArmUsbConnectWipe: () -> Unit,
    onDisarmUsbConnectWipe: () -> Unit,
    onSetUsbWipeTarget: (UsbWipeTarget) -> Unit,
    onSetUsbWipeGraceDelay: (Int) -> Unit,
    onSetUsbWipeTrustedPortFilter: (Boolean) -> Unit,
    onOpenBackupScreen: () -> Unit,
    onOpenSimulationScreen: () -> Unit,
    onRefreshAssessment: () -> Unit,
    onTrustUsbDevice: (String) -> Unit,
    onRevokeTrustedUsbDevice: (String) -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onExecuteAuthorizedDeviceWipe: (String) -> Unit,
    onRotateMasterKey: () -> Unit,
    onSeedStarterDecoyNotes: () -> Unit,
    onAddDecoyNote: (title: String, body: String, folder: String) -> Unit,
    onImportDecoyUris: (List<Uri>) -> Unit,
    onClearDecoyVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showChangePinDialog by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }

    var showDuressPinDialog by remember { mutableStateOf(false) }
    var duressPinInput by remember { mutableStateOf("") }
    var duressPinConfirm by remember { mutableStateOf("") }
    var duressDialogMode by remember { mutableStateOf(state.policy.duressActionMode) }
    var duressDialogSilentPhrase by remember { mutableStateOf("") }
    var showConfirmSilentEraseDialog by remember { mutableStateOf(false) }
    var silentEraseConfirmText by remember { mutableStateOf("") }
    var pendingArmGesture by remember { mutableStateOf<String?>(null) }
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

        item(key = "settings_backup") {
            val health = state.policy.backupHealthStatus
            val healthTone = when (health) {
                BackupHealthStatus.HEALTHY -> BadgeTone.EMERALD
                BackupHealthStatus.UNTESTED, BackupHealthStatus.NEEDS_BACKUP -> BadgeTone.AMBER
                BackupHealthStatus.FAILED -> BadgeTone.CRIMSON
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DmsSectionTitleRow(
                    title = "Offline Backup",
                    icon = Icons.Outlined.Backup,
                    iconTint = DmsEmerald,
                    badgeText = health.badgeLabel,
                    badgeTone = healthTone
                )

                DmsCard {
                    Text(
                        text = if (state.policy.lastBackupTimestamp > 0L) {
                            "Last saved ${DmsFormatters.formatShortTimestamp(state.policy.lastBackupTimestamp)} (${state.policy.lastBackupFileCount} file(s))."
                        } else {
                            "Save an encrypted backup file to a USB drive or folder so you never lose access if your vault is wiped."
                        },
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (state.policy.lastAnyBackupTestTimestamp > 0L) {
                            val checkLabel = if (state.policy.lastBackupHealthPassed) "Verified" else "Check failed"
                            "Last health test: $checkLabel ${DmsFormatters.formatShortTimestamp(state.policy.lastAnyBackupTestTimestamp)}"
                        } else {
                            "Last health test: Never tested"
                        },
                        color = if (state.policy.lastBackupHealthPassed && state.policy.lastAnyBackupTestTimestamp > 0L) {
                            DmsEmerald
                        } else {
                            DmsAmber
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    DmsSecondaryButton(
                        text = "Open Backup & Health Check",
                        icon = Icons.Outlined.Backup,
                        onClick = onOpenBackupScreen,
                        testTag = "settings_open_backup_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(key = "settings_duress") {
            val anyDuressArmed = state.policy.duressPinConfigured ||
                state.policy.duressLogoTapGestureEnabled ||
                state.policy.duressShakeGestureEnabled
            val isDecoyMode = state.policy.duressActionMode == DuressActionMode.DECOY_EMPTY_VAULT
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DmsSectionTitleRow(
                    title = "Duress & Stealth Wipe",
                    icon = Icons.Filled.Security,
                    iconTint = DmsAmber,
                    badgeText = when {
                        state.policy.duressPinConfigured -> state.policy.duressActionMode.shortBadge
                        anyDuressArmed -> "GESTURE ARMED"
                        else -> "OFF"
                    },
                    badgeTone = when {
                        state.policy.duressPinConfigured && !isDecoyMode -> BadgeTone.CRIMSON
                        anyDuressArmed -> BadgeTone.AMBER
                        else -> BadgeTone.NEUTRAL
                    }
                )

                DmsCard(
                    borderColor = if (state.policy.duressLogoTapGestureEnabled ||
                        state.policy.duressShakeGestureEnabled ||
                        (state.policy.duressPinConfigured && !isDecoyMode)
                    ) {
                        DmsCrimson.copy(alpha = 0.45f)
                    } else {
                        DmsHairline
                    }
                ) {
                    Text(
                        text = "Set a separate Duress PIN with two distinct outcomes: Decoy Vault (safe and reversible) or Silent Wipe (permanent and zero-trace).",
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
                                duressDialogMode = state.policy.duressActionMode
                                duressDialogSilentPhrase = ""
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
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "DURESS PIN OUTCOME",
                            style = MaterialTheme.typography.labelSmall,
                            color = DmsTextMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        DuressModeOptionCard(
                            title = "Decoy Vault",
                            badge = "SAFE & REVERSIBLE",
                            description = DuressActionMode.DECOY_EMPTY_VAULT.summary,
                            selected = isDecoyMode,
                            accentColor = DmsEmerald,
                            onClick = { onUpdateDuressMode(DuressActionMode.DECOY_EMPTY_VAULT) },
                            testTag = "settings_duress_mode_decoy"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        DuressModeOptionCard(
                            title = "Silent Wipe",
                            badge = "PERMANENT & ZERO-TRACE",
                            description = DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE.summary,
                            selected = !isDecoyMode,
                            accentColor = DmsCrimson,
                            onClick = {
                                if (state.policy.duressActionMode != DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE) {
                                    silentEraseConfirmText = ""
                                    showConfirmSilentEraseDialog = true
                                }
                            },
                            testTag = "settings_duress_mode_erase"
                        )
                        if (isDecoyMode && !state.isDecoySession) {
                            DmsDivider()
                            DecoyVaultStockingSection(
                                decoyItemCount = state.decoyItemCount,
                                isBusy = state.isBusy,
                                onSeedStarterNotes = onSeedStarterDecoyNotes,
                                onAddDecoyNote = onAddDecoyNote,
                                onImportDecoyUris = onImportDecoyUris,
                                onClearDecoyVault = onClearDecoyVault
                            )
                        }
                    }

                    DmsDivider()

                    DmsToggleRow(
                        title = "Lock-Logo 7-Tap Wipe",
                        subtitle = "While locked, rapidly tap the DMS emblem 7 times in 2.5 seconds with zero visual cues to silently wipe and reset",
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
                        title = "Lock-Screen Shake + Tap Wipe",
                        subtitle = "Only active while locked. Shake back and forth 4 times, then tap the lock emblem once within 5 seconds to execute. Drops, car bumps, and unlocked handling are ignored.",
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

                    DmsNoticeBanner(
                        icon = Icons.Outlined.Info,
                        title = "ZERO-TRACE LOG TRADE-OFF",
                        body = "Silent Wipe and stealth gestures erase the entire activity log with no wipe entry left behind. This maximizes plausible deniability, but it also hides tampering or accidental resets from you later.",
                        tone = BadgeTone.AMBER,
                        modifier = Modifier.testTag("settings_zero_trace_tradeoff_note")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    DmsSecondaryButton(
                        text = "Practice Gestures (Isolated Dry Run)",
                        icon = Icons.Outlined.Vibration,
                        onClick = { showDryRunDialog = true },
                        testTag = "settings_duress_dry_run_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(key = "settings_usb_connect_wipe") {
            UsbConnectWipeSection(
                state = state,
                tagPrefix = "settings",
                onArmUsbConnectWipe = onArmUsbConnectWipe,
                onDisarmUsbConnectWipe = onDisarmUsbConnectWipe,
                onSetUsbWipeTarget = onSetUsbWipeTarget,
                onSetUsbWipeGraceDelay = onSetUsbWipeGraceDelay,
                onSetUsbWipeTrustedPortFilter = onSetUsbWipeTrustedPortFilter,
                onRequestDeviceAdmin = onRequestDeviceAdmin
            )
        }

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

        item(key = "settings_about") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DmsSectionTitleRow(
                    title = "About DMS",
                    icon = Icons.Outlined.Info,
                    iconTint = DmsTextSecondary,
                    badgeText = "100% OFFLINE",
                    badgeTone = BadgeTone.EMERALD
                )

                DmsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        DmsLogoMark(size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DMS",
                                style = MaterialTheme.typography.titleLarge,
                                color = DmsTextPrimary
                            )
                            Text(
                                text = "Dead Man's Switch · Offline Privacy Vault",
                                style = MaterialTheme.typography.bodySmall,
                                color = DmsTextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    DmsDivider()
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
                                .spatialGlass(
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = DmsSurfaceRecessed,
                                    elevation = 6.dp
                                )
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

    if (showChangePinDialog) {
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            containerColor = DmsDialogSurface,
            shape = RoundedCornerShape(18.dp),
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

    if (showDuressPinDialog) {
        val dialogIsSilentWipe = duressDialogMode == DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE
        val pinMatchValid = duressPinInput.length >= 6 && duressPinInput == duressPinConfirm
        val phraseValid = !dialogIsSilentWipe || duressDialogSilentPhrase.trim() == "DURESS ERASE"

        AlertDialog(
            onDismissRequest = { showDuressPinDialog = false },
            containerColor = DmsDialogSurface,
            shape = RoundedCornerShape(18.dp),
            title = { Text("Set Duress PIN", style = MaterialTheme.typography.titleLarge, color = DmsTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Choose a 6 to 16 digit PIN different from your primary PIN, then select what happens when it is entered.",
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
                    DuressModeOptionCard(
                        title = "Decoy Vault",
                        badge = "SAFE & REVERSIBLE",
                        description = "Shows an empty decoy vault. Real files, keys, and logs stay untouched.",
                        selected = !dialogIsSilentWipe,
                        accentColor = DmsEmerald,
                        onClick = { duressDialogMode = DuressActionMode.DECOY_EMPTY_VAULT },
                        testTag = "duress_dialog_mode_decoy"
                    )
                    DuressModeOptionCard(
                        title = "Silent Wipe",
                        badge = "PERMANENT & ZERO-TRACE",
                        description = "Destroys local keys, files, and activity logs, then opens an empty vault. Removes all wipe records (also hides tampering or accidental resets).",
                        selected = dialogIsSilentWipe,
                        accentColor = DmsCrimson,
                        onClick = { duressDialogMode = DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE },
                        testTag = "duress_dialog_mode_erase"
                    )
                    if (dialogIsSilentWipe) {
                        OutlinedTextField(
                            value = duressDialogSilentPhrase,
                            onValueChange = { duressDialogSilentPhrase = it.uppercase() },
                            label = { Text("Type DURESS ERASE to confirm", fontFamily = IbmPlexSansFontFamily) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = dmsTextFieldColors(focusedBorderColor = DmsCrimson),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                if (dialogIsSilentWipe) {
                    DmsDestructiveButton(
                        text = "Save Silent Wipe PIN",
                        filled = true,
                        enabled = pinMatchValid && phraseValid,
                        onClick = {
                            onConfigureDuressPin(duressPinInput, DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE)
                            showDuressPinDialog = false
                        }
                    )
                } else {
                    DmsPrimaryButton(
                        text = "Save Decoy Vault PIN",
                        enabled = pinMatchValid,
                        onClick = {
                            onConfigureDuressPin(duressPinInput, DuressActionMode.DECOY_EMPTY_VAULT)
                            showDuressPinDialog = false
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDuressPinDialog = false }) {
                    Text("Cancel", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily)
                }
            }
        )
    }

    if (showConfirmSilentEraseDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmSilentEraseDialog = false },
            containerColor = DmsDialogSurface,
            shape = RoundedCornerShape(18.dp),
            title = { Text("Switch Duress PIN to Silent Wipe?", color = DmsCrimson, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Unlike Decoy Vault (which keeps your real files safe), Silent Wipe permanently destroys all local encryption keys, vault files, activity logs, alerts, and timers, then opens a clean empty vault with zero warnings.",
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    DmsNoticeBanner(
                        icon = Icons.Outlined.Info,
                        title = "ZERO-TRACE LOG TRADE-OFF",
                        body = "Because Silent Wipe erases all logs with no trace, you will not see a record later if someone tampered with your device or triggered a wipe accidentally.",
                        tone = BadgeTone.AMBER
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

    pendingArmGesture?.let { target ->
        ArmDuressGestureDialog(
            gestureTitle = if (target == "logo") "Lock-Logo 7-Tap Wipe" else "Lock-Screen Shake + Tap Wipe",
            gestureExplanation = if (target == "logo") {
                "While the Vault is locked, tapping the DMS emblem 7 times within 2.5 seconds triggers an instant silent wipe with zero ripples or prompts."
            } else {
                "Only active while the Vault is locked. Shake back and forth 4 times, then tap the lock-screen DMS emblem once within 5 seconds as a second gate to execute. Drops, car bumps, and unlocked phone handling are ignored."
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

    if (showDryRunDialog) {
        DuressDryRunTestDialog(
            onSetDryRunActive = onSetDuressDryRunActive,
            onDismiss = { showDryRunDialog = false }
        )
    }

    if (showRotateKeyDialog) {
        AlertDialog(
            onDismissRequest = { showRotateKeyDialog = false },
            containerColor = DmsDialogSurface,
            shape = RoundedCornerShape(18.dp),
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

    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            containerColor = DmsDialogSurface,
            shape = RoundedCornerShape(18.dp),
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

@Composable
private fun DuressModeOptionCard(
    title: String,
    badge: String,
    description: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.65f) else DmsHairline,
        animationSpec = tween(durationMillis = 200),
        label = "duress_card_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.12f) else DmsSurfaceRecessed.copy(alpha = 0.72f),
        animationSpec = tween(durationMillis = 200),
        label = "duress_card_bg"
    )
    val cardShape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .spatialPressScale(interactionSource, pressedScale = 0.985f)
            .clip(cardShape)
            .background(bgColor)
            .border(1.dp, borderColor, cardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(12.dp)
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
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) accentColor else DmsTextPrimary
            )
            StatusBadge(
                text = if (selected) "ACTIVE · $badge" else badge,
                tone = when {
                    selected && accentColor == DmsCrimson -> BadgeTone.CRIMSON
                    selected -> BadgeTone.EMERALD
                    else -> BadgeTone.NEUTRAL
                }
            )
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = DmsTextSecondary
        )
    }
}
