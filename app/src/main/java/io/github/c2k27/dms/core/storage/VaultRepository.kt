package io.github.c2k27.dms.core.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import io.github.c2k27.dms.core.audit.AuditEngine
import io.github.c2k27.dms.core.crypto.MetadataSanitizer
import io.github.c2k27.dms.core.crypto.VaultCryptoEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.SecureRandom

class VaultRepository(
    private val context: Context,
    private val vaultFileDao: VaultFileDao,
    private val cryptoEngine: VaultCryptoEngine,
    private val auditEngine: AuditEngine
) {
    val activeEntities: Flow<List<VaultFileEntity>> = vaultFileDao.observeActiveFiles()

    suspend fun getActiveEntitiesOnce(): List<VaultFileEntity> = vaultFileDao.getActiveFilesOnce()

    fun decryptMetadata(entity: VaultFileEntity): VaultItem {
        val raw = cryptoEngine.decryptVaultMetadata(entity.encryptedMetadataBase64, entity.metadataIvBase64)
        return if (raw != null) {
            try {
                val obj = JSONObject(raw)
                VaultItem(
                    entity = entity,
                    displayLabel = obj.optString("label", entity.opaqueAlias),
                    mimeType = obj.optString("mimeType", "application/octet-stream"),
                    sanitizationCode = obj.optString("scrub", "METADATA_STRIPPED")
                )
            } catch (_: Exception) {
                VaultItem(entity, entity.opaqueAlias, "application/octet-stream", "METADATA_STRIPPED")
            }
        } else {
            VaultItem(entity, entity.opaqueAlias, "application/octet-stream", "SEALED")
        }
    }

    /**
     * Imports a copy of the SAF-selected file into the encrypted local vault:
     * 1. Strips EXIF/GPS/camera/author/timestamp metadata via MetadataSanitizer.
     * 2. Randomizes internal filename (`<randomHex>.dmsenc`) and opaque alias.
     * 3. Encrypts both file payload (per-file DEK) and display label (vault master key).
     * 4. Logs only generic event codes with zero filenames, paths, or personal identifiers.
     * Does NOT delete the original file on device storage.
     */
    suspend fun importFileFromUri(uri: Uri): Result<VaultItem> = withContext(Dispatchers.IO) {
        try {
            val (displayName, mimeType) = resolveFileMetadata(uri)
            val id = MetadataSanitizer.randomHex(16)
            val randomDiskName = "${MetadataSanitizer.randomHex(16)}.dmsenc"
            val opaqueAlias = "OBJ-${id.take(8).uppercase()}"
            val vaultDir = File(context.filesDir, "dms_vault").apply { mkdirs() }
            val destFile = File(vaultDir, randomDiskName)

            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file."))

            val sanitized = inputStream.use { stream ->
                MetadataSanitizer.sanitizeToTempFile(context, stream, mimeType)
            }

            val encrypted = try {
                FileInputStream(sanitized.sanitizedTempFile).use { cleanStream ->
                    cryptoEngine.encryptFileToVault(cleanStream, destFile)
                }
            } finally {
                MetadataSanitizer.overwriteAndDelete(sanitized.sanitizedTempFile)
            }

            val metaJson = JSONObject().apply {
                put("label", displayName)
                put("mimeType", mimeType)
                put("scrub", sanitized.sanitizationCode)
            }.toString()
            val encryptedMeta = cryptoEngine.encryptVaultMetadata(metaJson)
            val nextSeq = vaultFileDao.getMaxSequenceOrder() + 1L

            val entity = VaultFileEntity(
                id = id,
                opaqueAlias = opaqueAlias,
                encryptedFileName = randomDiskName,
                sizeBytes = encrypted.sizeBytes,
                wrappedKeyBase64 = encrypted.wrappedKeyBase64,
                keyIvBase64 = encrypted.keyIvBase64,
                fileIvBase64 = encrypted.fileIvBase64,
                encryptedMetadataBase64 = encryptedMeta.ciphertextBase64,
                metadataIvBase64 = encryptedMeta.ivBase64,
                sha256Hash = encrypted.sha256Hex,
                sequenceOrder = nextSeq,
                erased = false
            )
            vaultFileDao.insert(entity)

            // Zero-PII local audit log: generic event code + sanitization code only, no filename/path
            auditEngine.recordEvent(
                eventCode = "VAULT_IMPORT",
                riskLevel = RiskLevel.LOW,
                actionTaken = "METASCRUB_AND_SEAL",
                detail = "CODE=${sanitized.sanitizationCode} · ALGO=AES256_GCM"
            )

            Result.success(
                VaultItem(
                    entity = entity,
                    displayLabel = displayName,
                    mimeType = mimeType,
                    sanitizationCode = sanitized.sanitizationCode
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importDecryptedBytes(
        originalName: String,
        mimeType: String,
        bytes: ByteArray,
        sanitizationCode: String = "RESTORED_VERIFIED"
    ): Result<VaultItem> = withContext(Dispatchers.IO) {
        try {
            val id = MetadataSanitizer.randomHex(16)
            val randomDiskName = "${MetadataSanitizer.randomHex(16)}.dmsenc"
            val opaqueAlias = "OBJ-${id.take(8).uppercase()}"
            val vaultDir = File(context.filesDir, "dms_vault").apply { mkdirs() }
            val destFile = File(vaultDir, randomDiskName)
            val encrypted = bytes.inputStream().use { stream ->
                cryptoEngine.encryptFileToVault(stream, destFile)
            }
            val metaJson = JSONObject().apply {
                put("label", originalName)
                put("mimeType", mimeType)
                put("scrub", sanitizationCode)
            }.toString()
            val encryptedMeta = cryptoEngine.encryptVaultMetadata(metaJson)
            val nextSeq = vaultFileDao.getMaxSequenceOrder() + 1L

            val entity = VaultFileEntity(
                id = id,
                opaqueAlias = opaqueAlias,
                encryptedFileName = randomDiskName,
                sizeBytes = encrypted.sizeBytes,
                wrappedKeyBase64 = encrypted.wrappedKeyBase64,
                keyIvBase64 = encrypted.keyIvBase64,
                fileIvBase64 = encrypted.fileIvBase64,
                encryptedMetadataBase64 = encryptedMeta.ciphertextBase64,
                metadataIvBase64 = encryptedMeta.ivBase64,
                sha256Hash = encrypted.sha256Hex,
                sequenceOrder = nextSeq,
                erased = false
            )
            vaultFileDao.insert(entity)
            Result.success(VaultItem(entity, originalName, mimeType, sanitizationCode))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Allocates a private app-cache capture target for Android's TakePicture contract so captured
     * photos never touch public DCIM/Gallery storage and require zero CAMERA runtime permissions.
     */
    fun createPrivateCameraCaptureTarget(): Pair<File, Uri> {
        val captureDir = File(context.cacheDir, "dms_camera_capture").apply { mkdirs() }
        val tempFile = File(captureDir, "cap_${MetadataSanitizer.randomHex(8)}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return tempFile to uri
    }

    /**
     * Strips EXIF/GPS metadata from the private camera capture file, seals it into the encrypted
     * vault as a randomized `.dmsenc` object, and unconditionally overwrites + deletes the temp file.
     */
    suspend fun importPrivateCameraCapture(tempFile: File): Result<VaultItem> =
        withContext(Dispatchers.IO) {
            try {
                if (!tempFile.exists() || tempFile.length() <= 0L) {
                    return@withContext Result.failure(IllegalStateException("Camera capture file was empty."))
                }
                val id = MetadataSanitizer.randomHex(16)
                val randomDiskName = "${MetadataSanitizer.randomHex(16)}.dmsenc"
                val opaqueAlias = "OBJ-${id.take(8).uppercase()}"
                val displayName = "VAULT-CAM-${id.take(6).uppercase()}.jpg"
                val vaultDir = File(context.filesDir, "dms_vault").apply { mkdirs() }
                val destFile = File(vaultDir, randomDiskName)

                val sanitized = FileInputStream(tempFile).use { stream ->
                    MetadataSanitizer.sanitizeToTempFile(context, stream, "image/jpeg")
                }

                val encrypted = try {
                    FileInputStream(sanitized.sanitizedTempFile).use { cleanStream ->
                        cryptoEngine.encryptFileToVault(cleanStream, destFile)
                    }
                } finally {
                    MetadataSanitizer.overwriteAndDelete(sanitized.sanitizedTempFile)
                }

                val metaJson = JSONObject().apply {
                    put("label", displayName)
                    put("mimeType", "image/jpeg")
                    put("scrub", "CAMERA_EXIF_STRIPPED")
                }.toString()
                val encryptedMeta = cryptoEngine.encryptVaultMetadata(metaJson)
                val nextSeq = vaultFileDao.getMaxSequenceOrder() + 1L

                val entity = VaultFileEntity(
                    id = id,
                    opaqueAlias = opaqueAlias,
                    encryptedFileName = randomDiskName,
                    sizeBytes = encrypted.sizeBytes,
                    wrappedKeyBase64 = encrypted.wrappedKeyBase64,
                    keyIvBase64 = encrypted.keyIvBase64,
                    fileIvBase64 = encrypted.fileIvBase64,
                    encryptedMetadataBase64 = encryptedMeta.ciphertextBase64,
                    metadataIvBase64 = encryptedMeta.ivBase64,
                    sha256Hash = encrypted.sha256Hex,
                    sequenceOrder = nextSeq,
                    erased = false
                )
                vaultFileDao.insert(entity)

                auditEngine.recordEvent(
                    eventCode = "VAULT_CAMERA_SEALED",
                    riskLevel = RiskLevel.LOW,
                    actionTaken = "ZERO_GALLERY_SEAL",
                    detail = "CODE=CAMERA_EXIF_STRIPPED · ALGO=AES256_GCM"
                )
                Result.success(VaultItem(entity, displayName, "image/jpeg", "CAMERA_EXIF_STRIPPED"))
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                MetadataSanitizer.overwriteAndDelete(tempFile)
            }
        }

    fun shredTempCaptureFile(tempFile: File) {
        MetadataSanitizer.overwriteAndDelete(tempFile)
    }

    /**
     * Seals a new UTF-8 note directly into the AES-256-GCM encrypted vault as a standard
     * randomized `.dmsenc` object (`text/plain`), zeroing plaintext bytes immediately.
     */
    suspend fun createEncryptedNote(title: String, body: String): Result<VaultItem> =
        withContext(Dispatchers.IO) {
            val cleanTitle = title.trim().ifBlank { "Untitled Note" }.let {
                if (it.endsWith(".txt", ignoreCase = true)) it else "$it.txt"
            }
            val bytes = body.toByteArray(Charsets.UTF_8)
            try {
                val res = importDecryptedBytes(
                    originalName = cleanTitle,
                    mimeType = "text/plain",
                    bytes = bytes,
                    sanitizationCode = "NATIVE_NOTE_SEALED"
                )
                if (res.isSuccess) {
                    auditEngine.recordEvent(
                        eventCode = "VAULT_NOTE_SAVED",
                        riskLevel = RiskLevel.LOW,
                        actionTaken = "NOTE_SEALED",
                        detail = "NATIVE_TEXT_SEALED · ALGO=AES256_GCM"
                    )
                }
                res
            } finally {
                java.util.Arrays.fill(bytes, 0.toByte())
            }
        }

    /**
     * Atomically updates an existing encrypted note by sealing a new randomized `.dmsenc` file,
     * replacing the Room record, and overwriting + deleting the superseded ciphertext blob.
     */
    suspend fun updateEncryptedNote(
        existing: VaultItem,
        newTitle: String,
        newBody: String
    ): Result<VaultItem> = withContext(Dispatchers.IO) {
        val cleanTitle = newTitle.trim().ifBlank { existing.displayLabel }
        val bytes = newBody.toByteArray(Charsets.UTF_8)
        try {
            val newDiskName = "${MetadataSanitizer.randomHex(16)}.dmsenc"
            val vaultDir = File(context.filesDir, "dms_vault").apply { mkdirs() }
            val destFile = File(vaultDir, newDiskName)

            val encrypted = bytes.inputStream().use { stream ->
                cryptoEngine.encryptFileToVault(stream, destFile)
            }
            val metaJson = JSONObject().apply {
                put("label", cleanTitle)
                put("mimeType", existing.mimeType.ifBlank { "text/plain" })
                put("scrub", "NATIVE_NOTE_SEALED")
            }.toString()
            val encryptedMeta = cryptoEngine.encryptVaultMetadata(metaJson)

            val updatedEntity = existing.entity.copy(
                encryptedFileName = newDiskName,
                sizeBytes = encrypted.sizeBytes,
                wrappedKeyBase64 = encrypted.wrappedKeyBase64,
                keyIvBase64 = encrypted.keyIvBase64,
                fileIvBase64 = encrypted.fileIvBase64,
                encryptedMetadataBase64 = encryptedMeta.ciphertextBase64,
                metadataIvBase64 = encryptedMeta.ivBase64,
                sha256Hash = encrypted.sha256Hex
            )
            vaultFileDao.insert(updatedEntity)

            // Overwrite and remove the old ciphertext blob
            val oldFile = resolveVaultFile(existing.entity)
            if (oldFile.exists() && oldFile.name != newDiskName) {
                MetadataSanitizer.overwriteAndDelete(oldFile)
            }

            auditEngine.recordEvent(
                eventCode = "VAULT_NOTE_UPDATED",
                riskLevel = RiskLevel.LOW,
                actionTaken = "NOTE_RESEALED",
                detail = "NATIVE_TEXT_RESEALED · ALGO=AES256_GCM"
            )
            Result.success(VaultItem(updatedEntity, cleanTitle, existing.mimeType, "NATIVE_NOTE_SEALED"))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            java.util.Arrays.fill(bytes, 0.toByte())
        }
    }

    suspend fun decryptToBytes(entity: VaultFileEntity): ByteArray = withContext(Dispatchers.IO) {
        val out = ByteArrayOutputStream()
        cryptoEngine.decryptVaultFile(
            sourceFile = resolveVaultFile(entity),
            wrappedKeyBase64 = entity.wrappedKeyBase64,
            keyIvBase64 = entity.keyIvBase64,
            fileIvBase64 = entity.fileIvBase64,
            outputStream = out
        )
        out.toByteArray()
    }

    suspend fun decryptToTempPreviewUri(item: VaultItem): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val tempDir = File(context.cacheDir, "dms_temp").apply { mkdirs() }
            val ext = item.displayLabel.substringAfterLast('.', "").take(6).replace(Regex("[^A-Za-z0-9]"), "")
            val tempName = if (ext.isNotBlank()) "${MetadataSanitizer.randomHex(8)}.$ext" else MetadataSanitizer.randomHex(8)
            val tempFile = File(tempDir, tempName)
            FileOutputStream(tempFile).use { fos ->
                cryptoEngine.decryptVaultFile(
                    sourceFile = resolveVaultFile(item.entity),
                    wrappedKeyBase64 = item.entity.wrappedKeyBase64,
                    keyIvBase64 = item.entity.keyIvBase64,
                    fileIvBase64 = item.entity.fileIvBase64,
                    outputStream = fos
                )
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
            auditEngine.recordEvent(
                eventCode = "VAULT_PREVIEW",
                riskLevel = RiskLevel.LOW,
                actionTaken = "TEMP_DECRYPT",
                detail = "EPHEMERAL_PREVIEW_OPENED"
            )
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportDecryptedCopyToUri(item: VaultItem, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val out = context.contentResolver.openOutputStream(destinationUri)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to open export target."))
                out.use { stream ->
                    cryptoEngine.decryptVaultFile(
                        sourceFile = resolveVaultFile(item.entity),
                        wrappedKeyBase64 = item.entity.wrappedKeyBase64,
                        keyIvBase64 = item.entity.keyIvBase64,
                        fileIvBase64 = item.entity.fileIvBase64,
                        outputStream = stream
                    )
                }
                auditEngine.recordEvent(
                    eventCode = "VAULT_EXPORT_DECRYPT",
                    riskLevel = RiskLevel.ELEVATED,
                    actionTaken = "SAF_COPY_EXPORT",
                    detail = "DECRYPTED_COPY_WRITTEN_VIA_SAF"
                )
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Per-file cryptographic erasure: destroys wrapped DEK + encrypted metadata record and
     * overwrites + deletes the randomized encrypted vault file blob.
     */
    suspend fun eraseFileCryptographically(entity: VaultFileEntity): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val file = resolveVaultFile(entity)
                if (file.exists()) {
                    val random = SecureRandom()
                    val len = file.length().coerceAtMost(256 * 1024L).toInt()
                    if (len > 0) {
                        val noise = ByteArray(len).also { random.nextBytes(it) }
                        file.outputStream().use { it.write(noise) }
                    }
                    file.delete()
                }
                vaultFileDao.deleteById(entity.id)
                auditEngine.recordEvent(
                    eventCode = "FILE_CRYPTO_ERASE",
                    riskLevel = RiskLevel.ELEVATED,
                    actionTaken = "DEK_AND_BLOB_DESTROYED",
                    detail = "SINGLE_OBJECT_KEY_DESTROYED"
                )
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun resolveVaultFile(entity: VaultFileEntity): File {
        val vaultDir = File(context.filesDir, "dms_vault")
        return File(vaultDir, entity.encryptedFileName)
    }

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
}
