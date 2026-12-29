package io.github.c2k27.dms.core.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import io.github.c2k27.dms.core.crypto.MetadataSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

data class BatchImportReport(
    val importedCount: Int,
    val failedCount: Int,
    val lastImportedItem: VaultItem? = null
)

data class BatchOperationReport(
    val affectedCount: Int,
    val failedCount: Int
)

class DecoyVaultRepository(
    private val context: Context,
    private val decoyFileDao: DecoyFileDao
) {
    private val decoyDir: File
        get() = File(context.filesDir, "dms_decoy_vault").apply { mkdirs() }

    val activeDecoyItems: Flow<List<VaultItem>> = decoyFileDao.observeAll().map { entities ->
        entities.map { it.toVaultItem() }
    }

    suspend fun getAllDecoyItemsOnce(): List<VaultItem> = withContext(Dispatchers.IO) {
        decoyFileDao.getAllOnce().map { it.toVaultItem() }
    }

    suspend fun seedRealisticStarterNotes(): Int = withContext(Dispatchers.IO) {
        val existingLabels = decoyFileDao.getAllOnce()
            .map { it.displayLabel.lowercase() }
            .toSet()

        val starters = listOf(
            StarterDecoyNote(
                title = "Grocery List.txt",
                folder = "Personal",
                tags = listOf("errands", "weekly"),
                body = """
                    Weekly Groceries:
                    - Oats, Greek yogurt, berries
                    - Eggs, sourdough bread, olive oil
                    - Chicken breast, spinach, cherry tomatoes
                    - Coffee beans, almond milk
                    - Dish soap and paper towels
                """.trimIndent()
            ),
            StarterDecoyNote(
                title = "Weekend Packing List.txt",
                folder = "Travel",
                tags = listOf("trip", "checklist"),
                body = """
                    Carry-on Checklist:
                    - Phone charger and power bank
                    - Rain jacket and walking shoes
                    - Toothbrush, sunscreen, travel toiletries
                    - Headphones and sunglasses
                    - Reusable water bottle
                """.trimIndent()
            ),
            StarterDecoyNote(
                title = "Home Maintenance Notes.txt",
                folder = "Home",
                tags = listOf("house", "schedule"),
                body = """
                    Quarterly Reminders:
                    - Replace HVAC air filter (16x25x1)
                    - Test smoke detector batteries
                    - Clean dryer lint duct
                    - Check tire pressure before highway drive
                """.trimIndent()
            ),
            StarterDecoyNote(
                title = "Books and Podcasts.txt",
                folder = "Personal",
                tags = listOf("reading"),
                body = """
                    To Read Next:
                    - Project Hail Mary
                    - Atomic Habits
                    - The Design of Everyday Things
                    - Endurance: Shackleton's Incredible Voyage
                """.trimIndent()
            )
        )

        var added = 0
        for (starter in starters) {
            if (!existingLabels.contains(starter.title.lowercase())) {
                val res = createDecoyNote(
                    title = starter.title,
                    body = starter.body,
                    folder = starter.folder,
                    tags = starter.tags
                )
                if (res.isSuccess) added++
            }
        }
        added
    }

    suspend fun createDecoyNote(
        title: String,
        body: String,
        folder: String = "",
        tags: List<String> = emptyList()
    ): Result<VaultItem> = withContext(Dispatchers.IO) {
        try {
            val cleanTitle = title.trim().ifBlank { "Untitled Note" }.let {
                if (it.endsWith(".txt", ignoreCase = true)) it else "$it.txt"
            }
            val bytes = body.toByteArray(Charsets.UTF_8)
            val id = MetadataSanitizer.randomHex(16)
            val diskName = "${MetadataSanitizer.randomHex(16)}.dmsdecoy"
            val destFile = File(decoyDir, diskName)
            FileOutputStream(destFile).use { it.write(bytes) }

            val cleanFolder = sanitizeFolder(folder)
            val cleanTags = sanitizeTags(tags)
            val nextSeq = decoyFileDao.getMaxSequenceOrder() + 1L
            val entity = DecoyFileEntity(
                id = id,
                opaqueAlias = "OBJ-${id.take(8).uppercase()}",
                diskFileName = diskName,
                displayLabel = cleanTitle,
                mimeType = "text/plain",
                sizeBytes = bytes.size.toLong(),
                folder = cleanFolder,
                tagsCsv = cleanTags.joinToString(","),
                sha256Hash = sha256Hex(bytes),
                sequenceOrder = nextSeq
            )
            decoyFileDao.insert(entity)
            Result.success(entity.toVaultItem())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateDecoyNote(
        existing: VaultItem,
        newTitle: String,
        newBody: String
    ): Result<VaultItem> = withContext(Dispatchers.IO) {
        try {
            val record = decoyFileDao.getById(existing.entity.id)
                ?: return@withContext Result.failure(IllegalStateException("Decoy item not found."))
            val cleanTitle = newTitle.trim().ifBlank { record.displayLabel }
            val bytes = newBody.toByteArray(Charsets.UTF_8)
            val file = File(decoyDir, record.diskFileName)
            FileOutputStream(file).use { it.write(bytes) }

            val updated = record.copy(
                displayLabel = cleanTitle,
                sizeBytes = bytes.size.toLong(),
                sha256Hash = sha256Hex(bytes)
            )
            decoyFileDao.insert(updated)
            Result.success(updated.toVaultItem())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importDecoyFileFromUri(uri: Uri): Result<VaultItem> = withContext(Dispatchers.IO) {
        try {
            val (displayName, mimeType) = resolveFileMetadata(uri)
            val id = MetadataSanitizer.randomHex(16)
            val diskName = "${MetadataSanitizer.randomHex(16)}.dmsdecoy"
            val destFile = File(decoyDir, diskName)

            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file."))

            val sanitized = inputStream.use { stream ->
                MetadataSanitizer.sanitizeToTempFile(context, stream, mimeType)
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            try {
                FileInputStream(sanitized.sanitizedTempFile).use { fis ->
                    FileOutputStream(destFile).use { fos ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = fis.read(buffer)
                            if (read <= 0) break
                            fos.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            totalBytes += read
                        }
                    }
                }
            } finally {
                MetadataSanitizer.overwriteAndDelete(sanitized.sanitizedTempFile)
            }

            val nextSeq = decoyFileDao.getMaxSequenceOrder() + 1L
            val entity = DecoyFileEntity(
                id = id,
                opaqueAlias = "OBJ-${id.take(8).uppercase()}",
                diskFileName = diskName,
                displayLabel = displayName,
                mimeType = mimeType,
                sizeBytes = totalBytes,
                folder = "",
                tagsCsv = "",
                sha256Hash = digest.digest().joinToString("") { "%02x".format(it) },
                sequenceOrder = nextSeq
            )
            decoyFileDao.insert(entity)
            Result.success(entity.toVaultItem())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importDecoyFilesFromUris(uris: List<Uri>): BatchImportReport = withContext(Dispatchers.IO) {
        var imported = 0
        var failed = 0
        var lastItem: VaultItem? = null
        for (uri in uris) {
            val res = importDecoyFileFromUri(uri)
            if (res.isSuccess) {
                imported++
                lastItem = res.getOrNull()
            } else {
                failed++
            }
        }
        BatchImportReport(imported, failed, lastItem)
    }

    suspend fun importDecoyCameraCapture(tempFile: File): Result<VaultItem> = withContext(Dispatchers.IO) {
        try {
            if (!tempFile.exists() || tempFile.length() <= 0L) {
                return@withContext Result.failure(IllegalStateException("Camera capture file was empty."))
            }
            val id = MetadataSanitizer.randomHex(16)
            val diskName = "${MetadataSanitizer.randomHex(16)}.dmsdecoy"
            val displayName = "IMG-${id.take(6).uppercase()}.jpg"
            val destFile = File(decoyDir, diskName)

            val sanitized = FileInputStream(tempFile).use { stream ->
                MetadataSanitizer.sanitizeToTempFile(context, stream, "image/jpeg")
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            try {
                FileInputStream(sanitized.sanitizedTempFile).use { fis ->
                    FileOutputStream(destFile).use { fos ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = fis.read(buffer)
                            if (read <= 0) break
                            fos.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            totalBytes += read
                        }
                    }
                }
            } finally {
                MetadataSanitizer.overwriteAndDelete(sanitized.sanitizedTempFile)
            }

            val nextSeq = decoyFileDao.getMaxSequenceOrder() + 1L
            val entity = DecoyFileEntity(
                id = id,
                opaqueAlias = "OBJ-${id.take(8).uppercase()}",
                diskFileName = diskName,
                displayLabel = displayName,
                mimeType = "image/jpeg",
                sizeBytes = totalBytes,
                folder = "",
                tagsCsv = "",
                sha256Hash = digest.digest().joinToString("") { "%02x".format(it) },
                sequenceOrder = nextSeq
            )
            decoyFileDao.insert(entity)
            Result.success(entity.toVaultItem())
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            MetadataSanitizer.overwriteAndDelete(tempFile)
        }
    }

    suspend fun updateDecoyMetadata(
        existing: VaultItem,
        newLabel: String,
        newFolder: String,
        newTags: List<String>
    ): Result<VaultItem> = withContext(Dispatchers.IO) {
        try {
            val record = decoyFileDao.getById(existing.entity.id)
                ?: return@withContext Result.failure(IllegalStateException("Decoy item not found."))
            val updated = record.copy(
                displayLabel = newLabel.trim().ifBlank { record.displayLabel }.take(120),
                folder = sanitizeFolder(newFolder),
                tagsCsv = sanitizeTags(newTags).joinToString(",")
            )
            decoyFileDao.insert(updated)
            Result.success(updated.toVaultItem())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun bulkUpdateMetadata(
        items: List<VaultItem>,
        newFolder: String?,
        tagsToAdd: List<String>
    ): BatchOperationReport = withContext(Dispatchers.IO) {
        var affected = 0
        var failed = 0
        val cleanAddTags = sanitizeTags(tagsToAdd)
        for (item in items) {
            val record = decoyFileDao.getById(item.entity.id)
            if (record == null) {
                failed++
                continue
            }
            val currentTags = parseTags(record.tagsCsv)
            val mergedTags = sanitizeTags(currentTags + cleanAddTags)
            val updated = record.copy(
                folder = if (newFolder != null) sanitizeFolder(newFolder) else record.folder,
                tagsCsv = mergedTags.joinToString(",")
            )
            decoyFileDao.insert(updated)
            affected++
        }
        BatchOperationReport(affected, failed)
    }

    suspend fun readDecoyBytes(item: VaultItem): ByteArray = withContext(Dispatchers.IO) {
        val file = File(decoyDir, item.entity.encryptedFileName)
        if (!file.exists()) return@withContext ByteArray(0)
        file.readBytes()
    }

    suspend fun exportDecoyCopyToUri(item: VaultItem, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val file = File(decoyDir, item.entity.encryptedFileName)
                val out = context.contentResolver.openOutputStream(destinationUri)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to open export target."))
                FileInputStream(file).use { fis ->
                    out.use { fos -> fis.copyTo(fos) }
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun createTempPreviewUri(item: VaultItem): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val source = File(decoyDir, item.entity.encryptedFileName)
            val tempDir = File(context.cacheDir, "dms_temp").apply { mkdirs() }
            val ext = item.displayLabel.substringAfterLast('.', "").take(6).replace(Regex("[^A-Za-z0-9]"), "")
            val tempName = if (ext.isNotBlank()) "${MetadataSanitizer.randomHex(8)}.$ext" else MetadataSanitizer.randomHex(8)
            val tempFile = File(tempDir, tempName)
            FileInputStream(source).use { fis ->
                FileOutputStream(tempFile).use { fos -> fis.copyTo(fos) }
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteDecoyItem(item: VaultItem): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val file = File(decoyDir, item.entity.encryptedFileName)
            if (file.exists()) {
                MetadataSanitizer.overwriteAndDelete(file)
            }
            decoyFileDao.deleteById(item.entity.id)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun bulkDeleteDecoyItems(items: List<VaultItem>): BatchOperationReport = withContext(Dispatchers.IO) {
        var affected = 0
        var failed = 0
        for (item in items) {
            val res = deleteDecoyItem(item)
            if (res.isSuccess) affected++ else failed++
        }
        BatchOperationReport(affected, failed)
    }

    suspend fun clearAllDecoyItems() = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "dms_decoy_vault")
        if (dir.exists()) {
            dir.listFiles()?.forEach { MetadataSanitizer.overwriteAndDelete(it) }
            dir.deleteRecursively()
        }
        decoyFileDao.deleteAll()
    }

    private fun DecoyFileEntity.toVaultItem(): VaultItem {
        val syntheticEntity = VaultFileEntity(
            id = id,
            opaqueAlias = opaqueAlias,
            encryptedFileName = diskFileName,
            sizeBytes = sizeBytes,
            wrappedKeyBase64 = "",
            keyIvBase64 = "",
            fileIvBase64 = "",
            encryptedMetadataBase64 = "",
            metadataIvBase64 = "",
            sha256Hash = sha256Hash,
            sequenceOrder = sequenceOrder,
            erased = false,
            cryptoFormatVersion = 2
        )
        return VaultItem(
            entity = syntheticEntity,
            displayLabel = displayLabel,
            mimeType = mimeType,
            sanitizationCode = "METADATA_STRIPPED",
            folder = folder,
            tags = parseTags(tagsCsv),
            isDecoy = true
        )
    }

    private fun parseTags(csv: String): List<String> =
        csv.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }

    private fun sanitizeFolder(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(40)

    private fun sanitizeTags(raw: List<String>): List<String> =
        raw.map { it.trim().removePrefix("#").replace(Regex("\\s+"), "-").take(24) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(8)

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun resolveFileMetadata(uri: Uri): Pair<String, String> {
        var name = "ITEM-${MetadataSanitizer.randomHex(4).uppercase()}"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    }
                }
            }
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        return name to mime
    }

    private data class StarterDecoyNote(
        val title: String,
        val folder: String,
        val tags: List<String>,
        val body: String
    )
}
