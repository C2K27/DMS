package io.github.c2k27.dms.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.VerifiedUser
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.storage.BackupReminderSchedule
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsChip
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupRecoveryScreen(
    state: DmsUiState,
    onSetBackupSchedule: (BackupReminderSchedule, Long?) -> Unit,
    onExportContainer: (Uri, String) -> Unit,
    onVerifyContainer: (Uri) -> Unit,
    onRunRestoreTest: (Uri, String) -> Unit,
    onRestoreIntoVault: (Uri, String) -> Unit,
    onGenerateRecoveryKey: () -> Unit,
    modifier: Modifier = Modifier
) {
    var exportPassword by remember { mutableStateOf("") }
    var restorePassword by remember { mutableStateOf("") }
    var showCustomDaysDialog by remember { mutableStateOf(false) }
    var customDaysInput by remember { mutableStateOf(state.policy.customBackupReminderDays.toString()) }
    var pendingRestoreAction by remember { mutableStateOf<String?>(null) } // "test" or "live"

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && exportPassword.length >= 8) {
            onExportContainer(uri, exportPassword)
            exportPassword = ""
        }
    }

    val verifyBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { onVerifyContainer(it) }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val action = pendingRestoreAction
        pendingRestoreAction = null
        if (uri != null && restorePassword.isNotBlank()) {
            if (action == "test") {
                onRunRestoreTest(uri, restorePassword)
            } else if (action == "live") {
                onRestoreIntoVault(uri, restorePassword)
            }
            restorePassword = ""
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.policy.isBackupRecent) {
            item(key = "pre_erasure_warning") {
                DmsNoticeBanner(
                    icon = Icons.Filled.Warning,
                    title = "NO RECENT VERIFIED BACKUP",
                    body = "If cryptographic vault erasure is triggered without a recent .dmsvault container stored offline (e.g., USB OTG drive), local vault contents are permanently unrecoverable.",
                    tone = BadgeTone.AMBER
                )
            }
        }

        // Last Backup Status Card
        item(key = "last_backup_card") {
            DmsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BACKUP & RESTORE STATUS",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsTextSecondary
                    )
                    StatusBadge(
                        text = if (state.policy.isBackupRecent) "UP TO DATE" else "ACTION NEEDED",
                        tone = if (state.policy.isBackupRecent) BadgeTone.EMERALD else BadgeTone.AMBER
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                DmsKeyValueRow(
                    label = "Last Successful Export",
                    value = DmsFormatters.formatTimestamp(state.policy.lastBackupTimestamp)
                )
                DmsKeyValueRow(
                    label = "Container SHA-256",
                    value = state.policy.lastBackupSha256.take(20).ifBlank { "NONE" }
                )
                DmsKeyValueRow(
                    label = "Exported Object Count",
                    value = "${state.policy.lastBackupFileCount}"
                )
                DmsKeyValueRow(
                    label = "Last Restore Test",
                    value = DmsFormatters.formatTimestamp(state.policy.lastRestoreTestTimestamp)
                )
                DmsKeyValueRow(
                    label = "Recovery Key Fingerprint",
                    value = state.policy.recoveryKeyFingerprint.ifBlank { "NOT GENERATED" }
                )
            }
        }

        // Reminder Schedule Card
        item(key = "reminder_schedule_card") {
            DmsCard {
                Text(
                    text = "BACKUP REMINDER SCHEDULE",
                    style = MaterialTheme.typography.labelMedium,
                    color = DmsTextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BackupReminderSchedule.entries.forEach { schedule ->
                        val label = if (schedule == BackupReminderSchedule.CUSTOM) {
                            "Custom (${state.policy.customBackupReminderDays}d)"
                        } else {
                            schedule.label
                        }
                        DmsChip(
                            label = label,
                            selected = state.policy.backupReminderSchedule == schedule,
                            onClick = {
                                if (schedule == BackupReminderSchedule.CUSTOM) {
                                    customDaysInput = state.policy.customBackupReminderDays.toString()
                                    showCustomDaysDialog = true
                                } else {
                                    onSetBackupSchedule(schedule, null)
                                }
                            },
                            testTag = "backup_schedule_${schedule.name.lowercase()}"
                        )
                    }
                }
            }
        }

        // Export .dmsvault Container (Local / USB OTG)
        item(key = "export_container_card") {
            DmsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Backup, contentDescription = null, tint = DmsEmerald, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "EXPORT PORTABLE .DMSVAULT CONTAINER",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsTextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Creates a standalone AES-256-GCM encrypted .dmsvault archive (PBKDF2-HMAC-SHA256, 210,000 iterations) savable via SAF to local storage or external USB OTG flash drives.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = exportPassword,
                    onValueChange = { exportPassword = it },
                    label = { Text("Recovery Password (min 8 chars)", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DmsEmerald,
                        unfocusedBorderColor = DmsBorder,
                        focusedTextColor = DmsTextPrimary,
                        unfocusedTextColor = DmsTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_export_password_input")
                )
                if (!state.sessionActive) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Unlock the Vault tab first to authorize decrypting objects into an encrypted .dmsvault export.",
                        color = DmsAmber,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { createBackupLauncher.launch("dms_backup_${System.currentTimeMillis() / 1000}.dmsvault") },
                    enabled = state.sessionActive && exportPassword.length >= 8 && !state.isBusy,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DmsEmerald, contentColor = DmsPureBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("backup_export_button")
                ) {
                    Text(
                        text = "EXPORT .DMSVAULT TO STORAGE / USB OTG",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Verify Integrity & Non-Destructive Restoration Test
        item(key = "verify_restore_card") {
            DmsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = DmsTextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "INTEGRITY CHECK & NON-DESTRUCTIVE RESTORE",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsTextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = { verifyBackupLauncher.launch(arrayOf("*/*")) },
                    enabled = !state.isBusy,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DmsBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("backup_verify_sha_button")
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("VERIFY .DMSVAULT SHA-256 INTEGRITY", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }

                state.lastVerificationReport?.let { rep ->
                    Spacer(modifier = Modifier.height(8.dp))
                    DmsNoticeBanner(
                        icon = if (rep.sha256Matches) Icons.Outlined.CheckCircle else Icons.Filled.Warning,
                        title = if (rep.sha256Matches) "SHA-256 VERIFIED" else "VERIFICATION FAILED",
                        body = "${rep.message}\nSHA-256: ${rep.containerSha256.take(32)}…",
                        tone = if (rep.sha256Matches) BadgeTone.EMERALD else BadgeTone.CRIMSON
                    )
                }

                DmsDivider()

                OutlinedTextField(
                    value = restorePassword,
                    onValueChange = { restorePassword = it },
                    label = { Text("Container Recovery Password", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DmsEmerald,
                        unfocusedBorderColor = DmsBorder,
                        focusedTextColor = DmsTextPrimary,
                        unfocusedTextColor = DmsTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_restore_password_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            pendingRestoreAction = "test"
                            restoreBackupLauncher.launch(arrayOf("*/*"))
                        },
                        enabled = restorePassword.isNotBlank() && !state.isBusy,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsEmerald.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("backup_test_restore_button")
                    ) {
                        Text("TEST RESTORE", color = DmsEmerald, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            pendingRestoreAction = "live"
                            restoreBackupLauncher.launch(arrayOf("*/*"))
                        },
                        enabled = restorePassword.isNotBlank() && !state.isBusy,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsAmber.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("backup_live_restore_button")
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, tint = DmsAmber, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("RESTORE VAULT", color = DmsAmber, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                    }
                }

                state.lastRestoreTestReport?.let { rep ->
                    Spacer(modifier = Modifier.height(8.dp))
                    DmsNoticeBanner(
                        icon = if (rep.success) Icons.Outlined.CheckCircle else Icons.Filled.Warning,
                        title = if (rep.success) "RESTORATION VERIFIED" else "RESTORATION FAILED",
                        body = rep.message,
                        tone = if (rep.success) BadgeTone.EMERALD else BadgeTone.CRIMSON
                    )
                }
            }
        }

        // Offline 24-Word / Hex Recovery Key Generator
        item(key = "recovery_key_card") {
            DmsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = DmsAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "24-WORD & HEX RECOVERY KEY",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsTextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Generate high-entropy offline key material for use as your .dmsvault recovery passphrase. DMS stores only the SHA-256 fingerprint — never the raw recovery key.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onGenerateRecoveryKey,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DmsBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("generate_recovery_key_button")
                ) {
                    Text("GENERATE NEW 24-WORD RECOVERY KEY", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }

                state.generatedRecoveryKey?.let { key ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(DmsPureBlack)
                            .border(1.dp, DmsAmber.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "FINGERPRINT: ${key.fingerprint}",
                            color = DmsAmber,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = key.words.mapIndexed { idx, w ->
                                "${(idx + 1).toString().padStart(2, '0')}.$w"
                            }.chunked(3).joinToString("\n") { it.joinToString("   ") },
                            color = DmsTextPrimary,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 18.sp
                        )
                        DmsDivider()
                        Text(
                            text = "HEX: ${key.hexKey}",
                            color = DmsTextSecondary,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp
                        )
                        OutlinedButton(
                            onClick = { exportPassword = key.hexKey },
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, DmsBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("use_recovery_key_for_export")
                        ) {
                            Text("USE HEX KEY IN EXPORT FIELD", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        // Recovery Instructions
        item(key = "recovery_instructions") {
            SectionHeader(title = "Offline Recovery Protocol")
            DmsCard {
                Text(
                    text = "1. Export a .dmsvault archive via SAF to an external USB OTG flash drive or offline storage medium.\n" +
                        "2. Write your 24-word/hex recovery passphrase on paper stored separately from the USB drive.\n" +
                        "3. Immediately run VERIFY SHA-256 and TEST RESTORE to confirm ciphertext integrity without modifying the live vault.\n" +
                        "4. After cryptographic erasure or device migration, install DMS and run RESTORE VAULT using the .dmsvault file and recovery passphrase.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 19.sp
                )
            }
        }
    }

    if (showCustomDaysDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDaysDialog = false },
            containerColor = DmsSurface,
            shape = RoundedCornerShape(8.dp),
            title = {
                Text("CUSTOM BACKUP INTERVAL", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            },
            text = {
                OutlinedTextField(
                    value = customDaysInput,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 4) customDaysInput = it },
                    label = { Text("Days between reminders (1–365)", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DmsEmerald,
                        unfocusedBorderColor = DmsBorder,
                        focusedTextColor = DmsTextPrimary,
                        unfocusedTextColor = DmsTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val days = customDaysInput.toLongOrNull()?.coerceIn(1L, 365L) ?: 14L
                        onSetBackupSchedule(BackupReminderSchedule.CUSTOM, days)
                        showCustomDaysDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DmsEmerald, contentColor = DmsPureBlack),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("SAVE", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDaysDialog = false }) {
                    Text("CANCEL", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        )
    }
}
