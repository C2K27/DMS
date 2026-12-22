package io.github.c2k27.dms.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.SectionHeader
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.components.dmsTextFieldColors
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsSurfaceRecessed
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.IbmPlexMonoFontFamily
import io.github.c2k27.dms.ui.theme.IbmPlexSansFontFamily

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
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Header & Last Backup Status
        item(key = "last_backup_card") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "OFFLINE ARCHIVES",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsTextMuted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Backup & Recovery",
                            style = MaterialTheme.typography.headlineMedium,
                            color = DmsTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    StatusBadge(
                        text = if (state.policy.isBackupRecent) "UP TO DATE" else "ACTION NEEDED",
                        tone = if (state.policy.isBackupRecent) BadgeTone.EMERALD else BadgeTone.AMBER,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (!state.policy.isBackupRecent) {
                    DmsNoticeBanner(
                        icon = Icons.Filled.Warning,
                        title = "NO RECENT VERIFIED BACKUP",
                        body = "If cryptographic vault erasure is triggered without a recent .dmsvault container stored offline (such as on a USB OTG drive), local vault contents are permanently unrecoverable.",
                        tone = BadgeTone.AMBER
                    )
                }

                DmsCard {
                    DmsKeyValueRow(
                        label = "Last successful export",
                        value = DmsFormatters.formatTimestamp(state.policy.lastBackupTimestamp)
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "Container SHA-256",
                        value = state.policy.lastBackupSha256.take(20).ifBlank { "NONE" }
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "Exported object count",
                        value = "${state.policy.lastBackupFileCount}"
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "Last restore test",
                        value = DmsFormatters.formatTimestamp(state.policy.lastRestoreTestTimestamp)
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "Recovery key fingerprint",
                        value = state.policy.recoveryKeyFingerprint.ifBlank { "NOT GENERATED" }
                    )
                }
            }
        }

        // 2. Reminder Schedule
        item(key = "reminder_schedule_card") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Reminder Schedule")
                DmsCard {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
        }

        // 3. Export .dmsvault Container (Local / USB OTG)
        item(key = "export_container_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Backup, contentDescription = null, tint = DmsEmerald, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Export Portable Archive",
                        style = MaterialTheme.typography.titleMedium,
                        color = DmsTextPrimary
                    )
                }

                DmsCard {
                    Text(
                        text = "Creates a standalone streaming DMSVAULT_V2 archive (64 KiB chunked AES-256-GCM AEAD, PBKDF2-HMAC-SHA256 210,000 iterations + HKDF-SHA-256) savable via SAF to local storage or external USB OTG flash drives. Legacy v1 archives remain supported for verification and restore.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = exportPassword,
                        onValueChange = { exportPassword = it },
                        label = { Text("Recovery password (min 8 chars)", fontFamily = IbmPlexSansFontFamily) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        colors = dmsTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_export_password_input")
                    )
                    if (!state.sessionActive) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Unlock the Vault tab first to authorize decrypting objects into an encrypted .dmsvault export.",
                            color = DmsAmber,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    DmsPrimaryButton(
                        text = "Export .dmsvault Container",
                        icon = Icons.Outlined.Backup,
                        enabled = state.sessionActive && exportPassword.length >= 8 && !state.isBusy,
                        onClick = { createBackupLauncher.launch("dms_backup_${System.currentTimeMillis() / 1000}.dmsvault") },
                        testTag = "backup_export_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 4. Verify Integrity & Non-Destructive Restoration Test
        item(key = "verify_restore_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = DmsTextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Verify & Restore",
                        style = MaterialTheme.typography.titleMedium,
                        color = DmsTextPrimary
                    )
                }

                DmsCard {
                    DmsSecondaryButton(
                        text = "Verify .dmsvault SHA-256 Integrity",
                        icon = Icons.Outlined.CheckCircle,
                        enabled = !state.isBusy,
                        onClick = { verifyBackupLauncher.launch(arrayOf("*/*")) },
                        testTag = "backup_verify_sha_button",
                        modifier = Modifier.fillMaxWidth()
                    )

                    state.lastVerificationReport?.let { rep ->
                        Spacer(modifier = Modifier.height(12.dp))
                        DmsNoticeBanner(
                            icon = if (rep.sha256Matches) Icons.Outlined.CheckCircle else Icons.Filled.Warning,
                            title = if (rep.sha256Matches) "SHA-256 VERIFIED" else "VERIFICATION FAILED",
                            body = "${rep.message}\nSHA-256: ${rep.containerSha256.take(32)}...",
                            tone = if (rep.sha256Matches) BadgeTone.EMERALD else BadgeTone.CRIMSON
                        )
                    }

                    DmsDivider()

                    OutlinedTextField(
                        value = restorePassword,
                        onValueChange = { restorePassword = it },
                        label = { Text("Container recovery password", fontFamily = IbmPlexSansFontFamily) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        colors = dmsTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_restore_password_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DmsSecondaryButton(
                            text = "Test Restore",
                            accentTextColor = DmsEmerald,
                            borderColor = DmsEmerald.copy(alpha = 0.45f),
                            enabled = restorePassword.isNotBlank() && !state.isBusy,
                            onClick = {
                                pendingRestoreAction = "test"
                                restoreBackupLauncher.launch(arrayOf("*/*"))
                            },
                            testTag = "backup_test_restore_button",
                            modifier = Modifier.weight(1f)
                        )

                        DmsSecondaryButton(
                            text = "Restore Vault",
                            icon = Icons.Outlined.Restore,
                            accentTextColor = DmsAmber,
                            borderColor = DmsAmber.copy(alpha = 0.45f),
                            enabled = restorePassword.isNotBlank() && !state.isBusy,
                            onClick = {
                                pendingRestoreAction = "live"
                                restoreBackupLauncher.launch(arrayOf("*/*"))
                            },
                            testTag = "backup_live_restore_button",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    state.lastRestoreTestReport?.let { rep ->
                        Spacer(modifier = Modifier.height(12.dp))
                        DmsNoticeBanner(
                            icon = if (rep.success) Icons.Outlined.CheckCircle else Icons.Filled.Warning,
                            title = if (rep.success) "RESTORATION VERIFIED" else "RESTORATION FAILED",
                            body = rep.message,
                            tone = if (rep.success) BadgeTone.EMERALD else BadgeTone.CRIMSON
                        )
                    }
                }
            }
        }

        // 5. Offline 24-Word / Hex Recovery Key Generator
        item(key = "recovery_key_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = DmsAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "24-Word & Hex Recovery Key",
                        style = MaterialTheme.typography.titleMedium,
                        color = DmsTextPrimary
                    )
                }

                DmsCard {
                    Text(
                        text = "Generate high-entropy offline key material for use as your .dmsvault recovery passphrase. DMS stores only the SHA-256 fingerprint, never the raw recovery key.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    DmsSecondaryButton(
                        text = "Generate New 24-Word Key",
                        icon = Icons.Filled.Key,
                        onClick = onGenerateRecoveryKey,
                        testTag = "generate_recovery_key_button",
                        modifier = Modifier.fillMaxWidth()
                    )

                    state.generatedRecoveryKey?.let { key ->
                        Spacer(modifier = Modifier.height(14.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(DmsSurfaceRecessed)
                                .border(0.75.dp, DmsAmber.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "FINGERPRINT: ${key.fingerprint}",
                                color = DmsAmber,
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = key.words.mapIndexed { idx, w ->
                                    "${(idx + 1).toString().padStart(2, '0')}. $w"
                                }.chunked(3).joinToString("\n") { it.joinToString("   ") },
                                color = DmsTextPrimary,
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 20.sp
                            )
                            DmsDivider()
                            Text(
                                text = "HEX: ${key.hexKey}",
                                color = DmsTextSecondary,
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 10.5.sp
                            )
                            DmsSecondaryButton(
                                text = "Use Hex Key in Export Field",
                                onClick = { exportPassword = key.hexKey },
                                testTag = "use_recovery_key_for_export",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // 6. Recovery Protocol
        item(key = "recovery_instructions") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Offline Recovery Protocol")
                DmsCard {
                    Text(
                        text = "1. Export a .dmsvault archive via SAF to an external USB OTG flash drive or offline storage medium.\n" +
                            "2. Write your 24-word or hex recovery passphrase on paper stored separately from the USB drive.\n" +
                            "3. Immediately run Verify SHA-256 and Test Restore to confirm ciphertext integrity without modifying the live vault.\n" +
                            "4. After cryptographic erasure or device migration, install DMS and run Restore Vault using the .dmsvault file and recovery passphrase.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }

    if (showCustomDaysDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDaysDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Custom Backup Interval",
                    style = MaterialTheme.typography.titleLarge,
                    color = DmsTextPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = customDaysInput,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 4) customDaysInput = it },
                    label = { Text("Days between reminders (1-365)", fontFamily = IbmPlexSansFontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = dmsTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                DmsPrimaryButton(
                    text = "Save",
                    onClick = {
                        val days = customDaysInput.toLongOrNull()?.coerceIn(1L, 365L) ?: 14L
                        onSetBackupSchedule(BackupReminderSchedule.CUSTOM, days)
                        showCustomDaysDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showCustomDaysDialog = false }) {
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
