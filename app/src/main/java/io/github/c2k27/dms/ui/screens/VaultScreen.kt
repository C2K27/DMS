package io.github.c2k27.dms.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import io.github.c2k27.dms.core.storage.VaultCategoryFilter
import io.github.c2k27.dms.core.storage.VaultItem
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.PendingShareItem
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsChip
import io.github.c2k27.dms.ui.components.DmsDestructiveButton
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsLogoMark
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.SectionHeader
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
import java.io.File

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
    onFolderFilterChange: (String?) -> Unit,
    onUpdateItemMetadata: (VaultItem, String, String, List<String>) -> Unit,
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
    var itemToEdit by remember { mutableStateOf<VaultItem?>(null) }
    var showEraseAllDialog by remember { mutableStateOf(false) }

    val filteredItems by remember(
        state.vaultItems,
        state.vaultSearchQuery,
        state.vaultCategoryFilter,
        state.vaultFolderFilter
    ) {
        derivedStateOf {
            val q = state.vaultSearchQuery.trim().lowercase()
            val folderFilter = state.vaultFolderFilter
            state.vaultItems.filter { item ->
                val matchesCat = state.vaultCategoryFilter.matches(item.mimeType)
                val matchesFolder = folderFilter == null ||
                    item.folder.equals(folderFilter, ignoreCase = true)
                val matchesQuery = q.isEmpty() ||
                    item.displayLabel.lowercase().contains(q) ||
                    item.entity.opaqueAlias.lowercase().contains(q) ||
                    item.folder.lowercase().contains(q) ||
                    item.tags.any { it.lowercase().contains(q) }
                matchesCat && matchesFolder && matchesQuery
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
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Pending Share-to-DMS Queue
        if (state.pendingSharedItems.isNotEmpty()) {
            item(key = "vault_pending_shares") {
                DmsCard(activeFocus = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Incoming Share Queue",
                            style = MaterialTheme.typography.titleMedium,
                            color = DmsTextPrimary
                        )
                        StatusBadge(
                            text = "${state.pendingSharedItems.size} READY",
                            tone = BadgeTone.EMERALD
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Confirm to strip EXIF and metadata and encrypt these shared item(s) directly into the vault, or discard from RAM.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DmsTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    state.pendingSharedItems.take(4).forEach { share ->
                        val desc = when (share) {
                            is PendingShareItem.SharedUri -> "FILE · ${share.mimeType}"
                            is PendingShareItem.SharedText -> "TEXT NOTE · ${share.title}"
                        }
                        Text(
                            text = "• $desc",
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 11.sp,
                            color = DmsTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.pendingSharedItems.size > 4) {
                        Text(
                            text = "+ ${state.pendingSharedItems.size - 4} more item(s)",
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 11.sp,
                            color = DmsTextMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DmsPrimaryButton(
                            text = "Encrypt into Vault",
                            onClick = onImportPendingShares,
                            enabled = !state.isBusy,
                            testTag = "vault_import_shares_button",
                            modifier = Modifier.weight(1f)
                        )
                        DmsSecondaryButton(
                            text = "Discard",
                            onClick = onDiscardPendingShares,
                            enabled = !state.isBusy,
                            accentTextColor = DmsTextSecondary,
                            testTag = "vault_discard_shares_button"
                        )
                    }
                }
            }
        }

        // Editorial Unlocked Vault Header + Primary Controls
        item(key = "vault_header_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "VAULT SESSION ACTIVE",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsEmerald
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Encrypted Vault",
                            style = MaterialTheme.typography.headlineMedium,
                            color = DmsTextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${state.vaultItems.size} sealed object(s) · randomized filenames",
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 11.sp,
                            color = DmsTextMuted
                        )
                    }
                    StatusBadge(text = "UNLOCKED", tone = BadgeTone.EMERALD)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DmsPrimaryButton(
                        text = "Import",
                        icon = Icons.Filled.Add,
                        onClick = { importLauncher.launch(arrayOf("*/*")) },
                        enabled = !state.isBusy,
                        testTag = "vault_import_button",
                        modifier = Modifier.weight(1f)
                    )
                    DmsSecondaryButton(
                        text = "New Note",
                        icon = Icons.AutoMirrored.Filled.NoteAdd,
                        onClick = onNewNote,
                        enabled = !state.isBusy,
                        testTag = "vault_new_note_button",
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val (file, uri) = onPrepareCameraCapture()
                            pendingCameraFile = file
                            cameraCaptureLauncher.launch(uri)
                        },
                        enabled = !state.isBusy,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DmsBorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = DmsSurfaceElevated,
                            contentColor = DmsTextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("vault_camera_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = "Direct vault camera", modifier = Modifier.size(18.dp))
                    }
                    OutlinedButton(
                        onClick = onLockVault,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DmsBorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = DmsSurfaceElevated,
                            contentColor = DmsTextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("vault_lock_now_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = "Lock vault", modifier = Modifier.size(18.dp))
                    }
                }

                DmsNoticeBanner(
                    icon = Icons.Outlined.Info,
                    title = "COPY-ONLY IMPORT · ZERO-GALLERY CAMERA",
                    body = "Importing copies files into the encrypted vault and strips EXIF/GPS/document metadata before AES-256-GCM sealing. Direct Camera captures write only to private cache, scrub EXIF, seal, and shred the temp file, never touching DCIM/Gallery.",
                    tone = BadgeTone.AMBER
                )
            }
        }

        // In-Memory Search & Category Filter Bar
        if (state.vaultItems.isNotEmpty()) {
            item(key = "vault_search_filter") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.vaultSearchQuery,
                        onValueChange = onSearchQueryChange,
                        shape = RoundedCornerShape(12.dp),
                        placeholder = {
                            Text(
                                text = "Search names, folders, tags, or aliases in memory",
                                color = DmsTextMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search vault",
                                tint = DmsTextMuted,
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
                        colors = dmsTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                    if (state.availableVaultFolders.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DmsChip(
                                label = "ALL FOLDERS",
                                selected = state.vaultFolderFilter == null,
                                onClick = { onFolderFilterChange(null) },
                                testTag = "vault_folder_chip_all"
                            )
                            state.availableVaultFolders.forEach { folder ->
                                DmsChip(
                                    label = folder,
                                    selected = state.vaultFolderFilter.equals(folder, ignoreCase = true),
                                    onClick = {
                                        val next = if (state.vaultFolderFilter.equals(folder, ignoreCase = true)) {
                                            null
                                        } else {
                                            folder
                                        }
                                        onFolderFilterChange(next)
                                    },
                                    testTag = "vault_folder_chip_${folder.lowercase().replace(" ", "_")}"
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "vault_list_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "Sealed Objects",
                    trailing = if (state.vaultItems.size != filteredItems.size) {
                        "${filteredItems.size}/${state.vaultItems.size} SHOWN"
                    } else {
                        "AES-256-GCM DEK"
                    }
                )

                if (state.vaultItems.isEmpty()) {
                    DmsCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LockOpen,
                                contentDescription = "Empty vault",
                                tint = DmsTextMuted,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Vault is empty",
                                style = MaterialTheme.typography.titleMedium,
                                color = DmsTextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Import photos, videos, PDFs, or write encrypted notes directly inside DMS. Each object gets its own 256-bit key wrapped by AndroidKeyStore.",
                                color = DmsTextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                } else if (filteredItems.isEmpty()) {
                    DmsCard {
                        Text(
                            text = "No matching objects",
                            style = MaterialTheme.typography.titleSmall,
                            color = DmsTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Clear the search query or switch category filter to view all ${state.vaultItems.size} sealed object(s).",
                            color = DmsTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    DmsCard {
                        filteredItems.forEachIndexed { index, item ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    thickness = 0.75.dp,
                                    color = DmsHairline
                                )
                            }
                            VaultItemRow(
                                item = item,
                                onPreview = { onPreviewItem(item) },
                                onEditMetadata = { itemToEdit = item },
                                onExport = {
                                    pendingExportItem = item
                                    exportDecryptedLauncher.launch(item.displayLabel)
                                },
                                onErase = { itemToErase = item }
                            )
                        }
                    }
                }
            }
        }

        if (state.vaultItems.isNotEmpty()) {
            item(key = "vault_erase_all_footer") {
                DmsDestructiveButton(
                    text = "Cryptographic Full-Vault Erasure",
                    icon = Icons.Filled.DeleteForever,
                    onClick = { showEraseAllDialog = true },
                    testTag = "vault_erase_all_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // Per-file Cryptographic Erasure Dialog
    itemToErase?.let { target ->
        AlertDialog(
            onDismissRequest = { itemToErase = null },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Erase Vault Object",
                    color = DmsCrimson,
                    style = MaterialTheme.typography.titleLarge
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
                DmsDestructiveButton(
                    text = "Erase Key & Blob",
                    filled = true,
                    onClick = {
                        onEraseSingleItem(target)
                        itemToErase = null
                    },
                    testTag = "confirm_single_file_erase"
                )
            },
            dismissButton = {
                TextButton(onClick = { itemToErase = null }) {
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

    // Full-vault Cryptographic Erasure Dialog
    if (showEraseAllDialog) {
        AlertDialog(
            onDismissRequest = { showEraseAllDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Full-Vault Cryptographic Erasure",
                    color = DmsCrimson,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                DmsDestructiveButton(
                    text = "Destroy Master Key",
                    filled = true,
                    onClick = {
                        showEraseAllDialog = false
                        onEraseEntireVault()
                    },
                    testTag = "confirm_full_vault_erase"
                )
            },
            dismissButton = {
                TextButton(onClick = { showEraseAllDialog = false }) {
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

    // Encrypted Metadata Edit Dialog (Rename + Encrypted Folder + Tags)
    itemToEdit?.let { target ->
        EditVaultItemMetadataDialog(
            item = target,
            existingFolders = state.availableVaultFolders,
            onDismiss = { itemToEdit = null },
            onSave = { label, folder, tags ->
                onUpdateItemMetadata(target, label, folder, tags)
                itemToEdit = null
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
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DmsLogoMark(size = 40.dp)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (state.policy.pinConfigured) "Vault Locked" else "Create Local PIN",
                    style = MaterialTheme.typography.displaySmall,
                    color = DmsTextPrimary
                )
                Text(
                    text = "${state.vaultFileCount} SEALED OBJECT(S) · ZERO-KNOWLEDGE LOCAL AUTH",
                    fontFamily = IbmPlexMonoFontFamily,
                    fontSize = 11.sp,
                    letterSpacing = 0.7.sp,
                    color = DmsTextMuted
                )
                Text(
                    text = if (state.policy.pinConfigured) {
                        "Authenticate to establish an in-memory vault session. Filenames and keys stay encrypted while locked."
                    } else {
                        "Set a local DMS PIN stored only as a salted PBKDF2-HMAC-SHA256 digest. No accounts or cloud credentials."
                    },
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            val lockoutActive = state.pinLockoutRemainingMs > 0L

            if (state.pendingSharedItems.isNotEmpty()) {
                DmsNoticeBanner(
                    icon = Icons.Outlined.Info,
                    title = "${state.pendingSharedItems.size} SHARED ITEM(S) QUEUED IN RAM",
                    body = "Unlock the vault to inspect and encrypt the incoming shared item(s), or discard them.",
                    tone = BadgeTone.EMERALD
                )
            }

            if (lockoutActive) {
                DmsNoticeBanner(
                    icon = Icons.Filled.Warning,
                    title = "PIN BACKOFF · ${DmsFormatters.formatCountdown(state.pinLockoutRemainingMs)}",
                    body = "Repeated invalid PIN attempts triggered exponential lockout. Wait for the timer or use biometrics if enabled.",
                    tone = BadgeTone.AMBER
                )
            }

            DmsCard {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        if (it.length <= 16 && it.all(Char::isDigit)) {
                            pinInput = it
                            localError = null
                        }
                    },
                    enabled = !lockoutActive && !state.isBusy,
                    shape = RoundedCornerShape(10.dp),
                    label = {
                        Text(
                            if (state.policy.pinConfigured) "DMS PIN" else "New DMS PIN (4-16 digits)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_pin_input")
                )

                if (!state.policy.pinConfigured) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = {
                            if (it.length <= 16 && it.all(Char::isDigit)) {
                                confirmPinInput = it
                                localError = null
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        label = { Text("Confirm DMS PIN", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = dmsTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_pin_confirm_input")
                    )
                }

                localError?.let { err ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = err, color = DmsCrimson, style = MaterialTheme.typography.bodySmall)
                }

                if (state.policy.failedAuthCount > 0 && !lockoutActive) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Failed authentication attempts recorded: ${state.policy.failedAuthCount}",
                        color = DmsAmber,
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                DmsPrimaryButton(
                    text = when {
                        lockoutActive -> "Locked out (${DmsFormatters.formatCountdown(state.pinLockoutRemainingMs)})"
                        state.policy.pinConfigured -> "Unlock with PIN"
                        else -> "Set PIN & Open Vault"
                    },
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
                    testTag = "vault_unlock_submit_button",
                    modifier = Modifier.fillMaxWidth()
                )

                if (state.policy.pinConfigured &&
                    state.policy.biometricEnabled &&
                    state.biometricStatus == BiometricStatus.AVAILABLE
                ) {
                    Spacer(modifier = Modifier.height(10.dp))
                    DmsSecondaryButton(
                        text = "Unlock with Biometrics",
                        icon = Icons.Filled.Fingerprint,
                        onClick = onRequestBiometricUnlock,
                        testTag = "vault_biometric_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultItemRow(
    item: VaultItem,
    onPreview: () -> Unit,
    onEditMetadata: () -> Unit,
    onExport: () -> Unit,
    onErase: () -> Unit
) {
    val fileIcon = when {
        item.mimeType.startsWith("image/") -> Icons.Outlined.Image
        item.mimeType.startsWith("video/") -> Icons.Outlined.Videocam
        item.mimeType.contains("pdf") || item.mimeType.startsWith("text/") -> Icons.Outlined.Description
        else -> Icons.AutoMirrored.Outlined.InsertDriveFile
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DmsSurfaceRecessed)
                    .border(0.75.dp, DmsHairline, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = fileIcon,
                    contentDescription = item.mimeType,
                    tint = DmsTextPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayLabel,
                    color = DmsTextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${item.entity.opaqueAlias} · ${DmsFormatters.formatBytes(item.entity.sizeBytes)} · ${item.sanitizationCode}",
                    color = DmsTextSecondary,
                    fontFamily = IbmPlexMonoFontFamily,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onEditMetadata,
                modifier = Modifier.testTag("vault_item_edit_${item.entity.opaqueAlias}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit label, folder, and tags",
                    tint = DmsTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (item.folder.isNotBlank() || item.tags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.folder.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(DmsEmerald.copy(alpha = 0.12f))
                            .border(0.75.dp, DmsEmerald.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Folder,
                            contentDescription = "Folder",
                            tint = DmsEmerald,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = item.folder,
                            color = DmsEmerald,
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                item.tags.forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(DmsSurfaceRecessed)
                            .border(0.75.dp, DmsHairline, RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "#$tag",
                            color = DmsTextSecondary,
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "SHA ${item.entity.sha256Hash.take(12)} · ${if (item.entity.cryptoFormatVersion >= 2) "AAD-V2" else "V1"} · ${item.entity.encryptedFileName.take(16)}...",
            color = DmsTextMuted,
            fontFamily = IbmPlexMonoFontFamily,
            fontSize = 10.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val openLabel = if (item.mimeType.startsWith("image/") || item.mimeType.startsWith("text/") || item.mimeType.contains("pdf")) {
                "Open"
            } else {
                "View"
            }
            DmsSecondaryButton(
                text = openLabel,
                icon = Icons.Outlined.Visibility,
                onClick = onPreview,
                testTag = "vault_item_view_${item.entity.opaqueAlias}",
                modifier = Modifier.weight(1f)
            )
            DmsSecondaryButton(
                text = "Export",
                icon = Icons.Outlined.Download,
                onClick = onExport,
                testTag = "vault_item_export_${item.entity.opaqueAlias}",
                modifier = Modifier.weight(1f)
            )
            DmsDestructiveButton(
                text = "Erase",
                icon = Icons.Filled.DeleteForever,
                onClick = onErase,
                testTag = "vault_item_erase_${item.entity.opaqueAlias}",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EditVaultItemMetadataDialog(
    item: VaultItem,
    existingFolders: List<String>,
    onDismiss: () -> Unit,
    onSave: (label: String, folder: String, tags: List<String>) -> Unit
) {
    var labelInput by remember(item.entity.id) { mutableStateOf(item.displayLabel) }
    var folderInput by remember(item.entity.id) { mutableStateOf(item.folder) }
    var tagsInput by remember(item.entity.id) { mutableStateOf(item.tags.joinToString(", ")) }

    val quickFolders = remember(existingFolders) {
        (listOf("Personal", "IDs", "Finance", "Work") + existingFolders)
            .distinctBy { it.lowercase() }
            .take(8)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DmsSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Edit Encrypted Metadata",
                style = MaterialTheme.typography.titleLarge,
                color = DmsTextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Label, folder, and tags are sealed inside AES-256-GCM metadata and never stored as plaintext in SQLite.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { if (it.length <= 120) labelInput = it },
                    label = { Text("Display label", fontFamily = IbmPlexSansFontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_edit_label_input")
                )
                OutlinedTextField(
                    value = folderInput,
                    onValueChange = { if (it.length <= 40) folderInput = it },
                    label = { Text("Encrypted folder (optional)", fontFamily = IbmPlexSansFontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_edit_folder_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickFolders.forEach { preset ->
                        DmsChip(
                            label = preset,
                            selected = folderInput.equals(preset, ignoreCase = true),
                            onClick = {
                                folderInput = if (folderInput.equals(preset, ignoreCase = true)) "" else preset
                            },
                            testTag = "vault_edit_folder_preset_${preset.lowercase()}"
                        )
                    }
                }
                OutlinedTextField(
                    value = tagsInput,
                    onValueChange = { if (it.length <= 160) tagsInput = it },
                    label = { Text("Encrypted tags (comma-separated)", fontFamily = IbmPlexSansFontFamily) },
                    placeholder = { Text("passport, backup, urgent", color = DmsTextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_edit_tags_input")
                )
            }
        },
        confirmButton = {
            DmsPrimaryButton(
                text = "Save Metadata",
                enabled = labelInput.isNotBlank(),
                onClick = {
                    val parsedTags = tagsInput.split(",")
                        .map { it.trim().removePrefix("#") }
                        .filter { it.isNotBlank() }
                    onSave(labelInput.trim(), folderInput.trim(), parsedTags)
                },
                testTag = "vault_edit_save_button"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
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
