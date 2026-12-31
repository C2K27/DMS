package io.github.c2k27.dms.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.storage.BackupHealthStatus
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.core.storage.ProtectionStatus
import io.github.c2k27.dms.core.storage.UsbWipeTarget
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsDestructiveButton
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsPresetChipGrid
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
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsCrimsonBg
import io.github.c2k27.dms.ui.theme.DmsDialogSurface
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsHairline
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.IbmPlexMonoFontFamily
import io.github.c2k27.dms.ui.theme.IbmPlexSansFontFamily
import io.github.c2k27.dms.ui.theme.SpaceGroteskFontFamily

private val LOCK_PRESETS: List<Pair<String, Long>> = listOf(
    "15m" to 15L,
    "1h" to 60L,
    "24h" to 1_440L,
    "7d" to 10_080L
)

private val ERASE_PRESETS: List<Pair<String, Long>> = listOf(
    "24h" to 1_440L,
    "7d" to 10_080L,
    "30d" to 43_200L,
    "90d" to 129_600L
)

private val AIRPLANE_PRESETS: List<Pair<String, Long>> = listOf(
    "15m" to 15L,
    "1h" to 60L,
    "6h" to 360L
)

private val PRE_ERASE_WARNING_PRESETS: List<Pair<String, Long>> = listOf(
    "1h" to 60L,
    "6h" to 360L,
    "24h" to 1_440L,
    "48h" to 2_880L
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProtectionScreen(
    state: DmsUiState,
    onUpdatePolicy: ((DmsPolicyConfig) -> DmsPolicyConfig) -> Unit,
    onLockNow: () -> Unit,
    onOpenVaultTab: () -> Unit,
    onAcknowledgeAttention: () -> Unit,
    onResetInactivityClock: () -> Unit,
    onPanicTapLevel1: () -> Unit,
    onPanicCryptographicErase: () -> Unit,
    onArmUsbConnectWipe: () -> Unit,
    onDisarmUsbConnectWipe: () -> Unit,
    onSetUsbWipeTarget: (UsbWipeTarget) -> Unit,
    onSetUsbWipeGraceDelay: (Int) -> Unit,
    onSetUsbWipeTrustedPortFilter: (Boolean) -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onOpenBackupScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var showPanicOptions by remember { mutableStateOf(false) }
    var showEraseConfirmDialog by remember { mutableStateOf(false) }
    var erasePhraseInput by remember { mutableStateOf("") }
    var showArmAutoEraseDialog by remember { mutableStateOf(false) }
    var customTimerTarget by remember { mutableStateOf<String?>(null) }
    var customMinutesInput by remember { mutableStateOf("60") }

    val status = state.policy.effectiveProtectionStatus
    val statusTone = when (status) {
        ProtectionStatus.ARMED -> BadgeTone.EMERALD
        ProtectionStatus.LOCKED -> BadgeTone.AMBER
        ProtectionStatus.ATTENTION -> BadgeTone.CRIMSON
    }
    val postureAccentColor = when (status) {
        ProtectionStatus.ARMED -> DmsEmerald
        ProtectionStatus.LOCKED -> DmsAmber
        ProtectionStatus.ATTENTION -> DmsCrimson
    }
    val postureTitle = when (status) {
        ProtectionStatus.ARMED -> "Protected"
        ProtectionStatus.LOCKED -> "Vault Locked"
        ProtectionStatus.ATTENTION -> "Needs Attention"
    }

    val isCustomLock = LOCK_PRESETS.none { it.second == state.policy.inactivityLockMinutes }
    val isCustomErase = ERASE_PRESETS.none { it.second == state.policy.inactivityEraseMinutes }
    val isCustomAirplane = AIRPLANE_PRESETS.none { it.second == state.policy.airplaneThresholdMinutes }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {

        item(key = "protection_hero") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DEAD MAN'S SWITCH",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsTextMuted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        AnimatedContent(
                            targetState = postureTitle,
                            transitionSpec = {
                                fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                            },
                            label = "posture_title_transition"
                        ) { title ->
                            Text(
                                text = title,
                                style = MaterialTheme.typography.displaySmall,
                                color = DmsTextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "100% offline protection. Nothing ever leaves this phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DmsTextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    StatusBadge(
                        text = status.code,
                        tone = statusTone,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .testTag("protection_status_badge")
                    )
                }

                DmsCard(topAccentColor = postureAccentColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProtectionMetricCell(
                            label = "FILES",
                            value = "${state.vaultFileCount}",
                            valueColor = DmsTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(
                            thickness = 0.75.dp,
                            color = DmsHairline,
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = 4.dp)
                        )
                        ProtectionMetricCell(
                            label = "AUTO-LOCK",
                            value = when {
                                !state.policy.inactivityLockEnabled -> "Off"
                                state.policy.isVaultLocked -> "Locked"
                                else -> DmsFormatters.formatCountdown(state.inactivityLockRemainingMs)
                            },
                            valueColor = if (state.policy.inactivityLockEnabled) DmsEmerald else DmsTextMuted,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(
                            thickness = 0.75.dp,
                            color = DmsHairline,
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = 4.dp)
                        )
                        ProtectionMetricCell(
                            label = "AUTO-ERASE",
                            value = if (state.policy.inactivityEraseEnabled) {
                                DmsFormatters.formatCountdown(state.inactivityEraseRemainingMs)
                            } else {
                                "Off"
                            },
                            valueColor = if (state.policy.inactivityEraseEnabled) DmsCrimson else DmsTextMuted,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (state.policy.lastAttentionReason.isNotBlank()) {
                    DmsNoticeBanner(
                        icon = Icons.Filled.Warning,
                        title = "ATTENTION",
                        body = state.policy.lastAttentionReason,
                        tone = BadgeTone.CRIMSON
                    )
                }

                if (state.isPreEraseWarningActive) {
                    DmsNoticeBanner(
                        icon = Icons.Filled.Warning,
                        title = "AUTO-ERASE IN ${DmsFormatters.formatCountdown(state.inactivityEraseRemainingMs)}",
                        body = "Tap Check In below or unlock your vault with your primary PIN or biometrics to reset your Dead Man's Switch countdown.",
                        tone = BadgeTone.AMBER,
                        modifier = Modifier.testTag("protection_pre_erase_warning_banner")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DmsPrimaryButton(
                        text = "Check In",
                        icon = Icons.Outlined.Refresh,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onResetInactivityClock()
                        },
                        testTag = "protection_checkin_button",
                        modifier = Modifier.weight(1f)
                    )
                    if (state.sessionActive) {
                        DmsSecondaryButton(
                            text = "Lock Vault",
                            icon = Icons.Filled.Lock,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onLockNow()
                            },
                            testTag = "protection_lock_button",
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        DmsSecondaryButton(
                            text = "Open Vault",
                            icon = Icons.Outlined.LockOpen,
                            onClick = onOpenVaultTab,
                            testTag = "protection_open_vault_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (state.policy.lastAttentionReason.isNotBlank()) {
                    DmsSecondaryButton(
                        text = "Dismiss Alert",
                        onClick = onAcknowledgeAttention,
                        accentTextColor = DmsAmber,
                        borderColor = DmsAmber.copy(alpha = 0.45f),
                        testTag = "protection_ack_attention_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(key = "protection_panic") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DmsSectionTitleRow(
                    title = "Emergency Lockdown",
                    icon = Icons.Filled.Warning,
                    iconTint = DmsCrimson
                )
                DmsCard {
                    val panicInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .spatialPressScale(panicInteraction, pressedScale = 0.985f)
                            .spatialGlass(
                                shape = RoundedCornerShape(14.dp),
                                containerColor = DmsCrimsonBg,
                                rimColor = DmsCrimson,
                                elevation = 8.dp
                            )
                            .combinedClickable(
                                interactionSource = panicInteraction,
                                indication = null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPanicTapLevel1()
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    erasePhraseInput = ""
                                    showEraseConfirmDialog = true
                                }
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("emergency_panic_button"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DmsCrimson.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = "Emergency Lockdown",
                                    tint = DmsCrimson,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Lock Everything Now",
                                    color = DmsTextPrimary,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Tap to lock & scrub clipboard · Hold to erase all files",
                                    color = DmsCrimson,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showPanicOptions = !showPanicOptions },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("panic_customize_toggle")
                        ) {
                            Icon(
                                imageVector = if (showPanicOptions) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = "Customize lockdown actions",
                                tint = DmsTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "What lockdown does",
                                color = DmsTextSecondary,
                                fontFamily = IbmPlexSansFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            )
                        }

                        TextButton(
                            onClick = {
                                erasePhraseInput = ""
                                showEraseConfirmDialog = true
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("panic_open_erase_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteForever,
                                contentDescription = "Erase all vault files",
                                tint = DmsCrimson,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Erase all files",
                                color = DmsCrimson,
                                fontFamily = IbmPlexSansFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showPanicOptions,
                        enter = expandVertically(spring()) + fadeIn(),
                        exit = shrinkVertically(spring()) + fadeOut()
                    ) {
                        Column {
                            DmsDivider()
                            DmsToggleRow(
                                title = "Lock vault immediately",
                                subtitle = "Closes your session and requires your PIN again",
                                checked = state.policy.panicTapLockVault,
                                onCheckedChange = { on -> onUpdatePolicy { it.copy(panicTapLockVault = on) } },
                                testTag = "panic_opt_lock"
                            )
                            DmsDivider()
                            DmsToggleRow(
                                title = "Clear clipboard",
                                subtitle = "Removes anything you recently copied",
                                checked = state.policy.panicTapClearClipboard,
                                onCheckedChange = { on -> onUpdatePolicy { it.copy(panicTapClearClipboard = on) } },
                                testTag = "panic_opt_clipboard"
                            )
                            DmsDivider()
                            DmsToggleRow(
                                title = "Delete temporary preview files",
                                subtitle = "Removes cached copies created while viewing files",
                                checked = state.policy.panicTapClearTempData,
                                onCheckedChange = { on -> onUpdatePolicy { it.copy(panicTapClearTempData = on) } },
                                testTag = "panic_opt_temp"
                            )
                            DmsDivider()
                            DmsToggleRow(
                                title = "Hide security notifications",
                                subtitle = "Clears DMS alerts from your notification shade",
                                checked = state.policy.panicTapHidePreviews,
                                onCheckedChange = { on -> onUpdatePolicy { it.copy(panicTapHidePreviews = on) } },
                                testTag = "panic_opt_previews"
                            )
                            DmsDivider()
                            DmsToggleRow(
                                title = "Lock phone screen",
                                subtitle = if (state.isDeviceAdminActive) {
                                    "Turns off and locks your phone immediately"
                                } else {
                                    "Enable optional Device Admin in Settings -> Advanced first"
                                },
                                checked = state.policy.panicTapLockDeviceScreen,
                                onCheckedChange = { on -> onUpdatePolicy { it.copy(panicTapLockDeviceScreen = on) } },
                                enabled = state.isDeviceAdminActive,
                                testTag = "panic_opt_screen"
                            )
                        }
                    }
                }
            }
        }

        item(key = "protection_timers") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DmsSectionTitleRow(
                    title = "Inactivity Timers",
                    icon = Icons.Filled.LockClock,
                    iconTint = DmsEmerald,
                    badgeText = if (state.policy.inactivityEraseEnabled) "ERASE ARMED" else "LOCK ONLY",
                    badgeTone = if (state.policy.inactivityEraseEnabled) BadgeTone.CRIMSON else BadgeTone.EMERALD
                )

                DmsCard {
                    DmsToggleRow(
                        title = "Auto-Lock When Idle",
                        subtitle = "Locks your vault automatically if you stop using DMS",
                        checked = state.policy.inactivityLockEnabled,
                        onCheckedChange = { on -> onUpdatePolicy { it.copy(inactivityLockEnabled = on) } },
                        testTag = "timer_lock_toggle"
                    )

                    AnimatedVisibility(visible = state.policy.inactivityLockEnabled) {
                        Column {
                            Spacer(modifier = Modifier.height(6.dp))
                            DmsPresetChipGrid(
                                options = LOCK_PRESETS,
                                selectedValue = state.policy.inactivityLockMinutes,
                                onSelect = { mins -> onUpdatePolicy { it.copy(inactivityLockMinutes = mins) } },
                                onCustomClick = {
                                    customMinutesInput = state.policy.inactivityLockMinutes.toString()
                                    customTimerTarget = "lock"
                                },
                                isCustomSelected = isCustomLock,
                                tagPrefix = "timer_lock"
                            )
                        }
                    }

                    DmsDivider()

                    DmsToggleRow(
                        title = "Auto-Erase After Long Absence",
                        subtitle = "Permanently deletes vault keys if you do not unlock or check in before time runs out",
                        checked = state.policy.inactivityEraseEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                showArmAutoEraseDialog = true
                            } else {
                                onUpdatePolicy { it.copy(inactivityEraseEnabled = false) }
                            }
                        },
                        accentColor = DmsCrimson,
                        testTag = "timer_erase_toggle"
                    )

                    AnimatedVisibility(visible = state.policy.inactivityEraseEnabled) {
                        Column {
                            Spacer(modifier = Modifier.height(6.dp))
                            DmsPresetChipGrid(
                                options = ERASE_PRESETS,
                                selectedValue = state.policy.inactivityEraseMinutes,
                                onSelect = { mins -> onUpdatePolicy { it.copy(inactivityEraseMinutes = mins) } },
                                onCustomClick = {
                                    customMinutesInput = state.policy.inactivityEraseMinutes.toString()
                                    customTimerTarget = "erase"
                                },
                                isCustomSelected = isCustomErase,
                                tagPrefix = "timer_erase"
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Passive check-in: unlocking DMS with your primary PIN or biometrics automatically resets this countdown.",
                                style = MaterialTheme.typography.bodySmall,
                                color = DmsTextSecondary
                            )
                            DmsDivider()
                            DmsToggleRow(
                                title = "Pre-Erase Local Warning",
                                subtitle = "Posts an offline reminder notification before Auto-Erase runs (discreet text when previews are hidden)",
                                checked = state.policy.preEraseWarningEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdatePolicy {
                                        it.copy(
                                            preEraseWarningEnabled = enabled,
                                            preEraseWarningSentForAuthTimestamp = 0L
                                        )
                                    }
                                },
                                accentColor = DmsAmber,
                                testTag = "timer_pre_erase_warning_toggle"
                            )
                            AnimatedVisibility(visible = state.policy.preEraseWarningEnabled) {
                                Column {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "WARN ME BEFORE AUTO-ERASE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DmsTextMuted
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    DmsPresetChipGrid(
                                        options = PRE_ERASE_WARNING_PRESETS,
                                        selectedValue = state.policy.preEraseWarningLeadMinutes,
                                        onSelect = { leadMins ->
                                            onUpdatePolicy {
                                                it.copy(
                                                    preEraseWarningLeadMinutes = leadMins,
                                                    preEraseWarningSentForAuthTimestamp = 0L
                                                )
                                            }
                                        },
                                        onCustomClick = null,
                                        isCustomSelected = false,
                                        tagPrefix = "timer_pre_erase_lead"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "protection_guards") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DmsSectionTitleRow(
                    title = "Automatic Device Guards",
                    icon = Icons.Outlined.Shield,
                    iconTint = DmsTextSecondary,
                    badgeText = if (state.policy.monitoringServiceEnabled) "ACTIVE" else "PAUSED",
                    badgeTone = if (state.policy.monitoringServiceEnabled) BadgeTone.EMERALD else BadgeTone.NEUTRAL
                )

                DmsCard {
                    DmsToggleRow(
                        title = "Airplane Mode Guard",
                        subtitle = "Locks your vault if airplane mode stays on longer than chosen (never erases files)",
                        checked = state.policy.airplaneProtectionEnabled,
                        onCheckedChange = { on -> onUpdatePolicy { it.copy(airplaneProtectionEnabled = on) } },
                        testTag = "airplane_protection_toggle"
                    )

                    AnimatedVisibility(visible = state.policy.airplaneProtectionEnabled) {
                        Column {
                            if (state.isAirplaneModeActiveNow) {
                                Spacer(modifier = Modifier.height(6.dp))
                                DmsKeyValueRow(
                                    label = "Airplane mode active now",
                                    value = "${DmsFormatters.formatCountdown(state.airplaneElapsedMs)} / ${DmsFormatters.formatDurationMinutes(state.policy.airplaneThresholdMinutes)}",
                                    valueColor = DmsAmber
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            DmsPresetChipGrid(
                                options = AIRPLANE_PRESETS,
                                selectedValue = state.policy.airplaneThresholdMinutes,
                                onSelect = { mins -> onUpdatePolicy { it.copy(airplaneThresholdMinutes = mins) } },
                                onCustomClick = {
                                    customMinutesInput = state.policy.airplaneThresholdMinutes.toString()
                                    customTimerTarget = "airplane"
                                },
                                isCustomSelected = isCustomAirplane,
                                tagPrefix = "airplane_preset"
                            )
                        }
                    }

                    DmsDivider()

                    DmsToggleRow(
                        title = "USB Computer Guard",
                        subtitle = "Locks your vault when plugged into a computer or USB debugging activates. Wall chargers are ignored.",
                        checked = state.policy.usbProtectionEnabled,
                        onCheckedChange = { on ->
                            onUpdatePolicy {
                                it.copy(
                                    usbProtectionEnabled = on,
                                    lockOnUsbDataConnection = on,
                                    alertOnUsbDataConnection = on,
                                    alertOnAdbEnabledChange = on,
                                    ignoreChargingOnly = true
                                )
                            }
                        },
                        testTag = "usb_protection_toggle"
                    )

                    DmsDivider()

                    DmsToggleRow(
                        title = "Suspicious USB Keyboard Guard",
                        subtitle = "Blocks rapid automated typing from unknown USB accessories",
                        checked = state.policy.badUsbGuardEnabled,
                        onCheckedChange = { on -> onUpdatePolicy { it.copy(badUsbGuardEnabled = on) } },
                        testTag = "badusb_guard_toggle"
                    )

                    DmsDivider()

                    DmsToggleRow(
                        title = "Keep Protection Active in Background",
                        subtitle = "Runs a quiet offline monitor so guards stay responsive while DMS is closed",
                        checked = state.policy.monitoringServiceEnabled,
                        onCheckedChange = { on -> onUpdatePolicy { it.copy(monitoringServiceEnabled = on) } },
                        testTag = "monitor_fgs_toggle"
                    )
                }
            }
        }

        item(key = "protection_usb_connect_wipe") {
            UsbConnectWipeSection(
                state = state,
                tagPrefix = "protection",
                onArmUsbConnectWipe = onArmUsbConnectWipe,
                onDisarmUsbConnectWipe = onDisarmUsbConnectWipe,
                onSetUsbWipeTarget = onSetUsbWipeTarget,
                onSetUsbWipeGraceDelay = onSetUsbWipeGraceDelay,
                onSetUsbWipeTrustedPortFilter = onSetUsbWipeTrustedPortFilter,
                onRequestDeviceAdmin = onRequestDeviceAdmin
            )
        }

        item(key = "protection_backup_shortcut") {
            val health = state.policy.backupHealthStatus
            val healthTone = when (health) {
                BackupHealthStatus.HEALTHY -> BadgeTone.EMERALD
                BackupHealthStatus.UNTESTED, BackupHealthStatus.NEEDS_BACKUP -> BadgeTone.AMBER
                BackupHealthStatus.FAILED -> BadgeTone.CRIMSON
            }
            DmsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Offline Backup",
                            style = MaterialTheme.typography.titleSmall,
                            color = DmsTextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (state.policy.lastBackupTimestamp > 0L) {
                                val testedPart = if (state.policy.lastAnyBackupTestTimestamp > 0L) {
                                    "Tested ${DmsFormatters.formatShortTimestamp(state.policy.lastAnyBackupTestTimestamp)}"
                                } else {
                                    "Not tested yet"
                                }
                                "Saved ${DmsFormatters.formatShortTimestamp(state.policy.lastBackupTimestamp)} · $testedPart"
                            } else {
                                "No backup saved yet. Export and verify one before arming Auto-Erase."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DmsTextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge(
                        text = health.badgeLabel,
                        tone = healthTone
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                DmsSecondaryButton(
                    text = "Backup & Health Check",
                    icon = Icons.Outlined.Backup,
                    onClick = onOpenBackupScreen,
                    testTag = "protection_open_backup_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showEraseConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showEraseConfirmDialog = false },
            containerColor = DmsDialogSurface,
            titleContentColor = DmsCrimson,
            textContentColor = DmsTextPrimary,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Erase All Vault Files?",
                    style = MaterialTheme.typography.titleLarge,
                    color = DmsCrimson
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!state.policy.isBackupRecent) {
                        DmsNoticeBanner(
                            icon = Icons.Filled.Warning,
                            title = "NO RECENT BACKUP",
                            body = "Without an offline backup file, your erased vault items cannot be recovered.",
                            tone = BadgeTone.CRIMSON
                        )
                    }
                    Text(
                        text = "This permanently destroys your vault keys and erases all ${state.vaultFileCount} file(s) inside DMS. Files stored outside DMS are not affected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DmsTextPrimary
                    )
                    OutlinedTextField(
                        value = erasePhraseInput,
                        onValueChange = { erasePhraseInput = it.uppercase() },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        label = { Text("Type ERASE to confirm", fontFamily = IbmPlexSansFontFamily) },
                        placeholder = { Text("ERASE", fontFamily = IbmPlexMonoFontFamily) },
                        colors = dmsTextFieldColors(focusedBorderColor = DmsCrimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("panic_erase_confirm_input")
                    )
                }
            },
            confirmButton = {
                DmsDestructiveButton(
                    text = "Erase All Files",
                    filled = true,
                    enabled = erasePhraseInput.trim() == "ERASE",
                    onClick = {
                        showEraseConfirmDialog = false
                        onPanicCryptographicErase()
                    },
                    testTag = "panic_erase_execute_button"
                )
            },
            dismissButton = {
                TextButton(onClick = { showEraseConfirmDialog = false }) {
                    Text("Cancel", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily)
                }
            }
        )
    }

    if (showArmAutoEraseDialog) {
        AlertDialog(
            onDismissRequest = { showArmAutoEraseDialog = false },
            containerColor = DmsDialogSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Turn On Auto-Erase?",
                    color = DmsCrimson,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!state.policy.isBackupRecent) {
                        DmsNoticeBanner(
                            icon = Icons.Filled.Warning,
                            title = "NO RECENT BACKUP",
                            body = "Save an offline backup before turning on automatic erasure.",
                            tone = BadgeTone.CRIMSON
                        )
                    }
                    Text(
                        text = "If you do not unlock DMS or tap Check In for ${DmsFormatters.formatDurationMinutes(state.policy.inactivityEraseMinutes)}, DMS will permanently erase your vault keys and files.",
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                DmsDestructiveButton(
                    text = "Turn On Auto-Erase",
                    filled = true,
                    onClick = {
                        onUpdatePolicy { it.copy(inactivityEraseEnabled = true) }
                        showArmAutoEraseDialog = false
                    },
                    testTag = "confirm_arm_erase_timer"
                )
            },
            dismissButton = {
                TextButton(onClick = { showArmAutoEraseDialog = false }) {
                    Text("Cancel", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily)
                }
            }
        )
    }

    customTimerTarget?.let { target ->
        val title = when (target) {
            "lock" -> "Custom Auto-Lock Time"
            "erase" -> "Custom Auto-Erase Time"
            else -> "Custom Airplane Guard Time"
        }
        AlertDialog(
            onDismissRequest = { customTimerTarget = null },
            containerColor = DmsDialogSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(text = title, style = MaterialTheme.typography.titleLarge, color = DmsTextPrimary)
            },
            text = {
                OutlinedTextField(
                    value = customMinutesInput,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 8) customMinutesInput = it },
                    label = { Text("Minutes (minimum 5)", fontFamily = IbmPlexSansFontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timer_custom_minutes_input")
                )
            },
            confirmButton = {
                DmsPrimaryButton(
                    text = "Save",
                    onClick = {
                        val mins = customMinutesInput.toLongOrNull()?.coerceAtLeast(5L) ?: 60L
                        when (target) {
                            "lock" -> onUpdatePolicy { it.copy(inactivityLockMinutes = mins) }
                            "erase" -> onUpdatePolicy { it.copy(inactivityEraseMinutes = mins) }
                            else -> onUpdatePolicy { it.copy(airplaneThresholdMinutes = mins.coerceAtMost(10_080L)) }
                        }
                        customTimerTarget = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { customTimerTarget = null }) {
                    Text("Cancel", color = DmsTextSecondary, fontFamily = IbmPlexSansFontFamily)
                }
            }
        )
    }
}

@Composable
private fun ProtectionMetricCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = label,
            color = DmsTextMuted,
            fontFamily = IbmPlexMonoFontFamily,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = valueColor,
            fontFamily = IbmPlexMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.5.sp,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
