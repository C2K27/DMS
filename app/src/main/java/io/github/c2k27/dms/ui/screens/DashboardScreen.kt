package io.github.c2k27.dms.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.storage.ProtectionStatus
import io.github.c2k27.dms.core.storage.RiskLevel
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsDestructiveButton
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.DmsToggleRow
import io.github.c2k27.dms.ui.components.SectionHeader
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.components.dmsTextFieldColors
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsCrimsonBg
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsHairline
import io.github.c2k27.dms.ui.theme.DmsSurface
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsSurfaceRecessed
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.IbmPlexMonoFontFamily
import io.github.c2k27.dms.ui.theme.IbmPlexSansFontFamily
import io.github.c2k27.dms.ui.theme.SpaceGroteskFontFamily

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardScreen(
    state: DmsUiState,
    onLockNow: () -> Unit,
    onAcknowledgeAttention: () -> Unit,
    onPanicTapLevel1: () -> Unit,
    onPanicCryptographicErase: () -> Unit,
    onResetInactivityClock: () -> Unit,
    onTogglePanicOption: (String, Boolean) -> Unit,
    onOpenBackupScreen: () -> Unit,
    onOpenVaultTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showEraseConfirmDialog by remember { mutableStateOf(false) }
    var showPanicOptions by remember { mutableStateOf(false) }
    var erasePhraseInput by remember { mutableStateOf("") }

    val status = state.policy.effectiveProtectionStatus
    val statusTone = when (status) {
        ProtectionStatus.ARMED -> BadgeTone.EMERALD
        ProtectionStatus.LOCKED -> BadgeTone.AMBER
        ProtectionStatus.ATTENTION -> BadgeTone.CRIMSON
    }
    val postureTitle = when (status) {
        ProtectionStatus.ARMED -> "Armed & Local"
        ProtectionStatus.LOCKED -> "Vault Sealed"
        ProtectionStatus.ATTENTION -> "Attention Needed"
    }

    val realAudit = remember(state.auditRecords) {
        state.auditRecords.filterNot { it.isSimulated }.take(12)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Unboxed Editorial Protection Posture Hero + Recessed Metric Rail
        item(key = "status_hero") {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PROTECTION POSTURE",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsTextMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = postureTitle,
                            style = MaterialTheme.typography.displaySmall,
                            color = DmsTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "100% offline local keystore, zero network access",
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
                            .testTag("dashboard_status_badge")
                    )
                }

                // Precision 3-column Hardware Metric Strip
                DmsCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PostureMetricCell(
                            label = "OBJECTS",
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
                        PostureMetricCell(
                            label = "SESSION",
                            value = if (state.sessionActive) "OPEN" else "LOCKED",
                            valueColor = if (state.sessionActive) DmsEmerald else DmsAmber,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(
                            thickness = 0.75.dp,
                            color = DmsHairline,
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = 4.dp)
                        )
                        PostureMetricCell(
                            label = "KEYSTORE",
                            value = state.keyBackingType.label.substringBefore(" "),
                            valueColor = DmsTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    DmsDivider()

                    DmsKeyValueRow(
                        label = "Master key fingerprint",
                        value = state.policy.masterKeyFingerprint.ifBlank { "INITIALIZING" }
                    )
                    if (state.sessionActive && !state.sessionId.isNullOrBlank()) {
                        DmsKeyValueRow(
                            label = "Active session ID",
                            value = state.sessionId.take(12).uppercase(),
                            valueColor = DmsEmerald
                        )
                    }
                }

                if (state.policy.lastAttentionReason.isNotBlank()) {
                    DmsNoticeBanner(
                        icon = Icons.Filled.Warning,
                        title = "ATTENTION REQUIRED",
                        body = state.policy.lastAttentionReason,
                        tone = BadgeTone.CRIMSON
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.sessionActive) {
                        DmsPrimaryButton(
                            text = "Lock Vault",
                            icon = Icons.Filled.Lock,
                            onClick = onLockNow,
                            testTag = "dashboard_lock_button",
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        DmsPrimaryButton(
                            text = "Open Vault",
                            icon = Icons.Outlined.LockOpen,
                            onClick = onOpenVaultTab,
                            testTag = "dashboard_unlock_button",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (state.policy.lastAttentionReason.isNotBlank()) {
                        DmsSecondaryButton(
                            text = "Clear Alert",
                            onClick = onAcknowledgeAttention,
                            accentTextColor = DmsAmber,
                            borderColor = DmsAmber.copy(alpha = 0.45f),
                            testTag = "dashboard_ack_attention_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Emergency Panic Control
        item(key = "panic_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Emergency Control",
                    trailing = "TAP / HOLD"
                )
                DmsCard {
                    Text(
                        text = "Tap for immediate reversible Level 1 lockdown (locks vault, clears RAM keys, scrubs clipboard and temp files). Press and hold to open cryptographic vault erasure.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(DmsCrimsonBg)
                            .border(1.dp, DmsCrimson.copy(alpha = 0.48f), RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = onPanicTapLevel1,
                                onLongClick = {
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
                                    contentDescription = "Emergency Panic Button",
                                    tint = DmsCrimson,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Immediate Lockdown",
                                    color = DmsTextPrimary,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "TAP: LEVEL 1  ·  HOLD: KEY ERASURE",
                                    color = DmsCrimson,
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.5.sp,
                                    letterSpacing = 0.6.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showPanicOptions = !showPanicOptions },
                            modifier = Modifier.testTag("panic_customize_toggle")
                        ) {
                            Icon(
                                imageVector = if (showPanicOptions) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = "Customize panic tap actions",
                                tint = DmsTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Customize actions",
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
                            modifier = Modifier.testTag("panic_open_erase_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteForever,
                                contentDescription = "Vault key erasure dialog",
                                tint = DmsCrimson,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Erase vault keys",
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
                                title = "Lock DMS vault & zero RAM keys",
                                subtitle = "Terminates active session and requires fresh auth",
                                checked = state.policy.panicTapLockVault,
                                onCheckedChange = { onTogglePanicOption("lock", it) },
                                testTag = "panic_opt_lock"
                            )
                            DmsDivider()
                            DmsToggleRow(
                                title = "Clear clipboard contents",
                                subtitle = "Scrubs system clipboard on panic tap",
                                checked = state.policy.panicTapClearClipboard,
                                onCheckedChange = { onTogglePanicOption("clipboard", it) },
                                testTag = "panic_opt_clipboard"
                            )
                            DmsDivider()
                            DmsToggleRow(
                                title = "Purge temporary decrypted cache",
                                subtitle = "Overwrites and removes ephemeral preview files",
                                checked = state.policy.panicTapClearTempData,
                                onCheckedChange = { onTogglePanicOption("temp", it) },
                                testTag = "panic_opt_temp"
                            )
                            DmsDivider()
                            DmsToggleRow(
                                title = "Hide sensitive notifications",
                                subtitle = "Cancels local DMS security alerts",
                                checked = state.policy.panicTapHidePreviews,
                                onCheckedChange = { onTogglePanicOption("previews", it) },
                                testTag = "panic_opt_previews"
                            )
                            DmsDivider()
                            DmsToggleRow(
                                title = "Lock device screen (Device Admin)",
                                subtitle = if (state.isDeviceAdminActive) {
                                    "Device Admin active: invokes lockNow()"
                                } else {
                                    "Requires optional Device Admin enabled in Settings"
                                },
                                checked = state.policy.panicTapLockDeviceScreen,
                                onCheckedChange = { onTogglePanicOption("screen", it) },
                                enabled = state.isDeviceAdminActive,
                                testTag = "panic_opt_screen"
                            )
                        }
                    }
                }
            }
        }

        // 3. Protection Timers
        item(key = "timers_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Active Timers",
                        style = MaterialTheme.typography.titleMedium,
                        color = DmsTextPrimary
                    )
                    TextButton(
                        onClick = onResetInactivityClock,
                        modifier = Modifier.testTag("dashboard_checkin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh inactivity anchor",
                            tint = DmsEmerald,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Check in",
                            color = DmsEmerald,
                            fontFamily = IbmPlexSansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TimerReadoutTile(
                        label = "INACTIVITY LOCK",
                        value = when {
                            !state.policy.inactivityLockEnabled -> "Off"
                            state.policy.isVaultLocked -> "Locked"
                            else -> DmsFormatters.formatCountdown(state.inactivityLockRemainingMs)
                        },
                        accent = if (state.policy.inactivityLockEnabled) DmsEmerald else DmsTextMuted,
                        modifier = Modifier.weight(1f)
                    )
                    TimerReadoutTile(
                        label = "KEY ERASURE",
                        value = if (state.policy.inactivityEraseEnabled) {
                            DmsFormatters.formatCountdown(state.inactivityEraseRemainingMs)
                        } else {
                            "Disabled"
                        },
                        accent = if (state.policy.inactivityEraseEnabled) DmsCrimson else DmsTextMuted,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (state.isAirplaneModeActiveNow) {
                    DmsCard {
                        DmsKeyValueRow(
                            label = "Airplane mode active elapsed",
                            value = "${DmsFormatters.formatCountdown(state.airplaneElapsedMs)} / ${state.policy.airplaneThresholdMinutes}m",
                            valueColor = DmsAmber
                        )
                    }
                }
            }
        }

        // 4. Offline Backup Status
        item(key = "backup_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (state.policy.isBackupRecent) Icons.Outlined.CheckCircle else Icons.Outlined.Backup,
                            contentDescription = "Backup status",
                            tint = if (state.policy.isBackupRecent) DmsEmerald else DmsAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Offline Backup",
                            style = MaterialTheme.typography.titleMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.isBackupRecent) "VERIFIED" else "OVERDUE",
                        tone = if (state.policy.isBackupRecent) BadgeTone.EMERALD else BadgeTone.AMBER
                    )
                }

                DmsCard {
                    DmsKeyValueRow(
                        label = "Last .dmsvault export",
                        value = DmsFormatters.formatTimestamp(state.policy.lastBackupTimestamp)
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "Backup SHA-256",
                        value = state.policy.lastBackupSha256.take(16).ifBlank { "NONE" }
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "Reminder cadence",
                        value = state.policy.backupReminderSchedule.label.uppercase()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    DmsSecondaryButton(
                        text = "Manage Backups & Recovery",
                        icon = Icons.Outlined.Backup,
                        onClick = onOpenBackupScreen,
                        testTag = "dashboard_open_backup_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 5. Consolidated Hairline-Divided Audit Log (eliminates repetitive stacked cards)
        item(key = "audit_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "Local Audit Log",
                    trailing = "UTC · ${state.auditRecords.size} REC"
                )
                DmsCard {
                    if (realAudit.isEmpty()) {
                        Text(
                            text = "No security events recorded yet. Events are encrypted locally using AES-256-GCM with generic codes and UTC timestamps only.",
                            color = DmsTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        realAudit.forEachIndexed { index, rec ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    thickness = 0.75.dp,
                                    color = DmsHairline
                                )
                            }
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = rec.eventCode,
                                        color = DmsTextPrimary,
                                        fontFamily = IbmPlexMonoFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp,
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
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${DmsFormatters.formatShortTimestamp(rec.timestamp)}  ·  ${rec.actionTaken}",
                                    color = DmsTextSecondary,
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 10.5.sp
                                )
                                if (rec.detail.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = rec.detail,
                                        color = DmsTextMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Irreversible Cryptographic Vault Erasure Confirmation Dialog
    if (showEraseConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showEraseConfirmDialog = false },
            containerColor = DmsSurfaceElevated,
            titleContentColor = DmsCrimson,
            textContentColor = DmsTextPrimary,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Confirm Vault Key Erasure",
                    style = MaterialTheme.typography.titleLarge,
                    color = DmsCrimson
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!state.policy.isBackupRecent) {
                        DmsNoticeBanner(
                            icon = Icons.Filled.Warning,
                            title = "NO RECENT VERIFIED BACKUP",
                            body = "You have no recent .dmsvault backup. Erased vault files cannot be recovered without an external backup container.",
                            tone = BadgeTone.CRIMSON
                        )
                    }
                    Text(
                        text = "This permanently destroys the AndroidKeyStore vault master key and overwrites all ${state.vaultFileCount} local encrypted vault object(s). Original files elsewhere on the device are not affected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DmsTextPrimary
                    )
                    Text(
                        text = "TYPE ERASE TO CONFIRM",
                        style = MaterialTheme.typography.labelSmall,
                        color = DmsTextSecondary
                    )
                    OutlinedTextField(
                        value = erasePhraseInput,
                        onValueChange = { erasePhraseInput = it.uppercase() },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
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
                    text = "Destroy Vault Keys",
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
                    Text(
                        "Cancel",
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
private fun PostureMetricCell(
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
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TimerReadoutTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(DmsSurface)
            .border(0.75.dp, DmsHairline, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = label,
            color = DmsTextMuted,
            fontFamily = IbmPlexMonoFontFamily,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            color = accent,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            letterSpacing = (-0.4).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
