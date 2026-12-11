package io.github.c2k27.dms.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext
import io.github.c2k27.dms.core.crypto.MetadataSanitizer
import io.github.c2k27.dms.core.storage.VaultItem
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.StatusBadge
import java.io.File
import java.io.FileOutputStream
import io.github.c2k27.dms.ui.theme.DmsBackground
import io.github.c2k27.dms.ui.theme.DmsBorder
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSurface
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.JetBrainsMonoFontFamily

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

/**
 * Full-screen RAM-only encrypted image viewer under FLAG_SECURE.
 * Decodes directly from volatile byte array and recycles the Bitmap on close.
 */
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
        // Utilitarian Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DmsSurface)
                .border(1.dp, DmsBorder)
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
                    color = DmsTextSecondary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadge(text = "RAM ONLY", tone = BadgeTone.EMERALD)
        }

        // Zoomable / Pannable Image Surface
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
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "UNABLE TO DECODE IMAGE IN MEMORY",
                        color = DmsCrimson,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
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

/**
 * Full-screen RAM-only encrypted note reader & editor.
 * Seals UTF-8 text directly into AES-256-GCM vault objects with zero temp-cache output.
 */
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
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DmsSurface)
                .border(1.dp, DmsBorder)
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
                        editor.existingItem == null -> "NEW ENCRYPTED NOTE"
                        isEditing -> "EDIT ENCRYPTED NOTE"
                        else -> editor.existingItem.displayLabel
                    },
                    color = DmsTextPrimary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "AES-256-GCM · RAM ONLY · ZERO TEMP FILES",
                    color = DmsTextSecondary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            if (!isEditing) {
                OutlinedButton(
                    onClick = { isEditing = true },
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DmsBorder),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("viewer_note_edit_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("EDIT", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            } else {
                Button(
                    onClick = { onSave(editor.existingItem, titleInput, bodyInput) },
                    enabled = !isBusy && bodyInput.isNotEmpty(),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DmsEmerald,
                        contentColor = DmsPureBlack
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("viewer_note_save_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("SEAL", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isEditing) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Note Title (Encrypted in Metadata)", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DmsEmerald,
                        unfocusedBorderColor = DmsBorder,
                        focusedTextColor = DmsTextPrimary,
                        unfocusedTextColor = DmsTextPrimary,
                        focusedContainerColor = DmsPureBlack,
                        unfocusedContainerColor = DmsPureBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_editor_title_input")
                )

                OutlinedTextField(
                    value = bodyInput,
                    onValueChange = { bodyInput = it },
                    label = { Text("Encrypted Note Body", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp) },
                    minLines = 12,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DmsEmerald,
                        unfocusedBorderColor = DmsBorder,
                        focusedTextColor = DmsTextPrimary,
                        unfocusedTextColor = DmsTextPrimary,
                        focusedContainerColor = DmsPureBlack,
                        unfocusedContainerColor = DmsPureBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_editor_body_input")
                )
            } else {
                Text(
                    text = titleInput,
                    color = DmsTextPrimary,
                    style = MaterialTheme.typography.titleMedium
                )
                DmsDivider()
                Text(
                    text = bodyInput.ifBlank { "(Empty note)" },
                    color = if (bodyInput.isBlank()) DmsTextMuted else DmsTextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 22.sp
                )
            }
        }
    }
}

/**
 * Full-screen in-app PDF viewer rendered via Android's native PdfRenderer over an immediately
 * unlinked private file descriptor (zero persistent plaintext on disk, zero external app handoff).
 */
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
            // Unlink path immediately while kernel FD remains valid until closed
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
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DmsSurface)
                .border(1.dp, DmsBorder)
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
                    color = DmsTextSecondary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadge(text = "PDF RAM", tone = BadgeTone.EMERALD)
        }

        // PDF Page Viewport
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
                        .padding(12.dp)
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
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "UNABLE TO RENDER PDF IN MEMORY",
                        color = DmsCrimson,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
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

        // Page Controls Bar
        if (pageCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DmsSurface)
                    .border(1.dp, DmsBorder)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        if (safePageIndex > 0) {
                            pageIndex = safePageIndex - 1
                            scale = 1f
                            offset = Offset.Zero
                        }
                    },
                    enabled = safePageIndex > 0,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DmsBorder),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("viewer_pdf_prev_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("PREV", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }

                Text(
                    text = "PAGE %02d / %02d".format(safePageIndex + 1, pageCount),
                    color = DmsTextPrimary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )

                OutlinedButton(
                    onClick = {
                        if (safePageIndex < pageCount - 1) {
                            pageIndex = safePageIndex + 1
                            scale = 1f
                            offset = Offset.Zero
                        }
                    },
                    enabled = safePageIndex < pageCount - 1,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DmsBorder),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("viewer_pdf_next_button")
                ) {
                    Text("NEXT", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                    Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
