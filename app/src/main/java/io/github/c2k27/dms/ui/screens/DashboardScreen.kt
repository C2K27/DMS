package io.github.c2k27.dms.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.storage.ProtectionStatus
import io.github.c2k27.dms.core.storage.RiskLevel
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsToggleRow
import io.github.c2k27.dms.ui.components.SectionHeader
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsBorder
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsCrimsonBg
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSurface
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.JetBrainsMonoFontFamily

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
    val statusBorder = when (status) {
        ProtectionStatus.ARMED -> DmsEmerald.copy(alpha = 0.45f)
        ProtectionStatus.LOCKED -> DmsAmber.copy(alpha = 0.45f)
        ProtectionStatus.ATTENTION -> DmsCrimson.copy(alpha = 0.7f)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Primary Protection Status Card
        item(key = "status_card") {
            DmsCard(borderColor = statusBorder) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = "Protection status",
                            tint = when (status) {
                                ProtectionStatus.ARMED -> DmsEmerald
                                ProtectionStatus.LOCKED -> DmsAmber
                                ProtectionStatus.ATTENTION -> DmsCrimson
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "PROTECTION POSTURE",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsTextSecondary
                        )
                    }
                    StatusBadge(
                        text = status.code,
                        tone = statusTone,
                        modifier = Modifier.testTag("dashboard_status_badge")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                DmsKeyValueRow(
                    label = "Vault Objects Sealed",
                    value = "${state.vaultFileCount} FILE(S)"
                )
                DmsKeyValueRow(
                    label = "Active Session",
                    value = if (state.sessionActive) "OPEN (${state.sessionId?.take(8) ?: ""})" else "LOCKED / ZEROED",
                    valueColor = if (state.sessionActive) DmsEmerald else DmsAmber
                )
                DmsKeyValueRow(
                    label = "KeyStore Backing",
                    value = state.keyBackingType.label,
                    valueColor = DmsTextPrimary
                )
                DmsKeyValueRow(
                    label = "Master Key ID",
                    value = state.policy.masterKeyFingerprint.ifBlank { "INITIALIZING" }
                )
                DmsKeyValueRow(
                    label = "Offline Mode",
                    value = "100% LOCAL · ZERO NETWORK",
                    valueColor = DmsEmerald
                )

                if (state.policy.lastAttentionReason.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    DmsNoticeBanner(
                        icon = Icons.Filled.Warning,
                        title = "ATTENTION REQUIRED",
                        body = state.policy.lastAttentionReason,
                        tone = BadgeTone.CRIMSON
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.sessionActive) {
                        OutlinedButton(
                            onClick = onLockNow,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, DmsBorder),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dashboard_lock_button")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("LOCK VAULT", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onOpenVaultTab,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, DmsBorder),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dashboard_unlock_button")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AUTHENTICATE", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                        }
                    }

                    if (state.policy.lastAttentionReason.isNotBlank()) {
                        OutlinedButton(
                            onClick = onAcknowledgeAttention,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, DmsAmber.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dashboard_ack_attention_button")
                        ) {
                            Text("CLEAR ALERT", color = DmsAmber, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // 2. Emergency Panic Button Card (Direct Access on Dashboard)
        item(key = "panic_card") {
            DmsCard(
                borderColor = DmsCrimson.copy(alpha = 0.7f),
                containerColor = DmsSurface
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "EMERGENCY PANIC CONTROL",
                        color = DmsCrimson,
                        style = MaterialTheme.typography.labelMedium
                    )
                    StatusBadge(text = "TAP / HOLD", tone = BadgeTone.CRIMSON)
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tap for immediate reversible Level 1 lockdown (lock vault, zero session keys, scrub clipboard & temp files). Press and hold to open irreversible cryptographic vault key erasure.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Primary Panic Action Surface (Tap = Level 1, Long Press = Level 2A Confirm)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 60.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DmsCrimsonBg)
                        .border(1.5.dp, DmsCrimson, RoundedCornerShape(8.dp))
                        .combinedClickable(
                            onClick = onPanicTapLevel1,
                            onLongClick = {
                                erasePhraseInput = ""
                                showEraseConfirmDialog = true
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("emergency_panic_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Emergency Panic Button",
                            tint = DmsCrimson,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "TAP: IMMEDIATE LOCKDOWN (LEVEL 1)",
                                color = DmsTextPrimary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "HOLD: CRYPTOGRAPHIC VAULT ERASURE (LEVEL 2A)",
                                color = DmsCrimson,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.sp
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
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Customize Tap Actions",
                            color = DmsTextSecondary,
                            style = MaterialTheme.typography.labelSmall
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
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "VAULT ERASURE...",
                            color = DmsCrimson,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp
                        )
                    }
                }

                if (showPanicOptions) {
                    DmsDivider()
                    DmsToggleRow(
                        title = "Lock DMS Vault & Zero RAM Keys",
                        subtitle = "Terminates active session and requires fresh auth",
                        checked = state.policy.panicTapLockVault,
                        onCheckedChange = { onTogglePanicOption("lock", it) },
                        testTag = "panic_opt_lock"
                    )
                    DmsToggleRow(
                        title = "Clear Clipboard Contents",
                        subtitle = "Scrubs system clipboard on panic tap",
                        checked = state.policy.panicTapClearClipboard,
                        onCheckedChange = { onTogglePanicOption("clipboard", it) },
                        testTag = "panic_opt_clipboard"
                    )
                    DmsToggleRow(
                        title = "Purge Temporary Decrypted Cache",
                        subtitle = "Overwrites & removes ephemeral preview files",
                        checked = state.policy.panicTapClearTempData,
                        onCheckedChange = { onTogglePanicOption("temp", it) },
                        testTag = "panic_opt_temp"
                    )
                    DmsToggleRow(
                        title = "Hide Sensitive Notifications & Previews",
                        subtitle = "Cancels local DMS security alerts",
                        checked = state.policy.panicTapHidePreviews,
                        onCheckedChange = { onTogglePanicOption("previews", it) },
                        testTag = "panic_opt_previews"
                    )
                    DmsToggleRow(
                        title = "Lock Device Screen (Device Admin)",
                        subtitle = if (state.isDeviceAdminActive) {
                            "Device Admin active — invokes lockNow()"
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

        // 3. Active Countdown Timers Card
        item(key = "timers_card") {
            DmsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ACTIVE PROTECTION TIMERS",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsTextSecondary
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
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "CHECK IN",
                            color = DmsEmerald,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimerReadoutBox(
                        label = "INACTIVITY LOCK",
                        value = when {
                            !state.policy.inactivityLockEnabled -> "OFF"
                            state.policy.isVaultLocked -> "LOCKED"
                            else -> DmsFormatters.formatCountdown(state.inactivityLockRemainingMs)
                        },
                        accent = if (state.policy.inactivityLockEnabled) DmsEmerald else DmsTextMuted,
                        modifier = Modifier.weight(1f)
                    )
                    TimerReadoutBox(
                        label = "KEY ERASURE TIMER",
                        value = if (state.policy.inactivityEraseEnabled) {
                            DmsFormatters.formatCountdown(state.inactivityEraseRemainingMs)
                        } else {
                            "DISABLED"
                        },
                        accent = if (state.policy.inactivityEraseEnabled) DmsCrimson else DmsTextMuted,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (state.isAirplaneModeActiveNow) {
                    Spacer(modifier = Modifier.height(8.dp))
                    DmsKeyValueRow(
                        label = "Airplane Mode Active Elapsed",
                        value = "${DmsFormatters.formatCountdown(state.airplaneElapsedMs)} / ${state.policy.airplaneThresholdMinutes}m",
                        valueColor = DmsAmber
                    )
                }
            }
        }

        // 4. Last Backup Status Card
        item(key = "backup_status_card") {
            DmsCard(
                borderColor = if (state.policy.isBackupRecent) DmsBorder else DmsAmber.copy(alpha = 0.5f)
            ) {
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
                            text = "OFFLINE BACKUP STATUS",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsTextSecondary
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.isBackupRecent) "VERIFIED" else "OVERDUE / NONE",
                        tone = if (state.policy.isBackupRecent) BadgeTone.EMERALD else BadgeTone.AMBER
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                DmsKeyValueRow(
                    label = "Last .dmsvault Export",
                    value = DmsFormatters.formatTimestamp(state.policy.lastBackupTimestamp)
                )
                DmsKeyValueRow(
                    label = "Backup SHA-256",
                    value = state.policy.lastBackupSha256.take(16).ifBlank { "NONE" }
                )
                DmsKeyValueRow(
                    label = "Reminder Cadence",
                    value = state.policy.backupReminderSchedule.label.uppercase()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenBackupScreen,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DmsBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("dashboard_open_backup_button")
                ) {
                    Text(
                        text = "MANAGE .DMSVAULT BACKUPS & RECOVERY",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // 5. Recent Encrypted Local Security Events
        item(key = "audit_header") {
            SectionHeader(
                title = "Encrypted Local Audit Log",
                trailing = "UTC · ZERO PII · ${state.auditRecords.size} REC"
            )
        }

        val realAudit = state.auditRecords.filterNot { it.isSimulated }.take(12)
        if (realAudit.isEmpty()) {
            item(key = "audit_empty") {
                DmsCard {
                    Text(
                        text = "No security events recorded yet. Events are stored locally using AES-256-GCM with generic codes and UTC timestamps only.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            items(realAudit, key = { it.id }) { rec ->
                DmsCard(containerColor = DmsSurface) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = rec.eventCode,
                            color = DmsTextPrimary,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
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
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp
                    )
                    if (rec.detail.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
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

    // Irreversible Cryptographic Vault Erasure Confirmation Dialog
    if (showEraseConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showEraseConfirmDialog = false },
            containerColor = DmsSurface,
            titleContentColor = DmsCrimson,
            textContentColor = DmsTextPrimary,
            shape = RoundedCornerShape(8.dp),
            title = {
                Text(
                    text = "CONFIRM CRYPTOGRAPHIC VAULT ERASURE",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!state.policy.isBackupRecent) {
                        DmsNoticeBanner(
                            icon = Icons.Filled.Warning,
                            title = "NO RECENT VERIFIED BACKUP",
                            body = "You have no recent .dmsvault backup. Erased vault files cannot be recovered without an external backup container.",
                            tone = BadgeTone.CRIMSON
                        )
                    }
                    Text(
                        text = "This action permanently destroys the AndroidKeyStore vault master key and overwrites all ${state.vaultFileCount} local encrypted vault object(s). Original files elsewhere on the device or cloud copies are NOT affected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DmsTextPrimary
                    )
                    Text(
                        text = "Type ERASE to confirm:",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsTextSecondary
                    )
                    OutlinedTextField(
                        value = erasePhraseInput,
                        onValueChange = { erasePhraseInput = it.uppercase() },
                        singleLine = true,
                        placeholder = { Text("ERASE", fontFamily = JetBrainsMonoFontFamily) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DmsCrimson,
                            unfocusedBorderColor = DmsBorder,
                            focusedTextColor = DmsTextPrimary,
                            unfocusedTextColor = DmsTextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("panic_erase_confirm_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEraseConfirmDialog = false
                        onPanicCryptographicErase()
                    },
                    enabled = erasePhraseInput.trim() == "ERASE",
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DmsCrimson,
                        contentColor = DmsTextPrimary
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.testTag("panic_erase_execute_button")
                ) {
                    Text("DESTROY VAULT KEYS", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEraseConfirmDialog = false }) {
                    Text("CANCEL", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        )
    }
}

@Composable
private fun TimerReadoutBox(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(DmsPureBlack)
            .border(1.dp, DmsBorder, RoundedCornerShape(6.dp))
            .padding(10.dp)
    ) {
        Text(
            text = label,
            color = DmsTextMuted,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = accent,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
    }
}
