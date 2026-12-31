package io.github.c2k27.dms.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.storage.VaultItem
import io.github.c2k27.dms.ui.PendingShareItem
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsChip
import io.github.c2k27.dms.ui.components.DmsDestructiveButton
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.components.dmsTextFieldColors
import io.github.c2k27.dms.ui.components.spatialPressScale
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsDialogSurface
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsHairline
import io.github.c2k27.dms.ui.theme.DmsSurfaceRecessed
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.IbmPlexMonoFontFamily
import io.github.c2k27.dms.ui.theme.IbmPlexSansFontFamily
import androidx.compose.ui.graphics.Color

@Composable
internal fun PendingSharesCard(
    pendingSharedItems: List<PendingShareItem>,
    isBusy: Boolean,
    onImportPendingShares: () -> Unit,
    onDiscardPendingShares: () -> Unit
) {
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
                text = "${pendingSharedItems.size} READY",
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
        pendingSharedItems.take(4).forEach { share ->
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
        if (pendingSharedItems.size > 4) {
            Text(
                text = "+ ${pendingSharedItems.size - 4} more",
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
                enabled = !isBusy,
                testTag = "vault_import_shares_button",
                modifier = Modifier.weight(1f)
            )
            DmsSecondaryButton(
                text = "Discard",
                onClick = onDiscardPendingShares,
                enabled = !isBusy,
                accentTextColor = DmsTextSecondary,
                testTag = "vault_discard_shares_button"
            )
        }
    }
}

@Composable
internal fun QuickSetupGuideCard(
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
internal fun BulkSelectionActionBar(
    selectedCount: Int,
    totalVisibleCount: Int,
    isBusy: Boolean,
    onToggleSelectAll: () -> Unit,
    onMoveSelected: () -> Unit,
    onTagSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onExitSelectionMode: () -> Unit
) {
    val allSelected = totalVisibleCount > 0 && selectedCount >= totalVisibleCount
    DmsCard(
        activeFocus = true,
        modifier = Modifier.testTag("vault_bulk_action_bar")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$selectedCount Selected",
                    style = MaterialTheme.typography.titleMedium,
                    color = DmsTextPrimary
                )
                Text(
                    text = "Tap items to select or use a bulk action below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DmsTextSecondary
                )
            }
            TextButton(
                onClick = onToggleSelectAll,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("vault_bulk_select_all_button")
            ) {
                Text(
                    text = if (allSelected) "Clear" else "Select All",
                    color = DmsEmerald,
                    fontFamily = IbmPlexSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
            IconButton(
                onClick = onExitSelectionMode,
                modifier = Modifier.testTag("vault_bulk_exit_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Exit selection mode",
                    tint = DmsTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DmsSecondaryButton(
                text = "Move",
                icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                onClick = onMoveSelected,
                enabled = selectedCount > 0 && !isBusy,
                testTag = "vault_bulk_move_button",
                modifier = Modifier.weight(1f)
            )
            DmsSecondaryButton(
                text = "Tag",
                icon = Icons.AutoMirrored.Outlined.Label,
                onClick = onTagSelected,
                enabled = selectedCount > 0 && !isBusy,
                testTag = "vault_bulk_tag_button",
                modifier = Modifier.weight(1f)
            )
            DmsDestructiveButton(
                text = "Delete",
                icon = Icons.Filled.DeleteForever,
                onClick = onDeleteSelected,
                enabled = selectedCount > 0 && !isBusy,
                testTag = "vault_bulk_delete_button",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VaultItemRow(
    item: VaultItem,
    selectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onLongPressSelect: () -> Unit,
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

    val rowInteraction = remember { MutableInteractionSource() }
    val selectedBg by animateColorAsState(
        targetValue = if (selectionMode && isSelected) DmsEmerald.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label = "vault_row_bg"
    )
    val selectedBorder by animateColorAsState(
        targetValue = if (selectionMode && isSelected) DmsEmerald.copy(alpha = 0.55f) else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label = "vault_row_border"
    )
    val rowShape = RoundedCornerShape(12.dp)
    val containerModifier = Modifier
        .fillMaxWidth()
        .spatialPressScale(rowInteraction, pressedScale = 0.99f)
        .clip(rowShape)
        .background(selectedBg)
        .border(1.dp, selectedBorder, rowShape)
        .combinedClickable(
            interactionSource = rowInteraction,
            indication = null,
            onClick = { if (selectionMode) onToggleSelect() else onPreview() },
            onLongClick = { if (selectionMode) onToggleSelect() else onLongPressSelect() }
        )
        .padding(if (selectionMode && isSelected) 10.dp else 2.dp)

    Column(
        modifier = containerModifier.testTag("vault_item_row_${item.entity.opaqueAlias}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                    contentDescription = if (isSelected) "Selected" else "Not selected",
                    tint = if (isSelected) DmsEmerald else DmsTextMuted,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            val iconTint = when {
                item.mimeType.startsWith("text/") || item.mimeType.contains("pdf") -> DmsEmerald
                else -> DmsTextPrimary
            }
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
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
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
                    text = "${friendlyTypeLabel(item.mimeType).uppercase()} · ${DmsFormatters.formatBytes(item.entity.sizeBytes)}",
                    color = DmsTextMuted,
                    fontFamily = IbmPlexMonoFontFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selectionMode) {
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

        if (!selectionMode) {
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
}

@Composable
internal fun EditVaultItemMetadataDialog(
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
        containerColor = DmsDialogSurface,
        shape = RoundedCornerShape(18.dp),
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

@Composable
internal fun BulkMoveFolderDialog(
    selectedCount: Int,
    existingFolders: List<String>,
    onDismiss: () -> Unit,
    onConfirmMove: (String) -> Unit
) {
    var folderInput by remember { mutableStateOf("") }
    val quickFolders = remember(existingFolders) {
        (listOf("Personal", "IDs", "Finance", "Work") + existingFolders)
            .distinctBy { it.lowercase() }
            .take(8)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DmsDialogSurface,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(
                text = "Move $selectedCount Item(s)",
                style = MaterialTheme.typography.titleLarge,
                color = DmsTextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose a folder name for the selected items, or leave blank to remove them from folders.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = folderInput,
                    onValueChange = { if (it.length <= 40) folderInput = it },
                    label = { Text("Folder name", fontFamily = IbmPlexSansFontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_bulk_move_folder_input")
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
                            testTag = "vault_bulk_folder_preset_${preset.lowercase()}"
                        )
                    }
                }
            }
        },
        confirmButton = {
            DmsPrimaryButton(
                text = "Move Items",
                onClick = { onConfirmMove(folderInput.trim()) },
                testTag = "vault_bulk_move_confirm"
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

@Composable
internal fun BulkAddTagsDialog(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onConfirmTags: (List<String>) -> Unit
) {
    var tagsInput by remember { mutableStateOf("") }
    val parsedTags = remember(tagsInput) {
        tagsInput.split(",")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DmsDialogSurface,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(
                text = "Tag $selectedCount Item(s)",
                style = MaterialTheme.typography.titleLarge,
                color = DmsTextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Add one or more tags separated by commas. Existing tags on each item are kept.",
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = tagsInput,
                    onValueChange = { if (it.length <= 160) tagsInput = it },
                    label = { Text("Tags to add", fontFamily = IbmPlexSansFontFamily) },
                    placeholder = { Text("travel, receipts, 2026", color = DmsTextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_bulk_tags_input")
                )
            }
        },
        confirmButton = {
            DmsPrimaryButton(
                text = "Add Tags",
                enabled = parsedTags.isNotEmpty(),
                onClick = { onConfirmTags(parsedTags) },
                testTag = "vault_bulk_tags_confirm"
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

@Composable
internal fun BulkEraseConfirmDialog(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onConfirmErase: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DmsDialogSurface,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(
                text = "Delete $selectedCount Item(s) Permanently?",
                color = DmsCrimson,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = "This permanently destroys the $selectedCount selected item(s) inside DMS. Original copies outside DMS are unaffected.",
                color = DmsTextPrimary,
                style = MaterialTheme.typography.bodySmall
            )
        },
        confirmButton = {
            DmsDestructiveButton(
                text = "Delete $selectedCount",
                filled = true,
                onClick = onConfirmErase,
                testTag = "vault_bulk_erase_confirm"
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

internal fun friendlyTypeLabel(mimeType: String): String {
    val m = mimeType.lowercase()
    return when {
        m.startsWith("image/") -> "Photo"
        m.startsWith("video/") -> "Video"
        m.startsWith("text/") -> "Note"
        m.contains("pdf") -> "PDF"
        else -> "File"
    }
}
