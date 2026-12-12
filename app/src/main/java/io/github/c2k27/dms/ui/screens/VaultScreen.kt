package io.github.c2k27.dms.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Visibility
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.crypto.BiometricStatus
import io.github.c2k27.dms.core.storage.VaultItem
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsLogoMark
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.SectionHeader
import io.github.c2k27.dms.ui.components.StatusBadge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.IconButton
import androidx.compose.runtime.derivedStateOf
import io.github.c2k27.dms.core.storage.VaultCategoryFilter
import io.github.c2k27.dms.ui.PendingShareItem
import java.io.File
import io.github.c2k27.dms.ui.components.DmsChip
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsBorder
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSurface
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.JetBrainsMonoFontFamily

@Composable
fun VaultScreen(
    state: DmsUiState,
    onConfigurePin: (String) -> Unit,
    onUnlockWithPin: (String) -> Unit,
    onRequestBiometricUnlock: () -> Unit,
    onLockVault: () -> Unit,
    onImportUri: (Uri) -> Unit,
    onPrepareCameraCapture: () -> Pair<File, Uri>,
    onCameraCaptureComplete: (File, Boolean) -> Unit,
    onImportPendingShares: () -> Unit,
    onDiscardPendingShares: () -> Unit,
    onNewNote: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCategoryFilterChange: (VaultCategoryFilter) -> Unit,
    onPreviewItem: (VaultItem) -> Unit,
    onCloseViewer: () -> Unit,
    onSaveNote: (VaultItem?, String, String) -> Unit,
    onExportDecryptedItem: (VaultItem, Uri) -> Unit,
    onEraseSingleItem: (VaultItem) -> Unit,
    onEraseEntireVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.sessionActive) {
        VaultAuthGate(
            state = state,
            onConfigurePin = onConfigurePin,
            onUnlockWithPin = onUnlockWithPin,
            onRequestBiometricUnlock = onRequestBiometricUnlock,
            modifier = modifier
        )
        return
    }

    // Full-screen RAM-only Photo, PDF, or Encrypted Note Editor overlay
    when (val viewer = state.activeViewer) {
        is ActiveVaultViewer.PhotoViewer -> {
            VaultPhotoViewerOverlay(
                viewer = viewer,
                onClose = onCloseViewer,
                modifier = modifier
            )
            return
        }
        is ActiveVaultViewer.NoteViewerEditor -> {
            VaultNoteEditorOverlay(
                editor = viewer,
                isBusy = state.isBusy,
                onSave = onSaveNote,
                onClose = onCloseViewer,
                modifier = modifier
            )
            return
        }
        is ActiveVaultViewer.PdfViewer -> {
            VaultPdfViewerOverlay(
                viewer = viewer,
                onClose = onCloseViewer,
                modifier = modifier
            )
            return
        }
        ActiveVaultViewer.Closed -> Unit
    }

    var pendingExportItem by remember { mutableStateOf<VaultItem?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var itemToErase by remember { mutableStateOf<VaultItem?>(null) }
    var showEraseAllDialog by remember { mutableStateOf(false) }

    val filteredItems by remember(state.vaultItems, state.vaultSearchQuery, state.vaultCategoryFilter) {
        derivedStateOf {
            val q = state.vaultSearchQuery.trim().lowercase()
            state.vaultItems.filter { item ->
                val matchesCat = state.vaultCategoryFilter.matches(item.mimeType)
                val matchesQuery = q.isEmpty() ||
                    item.displayLabel.lowercase().contains(q) ||
                    item.entity.opaqueAlias.lowercase().contains(q)
                matchesCat && matchesQuery
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { onImportUri(it) }
    }

    val exportDecryptedLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val target = pendingExportItem
        pendingExportItem = null
        if (uri != null && target != null) {
            onExportDecryptedItem(target, uri)
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraFile
        pendingCameraFile = null
        if (captured != null) {
            onCameraCaptureComplete(captured, success)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Pending Share-to-DMS Queue (explicit confirmation required after unlock)
        if (state.pendingSharedItems.isNotEmpty()) {
            item(key = "vault_pending_shares") {
                DmsCard(activeFocus = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "INCOMING SHARE QUEUE",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = DmsEmerald
                        )
                        StatusBadge(
                            text = "${state.pendingSharedItems.size} READY",
                            tone = BadgeTone.EMERALD
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Confirm to scrub EXIF/metadata and encrypt these shared item(s) directly into the vault, or discard from volatile memory.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DmsTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    state.pendingSharedItems.take(4).forEach { share ->
                        val desc = when (share) {
                            is PendingShareItem.SharedUri -> "FILE · ${share.mimeType}"
                            is PendingShareItem.SharedText -> "TEXT NOTE · ${share.title}"
                        }
                        Text(
                            text = "• $desc",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = DmsTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.pendingSharedItems.size > 4) {
                        Text(
                            text = "+ ${state.pendingSharedItems.size - 4} more item(s)",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = DmsTextMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onImportPendingShares,
                            enabled = !state.isBusy,
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DmsEmerald,
                                contentColor = DmsPureBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("vault_import_shares_button")
                        ) {
                            Text(
                                "ENCRYPT INTO VAULT",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                        OutlinedButton(
                            onClick = onDiscardPendingShares,
                            enabled = !state.isBusy,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, DmsBorder),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("vault_discard_shares_button")
                        ) {
                            Text(
                                "DISCARD",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = DmsTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Zero-metadata + Copy Notice
        item(key = "vault_notice") {
            DmsNoticeBanner(
                icon = Icons.Outlined.Info,
                title = "COPY-ONLY IMPORT · ZERO-GALLERY CAMERA",
                body = "Importing copies files into the encrypted vault and strips EXIF/GPS/document metadata before AES-256-GCM sealing. Direct Camera captures write only to private cache, scrub EXIF, seal, and shred the temp file, never touching DCIM/Gallery.",
                tone = BadgeTone.AMBER
            )
        }

        // Action Bar
        item(key = "vault_actions") {
            DmsCard(activeFocus = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "VAULT SESSION ACTIVE",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = DmsEmerald
                        )
                        Text(
                            text = "${state.vaultItems.size} SEALED OBJECT(S) · RANDOMIZED FILENAMES",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = DmsTextSecondary
                        )
                    }
                    StatusBadge(text = "UNLOCKED", tone = BadgeTone.EMERALD)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { importLauncher.launch(arrayOf("*/*")) },
                        enabled = !state.isBusy,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DmsEmerald,
                            contentColor = DmsPureBlack
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("vault_import_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("IMPORT", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = onNewNote,
                        enabled = !state.isBusy,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsBorder),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("vault_new_note_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("NEW NOTE", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            val (file, uri) = onPrepareCameraCapture()
                            pendingCameraFile = file
                            cameraCaptureLauncher.launch(uri)
                        },
                        enabled = !state.isBusy,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("vault_camera_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = "Direct vault camera", modifier = Modifier.size(16.dp))
                    }

                    OutlinedButton(
                        onClick = onLockVault,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("vault_lock_now_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = "Lock vault", modifier = Modifier.size(16.dp))
                    }
                }

                if (state.vaultItems.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showEraseAllDialog = true },
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsCrimson.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("vault_erase_all_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = DmsCrimson, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CRYPTOGRAPHIC FULL-VAULT ERASURE",
                            color = DmsCrimson,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // In-Memory Search & Category Filter Bar (Zero disk index)
        if (state.vaultItems.isNotEmpty()) {
            item(key = "vault_search_filter") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.vaultSearchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = "Search decrypted labels or aliases in memory…",
                                color = DmsTextMuted,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search vault",
                                tint = DmsTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (state.vaultSearchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("vault_search_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear search",
                                        tint = DmsTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DmsTextPrimary,
                            unfocusedBorderColor = DmsBorder,
                            focusedTextColor = DmsTextPrimary,
                            unfocusedTextColor = DmsTextPrimary,
                            focusedContainerColor = DmsPureBlack,
                            unfocusedContainerColor = DmsPureBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VaultCategoryFilter.entries.forEach { category ->
                            DmsChip(
                                label = category.label,
                                selected = state.vaultCategoryFilter == category,
                                onClick = { onCategoryFilterChange(category) },
                                testTag = "vault_filter_${category.name.lowercase()}"
                            )
                        }
                    }
                }
            }
        }

        item(key = "vault_list_header") {
            SectionHeader(
                title = "Encrypted Vault Objects",
                trailing = if (state.vaultItems.size != filteredItems.size) {
                    "${filteredItems.size}/${state.vaultItems.size} SHOWN"
                } else {
                    "PER-FILE AES-256-GCM DEK"
                }
            )
        }

        if (state.vaultItems.isEmpty()) {
            item(key = "vault_empty") {
                DmsCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LockOpen,
                            contentDescription = "Empty vault",
                            tint = DmsTextMuted,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "VAULT EMPTY",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = DmsTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Import photos, videos, PDFs, or create encrypted notes directly inside DMS. Each object receives a unique 256-bit key wrapped by AndroidKeyStore and a randomized internal filename.",
                            color = DmsTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        } else if (filteredItems.isEmpty()) {
            item(key = "vault_filter_empty") {
                DmsCard {
                    Text(
                        text = "NO MATCHING VAULT OBJECTS",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = DmsTextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Clear the search query or switch category filter to view all ${state.vaultItems.size} sealed object(s).",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            items(filteredItems, key = { it.entity.id }) { item ->
                VaultItemCard(
                    item = item,
                    onPreview = { onPreviewItem(item) },
                    onExport = {
                        pendingExportItem = item
                        exportDecryptedLauncher.launch(item.displayLabel)
                    },
                    onErase = { itemToErase = item }
                )
            }
        }
    }

    // Per-file Cryptographic Erasure Dialog
    itemToErase?.let { target ->
        AlertDialog(
            onDismissRequest = { itemToErase = null },
            containerColor = DmsSurface,
            shape = RoundedCornerShape(8.dp),
            title = {
                Text(
                    text = "ERASE VAULT OBJECT",
                    color = DmsCrimson,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            },
            text = {
                Text(
                    text = "Permanently destroy the per-file encryption key and overwrite '${target.displayLabel}' (${target.entity.opaqueAlias}) inside DMS? External originals outside DMS are not affected.",
                    color = DmsTextPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEraseSingleItem(target)
                        itemToErase = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DmsCrimson, contentColor = DmsTextPrimary),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.testTag("confirm_single_file_erase")
                ) {
                    Text("ERASE KEY & BLOB", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToErase = null }) {
                    Text("CANCEL", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        )
    }

    // Full-vault Cryptographic Erasure Dialog
    if (showEraseAllDialog) {
        AlertDialog(
            onDismissRequest = { showEraseAllDialog = false },
            containerColor = DmsSurface,
            shape = RoundedCornerShape(8.dp),
            title = {
                Text(
                    text = "FULL-VAULT CRYPTOGRAPHIC ERASURE",
                    color = DmsCrimson,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!state.policy.isBackupRecent) {
                        DmsNoticeBanner(
                            icon = Icons.Filled.Warning,
                            title = "NO RECENT BACKUP DETECTED",
                            body = "Export a verified .dmsvault backup first if you need to recover these files later.",
                            tone = BadgeTone.CRIMSON
                        )
                    }
                    Text(
                        text = "Destroys the AndroidKeyStore master key and purges all ${state.vaultItems.size} encrypted file(s) from DMS immediately. This cannot be undone.",
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEraseAllDialog = false
                        onEraseEntireVault()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DmsCrimson, contentColor = DmsTextPrimary),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.testTag("confirm_full_vault_erase")
                ) {
                    Text("DESTROY MASTER KEY", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEraseAllDialog = false }) {
                    Text("CANCEL", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        )
    }
}

@Composable
private fun VaultAuthGate(
    state: DmsUiState,
    onConfigurePin: (String) -> Unit,
    onUnlockWithPin: (String) -> Unit,
    onRequestBiometricUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        DmsCard(
            activeFocus = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DmsLogoMark(size = 32.dp)
                Column {
                    Text(
                        text = if (state.policy.pinConfigured) "VAULT LOCKED" else "INITIALIZE LOCAL VAULT PIN",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = DmsTextPrimary
                    )
                    Text(
                        text = "${state.vaultFileCount} SEALED OBJECT(S) · ZERO-KNOWLEDGE LOCAL AUTH",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = DmsTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (state.policy.pinConfigured) {
                    "Authenticate to establish an in-memory vault session. Filenames and keys remain encrypted while locked."
                } else {
                    "Set a local DMS PIN (stored as a salted PBKDF2-HMAC-SHA256 digest only). No accounts, emails, or cloud credentials are used."
                },
                color = DmsTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(12.dp))

            val lockoutActive = state.pinLockoutRemainingMs > 0L

            if (state.pendingSharedItems.isNotEmpty()) {
                DmsNoticeBanner(
                    icon = Icons.Outlined.Info,
                    title = "${state.pendingSharedItems.size} SHARED ITEM(S) QUEUED IN RAM",
                    body = "Unlock the vault to inspect and encrypt the incoming shared item(s), or discard them.",
                    tone = BadgeTone.EMERALD
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (lockoutActive) {
                DmsNoticeBanner(
                    icon = Icons.Filled.Warning,
                    title = "PIN BACKOFF ACTIVE · ${DmsFormatters.formatCountdown(state.pinLockoutRemainingMs)}",
                    body = "Repeated invalid PIN attempts triggered exponential lockout. Wait for the timer to expire or authenticate via biometrics if enabled.",
                    tone = BadgeTone.AMBER
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = pinInput,
                onValueChange = {
                    if (it.length <= 16 && it.all(Char::isDigit)) {
                        pinInput = it
                        localError = null
                    }
                },
                enabled = !lockoutActive && !state.isBusy,
                label = {
                    Text(
                        if (state.policy.pinConfigured) "DMS PIN" else "New DMS PIN (4-16 digits)",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp
                    )
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = DmsEmerald,
                    unfocusedBorderColor = DmsBorder,
                    focusedTextColor = DmsTextPrimary,
                    unfocusedTextColor = DmsTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_pin_input")
            )

            if (!state.policy.pinConfigured) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirmPinInput,
                    onValueChange = {
                        if (it.length <= 16 && it.all(Char::isDigit)) {
                            confirmPinInput = it
                            localError = null
                        }
                    },
                    label = { Text("Confirm DMS PIN", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DmsEmerald,
                        unfocusedBorderColor = DmsBorder,
                        focusedTextColor = DmsTextPrimary,
                        unfocusedTextColor = DmsTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_pin_confirm_input")
                )
            }

            localError?.let { err ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = err, color = DmsCrimson, style = MaterialTheme.typography.bodySmall)
            }

            if (state.policy.failedAuthCount > 0 && !lockoutActive) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Failed authentication attempts recorded: ${state.policy.failedAuthCount}",
                    color = DmsAmber,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    if (state.policy.pinConfigured) {
                        onUnlockWithPin(pinInput)
                        pinInput = ""
                    } else {
                        when {
                            pinInput.length < 4 -> localError = "PIN must be at least 4 digits."
                            pinInput != confirmPinInput -> localError = "PIN entries do not match."
                            else -> {
                                onConfigurePin(pinInput)
                                pinInput = ""
                                confirmPinInput = ""
                            }
                        }
                    }
                },
                enabled = !lockoutActive && pinInput.length >= 4 && !state.isBusy,
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DmsEmerald,
                    contentColor = DmsPureBlack
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("vault_unlock_submit_button")
            ) {
                Text(
                    text = when {
                        lockoutActive -> "LOCKED OUT (${DmsFormatters.formatCountdown(state.pinLockoutRemainingMs)})"
                        state.policy.pinConfigured -> "UNLOCK WITH PIN"
                        else -> "SET PIN & OPEN VAULT"
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            if (state.policy.pinConfigured &&
                state.policy.biometricEnabled &&
                state.biometricStatus == BiometricStatus.AVAILABLE
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onRequestBiometricUnlock,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DmsBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("vault_biometric_button")
                ) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("UNLOCK WITH BIOMETRICS", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun VaultItemCard(
    item: VaultItem,
    onPreview: () -> Unit,
    onExport: () -> Unit,
    onErase: () -> Unit
) {
    val fileIcon = when {
        item.mimeType.startsWith("image/") -> Icons.Outlined.Image
        item.mimeType.startsWith("video/") -> Icons.Outlined.Videocam
        item.mimeType.contains("pdf") || item.mimeType.startsWith("text/") -> Icons.Outlined.Description
        else -> Icons.AutoMirrored.Outlined.InsertDriveFile
    }

    DmsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(DmsSurfaceElevated)
                    .border(1.dp, DmsBorder, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = fileIcon,
                    contentDescription = item.mimeType,
                    tint = DmsTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayLabel,
                    color = DmsTextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.entity.opaqueAlias} · ${DmsFormatters.formatBytes(item.entity.sizeBytes)} · SHA ${item.entity.sha256Hash.take(10)}",
                    color = DmsTextSecondary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusBadge(text = "SCRUBBED", tone = BadgeTone.EMERALD)
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "DISK: ${item.entity.encryptedFileName.take(16)}… · META: ${item.sanitizationCode}",
            color = DmsTextMuted,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onPreview,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, DmsBorder),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .testTag("vault_item_view_${item.entity.opaqueAlias}")
            ) {
                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                val inRamLabel = if (item.mimeType.startsWith("image/") || item.mimeType.startsWith("text/")) {
                    "OPEN"
                } else {
                    "VIEW"
                }
                Text(inRamLabel, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
            }

            OutlinedButton(
                onClick = onExport,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, DmsBorder),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .testTag("vault_item_export_${item.entity.opaqueAlias}")
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("EXPORT", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
            }

            OutlinedButton(
                onClick = onErase,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, DmsCrimson.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .testTag("vault_item_erase_${item.entity.opaqueAlias}")
            ) {
                Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = DmsCrimson, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("ERASE", color = DmsCrimson, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
            }
        }
    }
}
