package io.github.c2k27.dms.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.LockOpen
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.storage.VaultCategoryFilter
import io.github.c2k27.dms.core.storage.VaultItem
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsChip
import io.github.c2k27.dms.ui.components.DmsDestructiveButton
import io.github.c2k27.dms.ui.components.DmsLogoMark
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.SpatialEntrance
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.components.dmsTextFieldColors
import io.github.c2k27.dms.ui.components.spatialPressScale
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsDialogSurface
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsHairline
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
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
    onImportUris: (List<Uri>) -> Unit,
    onPrepareCameraCapture: () -> Pair<File, Uri>,
    onCameraCaptureComplete: (File, Boolean) -> Unit,
    onImportPendingShares: () -> Unit,
    onDiscardPendingShares: () -> Unit,
    onNewNote: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCategoryFilterChange: (VaultCategoryFilter) -> Unit,
    onFolderFilterChange: (String?) -> Unit,
    onUpdateItemMetadata: (VaultItem, String, String, List<String>) -> Unit,
    onBulkMoveItems: (List<VaultItem>, String) -> Unit,
    onBulkTagItems: (List<VaultItem>, List<String>) -> Unit,
    onBulkEraseItems: (List<VaultItem>) -> Unit,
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
    val surfaceKey = when {
        !state.sessionActive -> 0
        state.activeViewer is ActiveVaultViewer.PhotoViewer -> 1
        state.activeViewer is ActiveVaultViewer.NoteViewerEditor -> 2
        state.activeViewer is ActiveVaultViewer.PdfViewer -> 3
        else -> 4
    }

    if (surfaceKey != 4) {
        AnimatedContent(
            targetState = surfaceKey,
            transitionSpec = {
                (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                    scaleIn(animationSpec = tween(280, easing = FastOutSlowInEasing), initialScale = 0.965f)) togetherWith
                    (fadeOut(tween(170, easing = FastOutSlowInEasing)) +
                        scaleOut(animationSpec = tween(200, easing = FastOutSlowInEasing), targetScale = 1.025f))
            },
            label = "vault_surface_transition",
            modifier = modifier
        ) { target ->
            when (target) {
                0 -> VaultAuthGate(
                    state = state,
                    onConfigurePin = onConfigurePin,
                    onUnlockWithPin = onUnlockWithPin,
                    onRequestBiometricUnlock = onRequestBiometricUnlock,
                    onStealthDuressLogoTriggered = onStealthDuressLogoTriggered,
                    onTryCompleteShakeSecondGate = onTryCompleteShakeSecondGate
                )
                1 -> (state.activeViewer as? ActiveVaultViewer.PhotoViewer)?.let { viewer ->
                    VaultPhotoViewerOverlay(
                        viewer = viewer,
                        onClose = onCloseViewer
                    )
                }
                2 -> (state.activeViewer as? ActiveVaultViewer.NoteViewerEditor)?.let { viewer ->
                    VaultNoteEditorOverlay(
                        editor = viewer,
                        isBusy = state.isBusy,
                        onSave = onSaveNote,
                        onClose = onCloseViewer
                    )
                }
                3 -> (state.activeViewer as? ActiveVaultViewer.PdfViewer)?.let { viewer ->
                    VaultPdfViewerOverlay(
                        viewer = viewer,
                        onClose = onCloseViewer
                    )
                }
            }
        }
        return
    }

    val haptic = LocalHapticFeedback.current
    var pendingExportItem by remember { mutableStateOf<VaultItem?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var itemToErase by remember { mutableStateOf<VaultItem?>(null) }
    var itemToEdit by remember { mutableStateOf<VaultItem?>(null) }
    var showEraseAllDialog by remember { mutableStateOf(false) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var showBulkTagDialog by remember { mutableStateOf(false) }
    var showBulkEraseDialog by remember { mutableStateOf(false) }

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

    val selectedItems by remember(state.vaultItems, selectedIds) {
        derivedStateOf { state.vaultItems.filter { it.entity.id in selectedIds } }
    }

    LaunchedEffect(state.vaultItems) {
        val validIds = state.vaultItems.map { it.entity.id }.toSet()
        val pruned = selectedIds.intersect(validIds)
        if (pruned != selectedIds) {
            selectedIds = pruned
        }
        if (state.vaultItems.isEmpty() && selectionMode) {
            selectionMode = false
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportUris(uris)
        }
    }

    val multiDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportUris(uris)
        }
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

    SpatialEntrance(
        offsetYDp = 12f,
        modifier = modifier.fillMaxSize()
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (state.pendingSharedItems.isNotEmpty()) {
            item(key = "vault_pending_shares") {
                PendingSharesCard(
                    pendingSharedItems = state.pendingSharedItems,
                    isBusy = state.isBusy,
                    onImportPendingShares = onImportPendingShares,
                    onDiscardPendingShares = onDiscardPendingShares
                )
            }
        }

        if (showQuickSetup) {
            item(key = "vault_quick_setup") {
                QuickSetupGuideCard(
                    pinDone = pinDone,
                    hasItemDone = hasItemDone,
                    hasBackupSaved = hasBackupSaved,
                    hasBackupTested = hasBackupTested,
                    onAddFile = { multiDocumentLauncher.launch(arrayOf("*/*")) },
                    onOpenBackup = onOpenBackupScreen,
                    onDismiss = onDismissQuickSetup
                )
            }
        }

        item(key = "vault_header_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        text = "Photos",
                        icon = Icons.Filled.PhotoLibrary,
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        enabled = !state.isBusy,
                        testTag = "vault_photo_picker_button",
                        modifier = Modifier.weight(1f)
                    )
                    DmsSecondaryButton(
                        text = "Files",
                        icon = Icons.Filled.Add,
                        onClick = { multiDocumentLauncher.launch(arrayOf("*/*")) },
                        enabled = !state.isBusy,
                        testTag = "vault_import_button",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DmsSecondaryButton(
                        text = "New Note",
                        icon = Icons.AutoMirrored.Filled.NoteAdd,
                        onClick = onNewNote,
                        enabled = !state.isBusy,
                        testTag = "vault_new_note_button",
                        modifier = Modifier.weight(1f)
                    )
                    val cameraInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = {
                            val (file, uri) = onPrepareCameraCapture()
                            pendingCameraFile = file
                            cameraCaptureLauncher.launch(uri)
                        },
                        enabled = !state.isBusy,
                        interactionSource = cameraInteraction,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.9.dp, DmsHairline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = DmsSurfaceElevated.copy(alpha = 0.68f),
                            contentColor = DmsTextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .spatialPressScale(cameraInteraction)
                            .testTag("vault_camera_button")
                    ) {
                        Icon(
                            Icons.Filled.CameraAlt,
                            contentDescription = "Take private photo",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    val lockInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLockVault()
                        },
                        interactionSource = lockInteraction,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.9.dp, DmsHairline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = DmsSurfaceElevated.copy(alpha = 0.68f),
                            contentColor = DmsTextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .spatialPressScale(lockInteraction)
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

        if (state.vaultItems.isNotEmpty()) {
            item(key = "vault_search_filter") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.vaultSearchQuery,
                        onValueChange = onSearchQueryChange,
                        shape = RoundedCornerShape(10.dp),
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

        item(key = "vault_bulk_bar") {
            AnimatedVisibility(
                visible = selectionMode && state.vaultItems.isNotEmpty(),
                enter = expandVertically(spring()) + fadeIn(),
                exit = shrinkVertically(spring()) + fadeOut()
            ) {
                BulkSelectionActionBar(
                    selectedCount = selectedItems.size,
                    totalVisibleCount = filteredItems.size,
                    isBusy = state.isBusy,
                    onToggleSelectAll = {
                        val visibleIds = filteredItems.map { it.entity.id }.toSet()
                        selectedIds = if (selectedIds.containsAll(visibleIds) && visibleIds.isNotEmpty()) {
                            emptySet()
                        } else {
                            visibleIds
                        }
                    },
                    onMoveSelected = { showBulkMoveDialog = true },
                    onTagSelected = { showBulkTagDialog = true },
                    onDeleteSelected = { showBulkEraseDialog = true },
                    onExitSelectionMode = {
                        selectionMode = false
                        selectedIds = emptySet()
                    }
                )
            }
        }

        item(key = "vault_list_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.vaultItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Saved Items",
                                style = MaterialTheme.typography.titleMedium,
                                color = DmsTextPrimary
                            )
                            Text(
                                text = if (state.vaultItems.size != filteredItems.size) {
                                    "${filteredItems.size} of ${state.vaultItems.size} shown · Hold any item to select"
                                } else {
                                    "${state.vaultItems.size} total · Hold any item for bulk actions"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = DmsTextMuted
                            )
                        }
                        TextButton(
                            onClick = {
                                if (selectionMode) {
                                    selectionMode = false
                                    selectedIds = emptySet()
                                } else {
                                    selectionMode = true
                                    selectedIds = emptySet()
                                }
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("vault_toggle_select_mode_button")
                        ) {
                            Text(
                                text = if (selectionMode) "Done" else "Select",
                                color = DmsEmerald,
                                fontFamily = IbmPlexSansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                if (state.vaultItems.isEmpty()) {
                    DmsCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            DmsLogoMark(
                                size = 44.dp,
                                contentDescriptionText = "Empty vault"
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Your vault is empty",
                                style = MaterialTheme.typography.titleMedium,
                                color = DmsTextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Import batches of photos or files, take private camera shots, or write notes. Location and EXIF data are stripped automatically.",
                                color = DmsTextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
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
                                selectionMode = selectionMode,
                                isSelected = item.entity.id in selectedIds,
                                onToggleSelect = {
                                    selectedIds = if (item.entity.id in selectedIds) {
                                        selectedIds - item.entity.id
                                    } else {
                                        selectedIds + item.entity.id
                                    }
                                },
                                onLongPressSelect = {
                                    selectionMode = true
                                    selectedIds = selectedIds + item.entity.id
                                },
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

        if (state.vaultItems.isNotEmpty() && !selectionMode) {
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
    }

    itemToErase?.let { target ->
        AlertDialog(
            onDismissRequest = { itemToErase = null },
            containerColor = DmsDialogSurface,
            shape = RoundedCornerShape(18.dp),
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

    if (showEraseAllDialog) {
        AlertDialog(
            onDismissRequest = { showEraseAllDialog = false },
            containerColor = DmsDialogSurface,
            shape = RoundedCornerShape(18.dp),
            title = {
                Text(
                    text = "Erase All Vault Files?",
                    color = DmsCrimson,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!state.policy.isBackupRecent && !state.isDecoySession) {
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

    if (showBulkMoveDialog) {
        BulkMoveFolderDialog(
            selectedCount = selectedItems.size,
            existingFolders = state.availableVaultFolders,
            onDismiss = { showBulkMoveDialog = false },
            onConfirmMove = { targetFolder ->
                onBulkMoveItems(selectedItems, targetFolder)
                showBulkMoveDialog = false
                selectionMode = false
                selectedIds = emptySet()
            }
        )
    }

    if (showBulkTagDialog) {
        BulkAddTagsDialog(
            selectedCount = selectedItems.size,
            onDismiss = { showBulkTagDialog = false },
            onConfirmTags = { tags ->
                onBulkTagItems(selectedItems, tags)
                showBulkTagDialog = false
                selectionMode = false
                selectedIds = emptySet()
            }
        )
    }

    if (showBulkEraseDialog) {
        BulkEraseConfirmDialog(
            selectedCount = selectedItems.size,
            onDismiss = { showBulkEraseDialog = false },
            onConfirmErase = {
                onBulkEraseItems(selectedItems)
                showBulkEraseDialog = false
                selectionMode = false
                selectedIds = emptySet()
            }
        )
    }
}
