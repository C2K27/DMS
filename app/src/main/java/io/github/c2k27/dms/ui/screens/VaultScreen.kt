package io.github.c2k27.dms.ui.screens

import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.crypto.BiometricStatus
import io.github.c2k27.dms.core.protection.StealthMultiTapDetector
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
    onStealthDuressLogoTriggered: () -> Unit,
    onTryCompleteShakeSecondGate: () -> Boolean,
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
    onOpenBackupScreen: () -> Unit,
    onDismissQuickSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.sessionActive) {
        VaultAuthGate(
            state = state,
            onConfigurePin = onConfigurePin,
            onUnlockWithPin = onUnlockWithPin,
            onRequestBiometricUnlock = onRequestBiometricUnlock,
            onStealthDuressLogoTriggered = onStealthDuressLogoTriggered,
            onTryCompleteShakeSecondGate = onTryCompleteShakeSecondGate,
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

    val pinDone = state.policy.pinConfigured
    val hasItemDone = state.vaultItems.isNotEmpty()
    val hasBackupSaved = state.policy.lastBackupTimestamp > 0L
    val hasBackupTested = state.policy.lastBackupHealthPassed && state.policy.lastAnyBackupTestTimestamp > 0L
    val backupStepDone = hasBackupSaved && hasBackupTested
    val showQuickSetup = !state.policy.quickSetupDismissed &&
        !state.isDecoySession &&
        !(pinDone && hasItemDone && backupStepDone)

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
                            text = "Shared Files Ready",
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
                        text = "Save these shared items privately into your vault, or discard them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DmsTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    state.pendingSharedItems.take(4).forEach { share ->
                        val desc = when (share) {
                            is PendingShareItem.SharedUri -> "File · ${friendlyTypeLabel(share.mimeType)}"
                            is PendingShareItem.SharedText -> "Note · ${share.title}"
                        }
                        Text(
                            text = "• $desc",
                            style = MaterialTheme.typography.bodySmall,
                            color = DmsTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.pendingSharedItems.size > 4) {
                        Text(
                            text = "+ ${state.pendingSharedItems.size - 4} more",
                            style = MaterialTheme.typography.bodySmall,
                            color = DmsTextMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DmsPrimaryButton(
                            text = "Save to Vault",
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

        // Short 3-Step Quick Setup Guide
        if (showQuickSetup) {
            item(key = "vault_quick_setup") {
                QuickSetupGuideCard(
                    pinDone = pinDone,
                    hasItemDone = hasItemDone,
                    hasBackupSaved = hasBackupSaved,
                    hasBackupTested = hasBackupTested,
                    onAddFile = { importLauncher.launch(arrayOf("*/*")) },
                    onOpenBackup = onOpenBackupScreen,
                    onDismiss = onDismissQuickSetup
                )
            }
        }

        // Clean Vault Header & Everyday Action Bar
        item(key = "vault_header_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PRIVATE VAULT",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsEmerald
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Your Files",
                            style = MaterialTheme.typography.headlineMedium,
                            color = DmsTextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when (state.vaultItems.size) {
                                0 -> "No files saved yet"
                                1 -> "1 encrypted item on this phone"
                                else -> "${state.vaultItems.size} encrypted items on this phone"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DmsTextSecondary
                        )
                    }
                    StatusBadge(text = "UNLOCKED", tone = BadgeTone.EMERALD)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DmsPrimaryButton(
                        text = "Add File",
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
                        Icon(
                            Icons.Filled.CameraAlt,
                            contentDescription = "Take private photo",
                            modifier = Modifier.size(18.dp)
                        )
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
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = "Lock vault",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Search & Filter Bar (only when items exist)
        if (state.vaultItems.isNotEmpty()) {
            item(key = "vault_search_filter") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.vaultSearchQuery,
                        onValueChange = onSearchQueryChange,
                        shape = RoundedCornerShape(12.dp),
                        placeholder = {
                            Text(
                                text = "Search files, folders, or tags",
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
                                label = "All Folders",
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

        // File List or Friendly Empty State
        item(key = "vault_list_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.vaultItems.isNotEmpty()) {
                    SectionHeader(
                        title = "Saved Items",
                        trailing = if (state.vaultItems.size != filteredItems.size) {
                            "${filteredItems.size} OF ${state.vaultItems.size}"
                        } else {
                            "${state.vaultItems.size} TOTAL"
                        }
                    )
                }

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
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Your vault is empty",
                                style = MaterialTheme.typography.titleMedium,
                                color = DmsTextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Add photos, documents, videos, or private notes. Files are copied in with location data stripped, and camera photos never appear in your phone gallery.",
                                color = DmsTextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                } else if (filteredItems.isEmpty()) {
                    DmsCard {
                        Text(
                            text = "No matching files",
                            style = MaterialTheme.typography.titleSmall,
                            color = DmsTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Try clearing your search or switching filters to see all ${state.vaultItems.size} item(s).",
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
                    text = "Erase All Vault Files",
                    icon = Icons.Filled.DeleteForever,
                    onClick = { showEraseAllDialog = true },
                    testTag = "vault_erase_all_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // Single-file Delete Dialog
    itemToErase?.let { target ->
        AlertDialog(
            onDismissRequest = { itemToErase = null },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Delete File Permanently?",
                    color = DmsCrimson,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "This permanently destroys '${target.displayLabel}' and its encryption key inside DMS. Any original copy outside DMS is not affected.",
                    color = DmsTextPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                DmsDestructiveButton(
                    text = "Delete Forever",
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

    // Full-vault Erase Dialog
    if (showEraseAllDialog) {
        AlertDialog(
            onDismissRequest = { showEraseAllDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Erase All Vault Files?",
                    color = DmsCrimson,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!state.policy.isBackupRecent) {
                        DmsNoticeBanner(
                            icon = Icons.Filled.Warning,
                            title = "NO RECENT BACKUP",
                            body = "Save an offline backup first if you ever want to restore these files.",
                            tone = BadgeTone.CRIMSON
                        )
                    }
                    Text(
                        text = "This permanently destroys your local encryption keys and all ${state.vaultItems.size} file(s) in DMS. This cannot be undone.",
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                DmsDestructiveButton(
                    text = "Erase Everything",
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

    // Rename, Folder & Tags Dialog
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
private fun QuickSetupGuideCard(
    pinDone: Boolean,
    hasItemDone: Boolean,
    hasBackupSaved: Boolean,
    hasBackupTested: Boolean,
    onAddFile: () -> Unit,
    onOpenBackup: () -> Unit,
    onDismiss: () -> Unit
) {
    val backupDone = hasBackupSaved && hasBackupTested
    val completed = listOf(pinDone, hasItemDone, backupDone).count { it }
    DmsCard(activeFocus = true, modifier = Modifier.testTag("vault_quick_setup_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Quick Setup ($completed/3)",
                style = MaterialTheme.typography.titleMedium,
                color = DmsTextPrimary
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("vault_quick_setup_dismiss")
            ) {
                Text(
                    text = "Hide",
                    color = DmsTextSecondary,
                    fontFamily = IbmPlexSansFontFamily,
                    fontSize = 13.sp
                )
            }
        }

        QuickSetupStepRow(
            done = pinDone,
            title = "1. Set vault PIN",
            actionLabel = null,
            onAction = null
        )
        HorizontalDivider(thickness = 0.75.dp, color = DmsHairline)
        QuickSetupStepRow(
            done = hasItemDone,
            title = "2. Add a file or note",
            actionLabel = if (!hasItemDone) "Add" else null,
            onAction = if (!hasItemDone) onAddFile else null,
            actionTag = "quick_setup_add_file"
        )
        HorizontalDivider(thickness = 0.75.dp, color = DmsHairline)
        QuickSetupStepRow(
            done = backupDone,
            title = if (hasBackupSaved && !hasBackupTested) {
                "3. Test your offline backup"
            } else {
                "3. Save & test offline backup"
            },
            actionLabel = when {
                backupDone -> null
                hasBackupSaved -> "Test"
                else -> "Back Up"
            },
            onAction = if (!backupDone) onOpenBackup else null,
            actionTag = "quick_setup_open_backup"
        )
    }
}

@Composable
private fun QuickSetupStepRow(
    done: Boolean,
    title: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    actionTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (done) "Completed" else "Pending",
                tint = if (done) DmsEmerald else DmsTextMuted,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (done) DmsTextMuted else DmsTextPrimary,
                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = (if (actionTag != null) Modifier.testTag(actionTag) else Modifier)
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Text(
                    text = actionLabel,
                    color = DmsEmerald,
                    fontFamily = IbmPlexSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun VaultAuthGate(
    state: DmsUiState,
    onConfigurePin: (String) -> Unit,
    onUnlockWithPin: (String) -> Unit,
    onRequestBiometricUnlock: () -> Unit,
    onStealthDuressLogoTriggered: () -> Unit,
    onTryCompleteShakeSecondGate: () -> Boolean,
    modifier: Modifier = Modifier
) {
    var pinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val stealthTapDetector = remember { StealthMultiTapDetector() }
    val stealthInteractionSource = remember { MutableInteractionSource() }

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
                // Stealth lock emblem: serves as 1-tap second gate after a locked-screen shake,
                // or 7-tap stealth wipe target (48dp accessible touch area, zero ripple or counter).
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            interactionSource = stealthInteractionSource,
                            indication = null
                        ) {
                            if (state.isDuressGestureDryRunActive) return@clickable
                            if (onTryCompleteShakeSecondGate()) {
                                pinInput = ""
                                confirmPinInput = ""
                                localError = null
                                stealthTapDetector.reset()
                                return@clickable
                            }
                            if (state.policy.duressLogoTapGestureEnabled &&
                                stealthTapDetector.recordTap(SystemClock.elapsedRealtime())
                            ) {
                                pinInput = ""
                                confirmPinInput = ""
                                localError = null
                                onStealthDuressLogoTriggered()
                            }
                        }
                        .testTag("vault_lock_logo_stealth_target"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    DmsLogoMark(size = 40.dp)
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (state.policy.pinConfigured) "Unlock Vault" else "Create Your PIN",
                    style = MaterialTheme.typography.displaySmall,
                    color = DmsTextPrimary
                )
                Text(
                    text = if (state.policy.pinConfigured) {
                        if (state.vaultFileCount == 0) {
                            "Your files stay encrypted and offline on this phone."
                        } else {
                            "${state.vaultFileCount} private item(s) locked on this phone."
                        }
                    } else {
                        "Choose a 4 to 16 digit PIN to lock your private files. Everything stays offline on this phone with no accounts."
                    },
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            val lockoutActive = state.pinLockoutRemainingMs > 0L

            if (state.policy.usbConnectWipeEnabled && state.usbWipeGraceRemainingMs > 0L) {
                DmsNoticeBanner(
                    icon = Icons.Filled.Warning,
                    title = "USB ${state.policy.usbWipeTarget.shortBadge} IN ${DmsFormatters.formatCountdown(state.usbWipeGraceRemainingMs)}",
                    body = "Enter your primary PIN or use biometrics before the countdown reaches zero to cancel this accidental USB wipe.",
                    tone = BadgeTone.CRIMSON,
                    modifier = Modifier.testTag("vault_usb_wipe_countdown_banner")
                )
            }

            if (state.pendingSharedItems.isNotEmpty()) {
                DmsNoticeBanner(
                    icon = Icons.Outlined.Info,
                    title = "${state.pendingSharedItems.size} SHARED ITEM(S) WAITING",
                    body = "Unlock to save your shared files into the vault.",
                    tone = BadgeTone.EMERALD
                )
            }

            if (lockoutActive) {
                DmsNoticeBanner(
                    icon = Icons.Filled.Warning,
                    title = "TOO MANY ATTEMPTS · WAIT ${DmsFormatters.formatCountdown(state.pinLockoutRemainingMs)}",
                    body = "PIN entry is temporarily paused after repeated wrong tries. Wait for the countdown or use biometrics if enabled.",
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
                            if (state.policy.pinConfigured) "Enter PIN" else "Choose a PIN (4 to 16 digits)",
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
                        label = { Text("Confirm PIN", style = MaterialTheme.typography.bodySmall) },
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
                        text = "Wrong PIN attempts: ${state.policy.failedAuthCount}",
                        color = DmsAmber,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                DmsPrimaryButton(
                    text = when {
                        lockoutActive -> "Wait ${DmsFormatters.formatCountdown(state.pinLockoutRemainingMs)}"
                        state.policy.pinConfigured -> "Unlock"
                        else -> "Create PIN & Open"
                    },
                    onClick = {
                        if (state.policy.pinConfigured) {
                            onUnlockWithPin(pinInput)
                            pinInput = ""
                        } else {
                            when {
                                pinInput.length < 4 -> localError = "Please enter at least 4 digits."
                                pinInput != confirmPinInput -> localError = "PINs do not match."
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
                        text = "Unlock with Fingerprint / Face",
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
                    contentDescription = friendlyTypeLabel(item.mimeType),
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
                    text = "${friendlyTypeLabel(item.mimeType)} · ${DmsFormatters.formatBytes(item.entity.sizeBytes)}",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall,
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
                    contentDescription = "Rename or organize item",
                    tint = DmsTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (item.folder.isNotBlank() || item.tags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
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
                            .padding(horizontal = 8.dp, vertical = 4.dp),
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
                            fontFamily = IbmPlexSansFontFamily,
                            fontSize = 11.sp,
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
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "#$tag",
                            color = DmsTextSecondary,
                            fontFamily = IbmPlexSansFontFamily,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DmsSecondaryButton(
                text = "Open",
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
                text = "Delete",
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
                text = "Rename & Organize",
                style = MaterialTheme.typography.titleLarge,
                color = DmsTextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "File names, folders, and tags stay encrypted when your vault is locked.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { if (it.length <= 120) labelInput = it },
                    label = { Text("File name", fontFamily = IbmPlexSansFontFamily) },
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
                    label = { Text("Folder (optional)", fontFamily = IbmPlexSansFontFamily) },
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
                    label = { Text("Tags (comma-separated)", fontFamily = IbmPlexSansFontFamily) },
                    placeholder = { Text("passport, backup, urgent", color = DmsTextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_edit_tags_input")
                )
                Text(
                    text = "ID ${item.entity.opaqueAlias} · SHA ${item.entity.sha256Hash.take(12)}",
                    color = DmsTextMuted,
                    fontFamily = IbmPlexMonoFontFamily,
                    fontSize = 10.sp
                )
            }
        },
        confirmButton = {
            DmsPrimaryButton(
                text = "Save",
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

private fun friendlyTypeLabel(mimeType: String): String {
    val m = mimeType.lowercase()
    return when {
        m.startsWith("image/") -> "Photo"
        m.startsWith("video/") -> "Video"
        m.startsWith("text/") -> "Note"
        m.contains("pdf") -> "PDF"
        else -> "File"
    }
}
