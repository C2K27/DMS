package io.github.c2k27.dms.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.crypto.MetadataSanitizer
import io.github.c2k27.dms.core.storage.VaultItem
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.components.dmsTextFieldColors
import io.github.c2k27.dms.ui.theme.DmsBackground
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsHairline
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSurface
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.IbmPlexMonoFontFamily
import java.io.File
import java.io.FileOutputStream

sealed class ActiveVaultViewer {
    data object Closed : ActiveVaultViewer()
    data class PhotoViewer(
        val item: VaultItem,
        val imageBytes: ByteArray
    ) : ActiveVaultViewer()

    data class NoteViewerEditor(
        val existingItem: VaultItem?,
        val initialTitle: String,
        val initialBody: String,
        val startInEditMode: Boolean
    ) : ActiveVaultViewer()

    data class PdfViewer(
        val item: VaultItem,
        val pdfBytes: ByteArray
    ) : ActiveVaultViewer()
}

@Composable
fun VaultPhotoViewerOverlay(
    viewer: ActiveVaultViewer.PhotoViewer,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val bitmap = remember(viewer.item.entity.id, viewer.imageBytes.size) {
        BitmapFactory.decodeByteArray(viewer.imageBytes, 0, viewer.imageBytes.size)
    }

    DisposableEffect(bitmap) {
        onDispose {
            bitmap?.recycle()
        }
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DmsPureBlack)
    ) {
        Column(modifier = Modifier.background(DmsSurface)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("viewer_photo_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close encrypted photo viewer",
                        tint = DmsTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = viewer.item.displayLabel,
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${viewer.item.entity.opaqueAlias} · PINCH TO ZOOM · ZERO TEMP FILES",
                        color = DmsTextMuted,
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(text = "RAM ONLY", tone = BadgeTone.EMERALD)
            }
            HorizontalDivider(thickness = 0.75.dp, color = DmsHairline)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(DmsPureBlack)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        offset = if (nextScale > 1f) {
                            Offset(offset.x + pan.x, offset.y + pan.y)
                        } else {
                            Offset.Zero
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null && !bitmap.isRecycled) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Decrypted vault photo in memory",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = DmsCrimson,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Unable to decode image in memory",
                        color = DmsCrimson,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Image format may require SAF export to view.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
fun VaultNoteEditorOverlay(
    editor: ActiveVaultViewer.NoteViewerEditor,
    isBusy: Boolean,
    onSave: (VaultItem?, String, String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    var isEditing by remember(editor) { mutableStateOf(editor.startInEditMode) }
    var titleInput by remember(editor) { mutableStateOf(editor.initialTitle) }
    var bodyInput by remember(editor) { mutableStateOf(editor.initialBody) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DmsBackground)
    ) {
        Column(modifier = Modifier.background(DmsSurface)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("viewer_note_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close encrypted note",
                        tint = DmsTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            editor.existingItem == null -> "New Encrypted Note"
                            isEditing -> "Edit Note"
                            else -> editor.existingItem.displayLabel
                        },
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "AES-256-GCM · RAM ONLY · ZERO TEMP FILES",
                        color = DmsTextMuted,
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 10.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (!isEditing) {
                    DmsSecondaryButton(
                        text = "Edit",
                        icon = Icons.Filled.Edit,
                        onClick = { isEditing = true },
                        testTag = "viewer_note_edit_button"
                    )
                } else {
                    DmsPrimaryButton(
                        text = "Seal",
                        icon = Icons.Filled.Save,
                        enabled = !isBusy && bodyInput.isNotEmpty(),
                        onClick = { onSave(editor.existingItem, titleInput, bodyInput) },
                        testTag = "viewer_note_save_button"
                    )
                }
            }
            HorizontalDivider(thickness = 0.75.dp, color = DmsHairline)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isEditing) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    shape = RoundedCornerShape(10.dp),
                    label = { Text("Note title (encrypted metadata)", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_editor_title_input")
                )

                OutlinedTextField(
                    value = bodyInput,
                    onValueChange = { bodyInput = it },
                    shape = RoundedCornerShape(10.dp),
                    label = { Text("Encrypted note body", style = MaterialTheme.typography.bodySmall) },
                    minLines = 14,
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_editor_body_input")
                )
            } else {
                Text(
                    text = titleInput,
                    color = DmsTextPrimary,
                    style = MaterialTheme.typography.headlineSmall
                )
                DmsDivider()
                Text(
                    text = bodyInput.ifBlank { "(Empty note)" },
                    color = if (bodyInput.isBlank()) DmsTextMuted else DmsTextPrimary,
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 24.sp
                )
            }
        }
    }
}

@Composable
fun VaultPdfViewerOverlay(
    viewer: ActiveVaultViewer.PdfViewer,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    var pageIndex by remember(viewer.item.entity.id) { mutableIntStateOf(0) }
    var scale by remember(viewer.item.entity.id) { mutableFloatStateOf(1f) }
    var offset by remember(viewer.item.entity.id) { mutableStateOf(Offset.Zero) }

    val rendererHandle = remember(viewer.item.entity.id, viewer.pdfBytes.size) {
        runCatching {
            val pdfDir = File(context.cacheDir, "dms_ram_pdf").apply { mkdirs() }
            val tempFile = File(pdfDir, "pdf_${MetadataSanitizer.randomHex(8)}.pdf")
            FileOutputStream(tempFile).use { it.write(viewer.pdfBytes) }
            val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            tempFile.delete()
            val renderer = PdfRenderer(pfd)
            pfd to renderer
        }.getOrNull()
    }

    DisposableEffect(rendererHandle) {
        onDispose {
            runCatching { rendererHandle?.second?.close() }
            runCatching { rendererHandle?.first?.close() }
        }
    }

    val pageCount = rendererHandle?.second?.pageCount ?: 0
    val safePageIndex = if (pageCount > 0) pageIndex.coerceIn(0, pageCount - 1) else 0

    val pageBitmap = remember(rendererHandle, safePageIndex) {
        val renderer = rendererHandle?.second ?: return@remember null
        if (renderer.pageCount <= 0) return@remember null
        runCatching {
            renderer.openPage(safePageIndex).use { page ->
                val targetWidth = (page.width * 2).coerceIn(720, 1800)
                val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                val targetHeight = (targetWidth * aspect).toInt().coerceIn(720, 2600)
                val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }.getOrNull()
    }

    DisposableEffect(pageBitmap) {
        onDispose {
            pageBitmap?.recycle()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DmsPureBlack)
    ) {
        Column(modifier = Modifier.background(DmsSurface)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("viewer_pdf_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close encrypted PDF viewer",
                        tint = DmsTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = viewer.item.displayLabel,
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${viewer.item.entity.opaqueAlias} · UNLINKED FD · ZERO EXTERNAL HANDOFF",
                        color = DmsTextMuted,
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(text = "PDF RAM", tone = BadgeTone.EMERALD)
            }
            HorizontalDivider(thickness = 0.75.dp, color = DmsHairline)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(DmsPureBlack)
                .pointerInput(safePageIndex) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1f) {
                            Offset(offset.x + pan.x, offset.y + pan.y)
                        } else {
                            Offset.Zero
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (pageBitmap != null && !pageBitmap.isRecycled) {
                Image(
                    bitmap = pageBitmap.asImageBitmap(),
                    contentDescription = "Decrypted PDF page ${safePageIndex + 1} of $pageCount",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = DmsCrimson,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Unable to render PDF in memory",
                        color = DmsCrimson,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Password-protected or malformed PDFs require SAF export.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (pageCount > 0) {
            Column(modifier = Modifier.background(DmsSurface)) {
                HorizontalDivider(thickness = 0.75.dp, color = DmsHairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DmsSecondaryButton(
                        text = "Prev",
                        icon = Icons.AutoMirrored.Filled.NavigateBefore,
                        enabled = safePageIndex > 0,
                        onClick = {
                            if (safePageIndex > 0) {
                                pageIndex = safePageIndex - 1
                                scale = 1f
                                offset = Offset.Zero
                            }
                        },
                        testTag = "viewer_pdf_prev_button"
                    )

                    Text(
                        text = "PAGE %02d / %02d".format(safePageIndex + 1, pageCount),
                        color = DmsTextPrimary,
                        fontFamily = IbmPlexMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp
                    )

                    DmsSecondaryButton(
                        text = "Next",
                        icon = Icons.AutoMirrored.Filled.NavigateNext,
                        enabled = safePageIndex < pageCount - 1,
                        onClick = {
                            if (safePageIndex < pageCount - 1) {
                                pageIndex = safePageIndex + 1
                                scale = 1f
                                offset = Offset.Zero
                            }
                        },
                        testTag = "viewer_pdf_next_button"
                    )
                }
            }
        }
    }
}
