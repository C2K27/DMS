package io.github.c2k27.dms.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.IbmPlexSansFontFamily

@Composable
fun DecoyVaultStockingSection(
    decoyItemCount: Int,
    isBusy: Boolean,
    onSeedStarterNotes: () -> Unit,
    onAddDecoyNote: (title: String, body: String, folder: String) -> Unit,
    onImportDecoyUris: (List<Uri>) -> Unit,
    onClearDecoyVault: () -> Unit
) {
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    var noteTitle by remember { mutableStateOf("") }
    var noteFolder by remember { mutableStateOf("Personal") }
    var noteBody by remember { mutableStateOf("") }

    val decoyPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportDecoyUris(uris)
        }
    }

    val decoyFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportDecoyUris(uris)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DECOY VAULT CONTENTS",
                style = MaterialTheme.typography.labelSmall,
                color = DmsTextMuted
            )
            StatusBadge(
                text = if (decoyItemCount == 0) "EMPTY" else "$decoyItemCount STOCKED",
                tone = if (decoyItemCount == 0) BadgeTone.AMBER else BadgeTone.EMERALD,
                modifier = Modifier.testTag("settings_decoy_count_badge")
            )
        }

        Text(
            text = "Stock your Decoy Vault with everyday notes or photos so unlocking with your Duress PIN looks natural. Decoy files stay separate from your real vault and backups.",
            color = DmsTextSecondary,
            style = MaterialTheme.typography.bodySmall
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DmsSecondaryButton(
                text = "Starter Notes",
                icon = Icons.Filled.AutoAwesome,
                enabled = !isBusy,
                onClick = onSeedStarterNotes,
                testTag = "settings_decoy_seed_notes_button",
                modifier = Modifier.weight(1f)
            )
            DmsSecondaryButton(
                text = "New Note",
                icon = Icons.AutoMirrored.Filled.NoteAdd,
                enabled = !isBusy,
                onClick = {
                    noteTitle = ""
                    noteFolder = "Personal"
                    noteBody = ""
                    showAddNoteDialog = true
                },
                testTag = "settings_decoy_new_note_button",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DmsSecondaryButton(
                text = "Add Photos",
                icon = Icons.Filled.PhotoLibrary,
                enabled = !isBusy,
                onClick = {
                    decoyPhotoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                testTag = "settings_decoy_add_photos_button",
                modifier = Modifier.weight(1f)
            )
            DmsSecondaryButton(
                text = "Add Files",
                icon = Icons.Filled.Add,
                enabled = !isBusy,
                onClick = { decoyFilePicker.launch(arrayOf("*/*")) },
                testTag = "settings_decoy_add_files_button",
                modifier = Modifier.weight(1f)
            )
        }

        if (decoyItemCount > 0) {
            DmsDestructiveButton(
                text = "Clear All Decoy Items ($decoyItemCount)",
                icon = Icons.Filled.DeleteOutline,
                enabled = !isBusy,
                onClick = { showClearConfirmDialog = true },
                testTag = "settings_decoy_clear_button",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showAddNoteDialog) {
        AlertDialog(
            onDismissRequest = { showAddNoteDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Add Decoy Note",
                    style = MaterialTheme.typography.titleLarge,
                    color = DmsTextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "This note appears only when DMS is unlocked with your Duress PIN.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { if (it.length <= 80) noteTitle = it },
                        label = { Text("Note title", fontFamily = IbmPlexSansFontFamily) },
                        placeholder = { Text("Shopping List", color = DmsTextMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = dmsTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_decoy_note_title_input")
                    )
                    OutlinedTextField(
                        value = noteFolder,
                        onValueChange = { if (it.length <= 40) noteFolder = it },
                        label = { Text("Folder (optional)", fontFamily = IbmPlexSansFontFamily) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = dmsTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_decoy_note_folder_input")
                    )
                    OutlinedTextField(
                        value = noteBody,
                        onValueChange = { noteBody = it },
                        label = { Text("Note text", fontFamily = IbmPlexSansFontFamily) },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(10.dp),
                        colors = dmsTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_decoy_note_body_input")
                    )
                }
            },
            confirmButton = {
                DmsPrimaryButton(
                    text = "Save Decoy Note",
                    enabled = noteTitle.isNotBlank() && noteBody.isNotBlank(),
                    onClick = {
                        onAddDecoyNote(noteTitle.trim(), noteBody, noteFolder.trim())
                        showAddNoteDialog = false
                    },
                    testTag = "settings_decoy_note_save_button"
                )
            },
            dismissButton = {
                TextButton(onClick = { showAddNoteDialog = false }) {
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

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Clear Decoy Vault?",
                    color = DmsCrimson,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "This removes all $decoyItemCount decoy item(s). Your real encrypted vault is not affected.",
                    color = DmsTextPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                DmsDestructiveButton(
                    text = "Clear Decoy",
                    filled = true,
                    onClick = {
                        showClearConfirmDialog = false
                        onClearDecoyVault()
                    },
                    testTag = "settings_decoy_clear_confirm"
                )
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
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
