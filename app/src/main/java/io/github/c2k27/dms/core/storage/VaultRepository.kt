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
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.security.SecureRandom

data class MasterKeyRotationReport(
    val previousEpoch: Int,
    val newEpoch: Int,
    val rotatedObjectCount: Int,
    val newFingerprint: String,
    val keyBackingLabel: String
)

class VaultRepository(
    private val context: Context,
    private val vaultFileDao: VaultFileDao,
    private val cryptoEngine: VaultCryptoEngine,
    private val auditEngine: AuditEngine
) {
    val activeEntities: Flow<List<VaultFileEntity>> = vaultFileDao.observeActiveFiles()

    suspend fun getActiveEntitiesOnce(): List<VaultFileEntity> = vaultFileDao.getActiveFilesOnce()

    fun decryptMetadata(entity: VaultFileEntity): VaultItem {
        val raw = cryptoEngine.decryptVaultMetadata(
            ciphertextBase64 = entity.encryptedMetadataBase64,
            ivBase64 = entity.metadataIvBase64,
            itemId = entity.id,
            cryptoFormatVersion = entity.cryptoFormatVersion
        )
        return if (raw != null) {
            try {
                val obj = JSONObject(raw)
                val folder = obj.optString("folder", "").trim()
                val tagsArray = obj.optJSONArray("tags")
                val tags = buildList {
                    if (tagsArray != null) {
                        for (i in 0 until tagsArray.length()) {
                            val tag = tagsArray.optString(i, "").trim()
                            if (tag.isNotBlank()) add(tag)
                        }
                    }
                }
                VaultItem(
                    entity = entity,
                    displayLabel = obj.optString("label", entity.opaqueAlias),
                    mimeType = obj.optString("mimeType", "application/octet-stream"),
                    sanitizationCode = obj.optString("scrub", "METADATA_STRIPPED"),
                    folder = folder,
                    tags = tags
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
     * 3. Encrypts both file payload (per-file DEK) and metadata (vault master key) with v2 item-ID AAD.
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
                    cryptoEngine.encryptFileToVault(cleanStream, destFile, itemId = id)
                }
            } finally {
                MetadataSanitizer.overwriteAndDelete(sanitized.sanitizedTempFile)
            }

            val metaJson = encodeMetadataJson(
                label = displayName,
                mimeType = mimeType,
                sanitizationCode = sanitized.sanitizationCode,
                folder = "",
                tags = emptyList()
            )
            val encryptedMeta = cryptoEngine.encryptVaultMetadata(metaJson, itemId = id)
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
                erased = false,
                cryptoFormatVersion = encrypted.cryptoFormatVersion
            )
            vaultFileDao.insert(entity)

            auditEngine.recordEvent(
                eventCode = "VAULT_IMPORT",
                riskLevel = RiskLevel.LOW,
                actionTaken = "METASCRUB_AND_SEAL",
                detail = "CODE=${sanitized.sanitizationCode} · ALGO=AES256_GCM_V2"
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
        sanitizationCode: String = "RESTORED_VERIFIED",
        folder: String = "",
        tags: List<String> = emptyList()
    ): Result<VaultItem> = withContext(Dispatchers.IO) {
        try {
            val id = MetadataSanitizer.randomHex(16)
            val randomDiskName = "${MetadataSanitizer.randomHex(16)}.dmsenc"
            val opaqueAlias = "OBJ-${id.take(8).uppercase()}"
            val vaultDir = File(context.filesDir, "dms_vault").apply { mkdirs() }
            val destFile = File(vaultDir, randomDiskName)
            val encrypted = bytes.inputStream().use { stream ->
                cryptoEngine.encryptFileToVault(stream, destFile, itemId = id)
            }
            val cleanFolder = sanitizeFolder(folder)
            val cleanTags = sanitizeTags(tags)
            val metaJson = encodeMetadataJson(
                label = originalName,
                mimeType = mimeType,
                sanitizationCode = sanitizationCode,
                folder = cleanFolder,
                tags = cleanTags
            )
            val encryptedMeta = cryptoEngine.encryptVaultMetadata(metaJson, itemId = id)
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
                erased = false,
                cryptoFormatVersion = encrypted.cryptoFormatVersion
            )
            vaultFileDao.insert(entity)
            Result.success(
                VaultItem(
                    entity = entity,
                    displayLabel = originalName,
                    mimeType = mimeType,
                    sanitizationCode = sanitizationCode,
                    folder = cleanFolder,
                    tags = cleanTags
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Streams a decrypted temporary file directly into an encrypted `.dmsenc` vault object
     * without buffering the entire file in RAM. Used by streaming DMSVAULT_V2 restore.
     */
    suspend fun importDecryptedFromTempFile(
        originalName: String,
        mimeType: String,
        tempPlainFile: File,
        sanitizationCode: String = "RESTORED_VERIFIED",
        folder: String = "",
        tags: List<String> = emptyList()
    ): Result<VaultItem> = withContext(Dispatchers.IO) {
        try {
            val id = MetadataSanitizer.randomHex(16)
            val randomDiskName = "${MetadataSanitizer.randomHex(16)}.dmsenc"
            val opaqueAlias = "OBJ-${id.take(8).uppercase()}"
            val vaultDir = File(context.filesDir, "dms_vault").apply { mkdirs() }
            val destFile = File(vaultDir, randomDiskName)

            val encrypted = FileInputStream(tempPlainFile).use { stream ->
                cryptoEngine.encryptFileToVault(stream, destFile, itemId = id)
            }
            val cleanFolder = sanitizeFolder(folder)
            val cleanTags = sanitizeTags(tags)
            val metaJson = encodeMetadataJson(
                label = originalName,
                mimeType = mimeType,
                sanitizationCode = sanitizationCode,
                folder = cleanFolder,
                tags = cleanTags
            )
            val encryptedMeta = cryptoEngine.encryptVaultMetadata(metaJson, itemId = id)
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
                erased = false,
                cryptoFormatVersion = encrypted.cryptoFormatVersion
            )
            vaultFileDao.insert(entity)
            Result.success(
                VaultItem(
                    entity = entity,
                    displayLabel = originalName,
                    mimeType = mimeType,
                    sanitizationCode = sanitizationCode,
                    folder = cleanFolder,
                    tags = cleanTags
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Updates an item's encrypted display label, folder, and tags without rewriting the
     * encrypted file body on disk. Zero plaintext metadata is written to SQLite.
     */
    suspend fun updateItemMetadata(
        existing: VaultItem,
        newLabel: String,
        newFolder: String,
        newTags: List<String>
    ): Result<VaultItem> = withContext(Dispatchers.IO) {
        try {
            val cleanLabel = newLabel.trim().ifBlank { existing.displayLabel }.take(120)
            val cleanFolder = sanitizeFolder(newFolder)
            val cleanTags = sanitizeTags(newTags)

            val metaJson = encodeMetadataJson(
                label = cleanLabel,
                mimeType = existing.mimeType,
                sanitizationCode = existing.sanitizationCode,
                folder = cleanFolder,
                tags = cleanTags
            )
            val aadItemId = if (existing.entity.cryptoFormatVersion >= VaultCryptoEngine.FORMAT_V2_AAD) {
                existing.entity.id
            } else {
                null
            }
            val encryptedMeta = cryptoEngine.encryptVaultMetadata(metaJson, itemId = aadItemId)

            val updatedEntity = existing.entity.copy(
                encryptedMetadataBase64 = encryptedMeta.ciphertextBase64,
                metadataIvBase64 = encryptedMeta.ivBase64
            )
            vaultFileDao.insert(updatedEntity)

            auditEngine.recordEvent(
                eventCode = "VAULT_METADATA_UPDATED",
                riskLevel = RiskLevel.LOW,
                actionTaken = "ENCRYPTED_META_RESEALED",
                detail = "METADATA_RESEALED · ALGO=AES256_GCM"
            )

            Result.success(
                existing.copy(
                    entity = updatedEntity,
                    displayLabel = cleanLabel,
                    folder = cleanFolder,
                    tags = cleanTags
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Atomically rotates the AndroidKeyStore master KEK from [currentEpoch] to `currentEpoch + 1`.
     * Re-wraps all per-file DEKs and encrypted metadata records with v2 item-ID AAD without
     * rewriting large encrypted file bodies on disk, verifies every re-wrap, commits Room in a
     * single transaction, activates the new epoch, and destroys the retired master key.
     */
    suspend fun rotateMasterKey(currentEpoch: Int): Result<MasterKeyRotationReport> =
        withContext(Dispatchers.IO) {
            val safeCurrentEpoch = currentEpoch.coerceAtLeast(1)
            val nextEpoch = safeCurrentEpoch + 1
            try {
                cryptoEngine.setActiveMasterKeyEpoch(safeCurrentEpoch)
                cryptoEngine.prepareMasterKeyForEpoch(nextEpoch)

                val entities = vaultFileDao.getActiveFilesOnce()
                val rotatedEntities = entities.map { entity ->
                    val rewrapped = cryptoEngine.rewrapDekBetweenEpochs(
                        wrappedKeyBase64 = entity.wrappedKeyBase64,
                        keyIvBase64 = entity.keyIvBase64,
                        itemId = entity.id,
                        currentCryptoFormatVersion = entity.cryptoFormatVersion,
                        oldEpoch = safeCurrentEpoch,
                        newEpoch = nextEpoch
                    )
                    val rotatedMeta = cryptoEngine.reencryptMetadataBetweenEpochs(
                        ciphertextBase64 = entity.encryptedMetadataBase64,
                        ivBase64 = entity.metadataIvBase64,
                        itemId = entity.id,
                        currentCryptoFormatVersion = entity.cryptoFormatVersion,
                        oldEpoch = safeCurrentEpoch,
                        newEpoch = nextEpoch
                    )
                    entity.copy(
                        wrappedKeyBase64 = rewrapped.wrappedKeyBase64,
                        keyIvBase64 = rewrapped.keyIvBase64,
                        encryptedMetadataBase64 = rotatedMeta.ciphertextBase64,
                        metadataIvBase64 = rotatedMeta.ivBase64,
                        cryptoFormatVersion = rewrapped.nextCryptoFormatVersion
                    )
                }

                if (rotatedEntities.isNotEmpty()) {
                    vaultFileDao.upsertAll(rotatedEntities)
                }

                cryptoEngine.setActiveMasterKeyEpoch(nextEpoch)
                cryptoEngine.destroyMasterKeyForEpoch(safeCurrentEpoch)

                val newFingerprint = cryptoEngine.generateKeyFingerprint()
                val backingLabel = cryptoEngine.getKeyBackingType().label

                auditEngine.recordEvent(
                    eventCode = "MASTER_KEY_ROTATED",
                    riskLevel = RiskLevel.ELEVATED,
                    actionTaken = "KEK_EPOCH_ADVANCED",
                    detail = "EPOCH=v$safeCurrentEpoch->v$nextEpoch · OBJECTS=${rotatedEntities.size} · AAD=V2"
                )

                Result.success(
                    MasterKeyRotationReport(
                        previousEpoch = safeCurrentEpoch,
                        newEpoch = nextEpoch,
                        rotatedObjectCount = rotatedEntities.size,
                        newFingerprint = newFingerprint,
                        keyBackingLabel = backingLabel
                    )
                )
            } catch (e: Exception) {
                cryptoEngine.destroyMasterKeyForEpoch(nextEpoch)
                cryptoEngine.setActiveMasterKeyEpoch(safeCurrentEpoch)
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
     * vault as a randomized `.dmsenc` object with v2 AAD, and unconditionally overwrites + deletes
     * the temp file.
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
                        cryptoEngine.encryptFileToVault(cleanStream, destFile, itemId = id)
                    }
                } finally {
                    MetadataSanitizer.overwriteAndDelete(sanitized.sanitizedTempFile)
                }

                val metaJson = encodeMetadataJson(
                    label = displayName,
                    mimeType = "image/jpeg",
                    sanitizationCode = "CAMERA_EXIF_STRIPPED",
                    folder = "",
                    tags = emptyList()
                )
                val encryptedMeta = cryptoEngine.encryptVaultMetadata(metaJson, itemId = id)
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
                    erased = false,
                    cryptoFormatVersion = encrypted.cryptoFormatVersion
                )
                vaultFileDao.insert(entity)

                auditEngine.recordEvent(
                    eventCode = "VAULT_CAMERA_SEALED",
                    riskLevel = RiskLevel.LOW,
                    actionTaken = "ZERO_GALLERY_SEAL",
                    detail = "CODE=CAMERA_EXIF_STRIPPED · ALGO=AES256_GCM_V2"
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
                        detail = "NATIVE_TEXT_SEALED · ALGO=AES256_GCM_V2"
                    )
                }
                res
            } finally {
                java.util.Arrays.fill(bytes, 0.toByte())
            }
        }

    /**
     * Atomically updates an existing encrypted note by sealing a new randomized `.dmsenc` file
     * with v2 item-ID AAD, preserving folder & tags, replacing the Room record, and overwriting
     * plus deleting the superseded ciphertext blob.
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
                cryptoEngine.encryptFileToVault(stream, destFile, itemId = existing.entity.id)
            }
            val metaJson = encodeMetadataJson(
                label = cleanTitle,
                mimeType = existing.mimeType.ifBlank { "text/plain" },
                sanitizationCode = "NATIVE_NOTE_SEALED",
                folder = existing.folder,
                tags = existing.tags
            )
            val encryptedMeta = cryptoEngine.encryptVaultMetadata(metaJson, itemId = existing.entity.id)

            val updatedEntity = existing.entity.copy(
                encryptedFileName = newDiskName,
                sizeBytes = encrypted.sizeBytes,
                wrappedKeyBase64 = encrypted.wrappedKeyBase64,
                keyIvBase64 = encrypted.keyIvBase64,
                fileIvBase64 = encrypted.fileIvBase64,
                encryptedMetadataBase64 = encryptedMeta.ciphertextBase64,
                metadataIvBase64 = encryptedMeta.ivBase64,
                sha256Hash = encrypted.sha256Hex,
                cryptoFormatVersion = encrypted.cryptoFormatVersion
            )
            vaultFileDao.insert(updatedEntity)

            val oldFile = resolveVaultFile(existing.entity)
            if (oldFile.exists() && oldFile.name != newDiskName) {
                MetadataSanitizer.overwriteAndDelete(oldFile)
            }

            auditEngine.recordEvent(
                eventCode = "VAULT_NOTE_UPDATED",
                riskLevel = RiskLevel.LOW,
                actionTaken = "NOTE_RESEALED",
                detail = "NATIVE_TEXT_RESEALED · ALGO=AES256_GCM_V2"
            )
            Result.success(
                existing.copy(
                    entity = updatedEntity,
                    displayLabel = cleanTitle,
                    sanitizationCode = "NATIVE_NOTE_SEALED"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            java.util.Arrays.fill(bytes, 0.toByte())
        }
    }

    suspend fun decryptToStream(entity: VaultFileEntity, outputStream: OutputStream) =
        withContext(Dispatchers.IO) {
            cryptoEngine.decryptVaultFile(
                sourceFile = resolveVaultFile(entity),
                wrappedKeyBase64 = entity.wrappedKeyBase64,
                keyIvBase64 = entity.keyIvBase64,
                fileIvBase64 = entity.fileIvBase64,
                outputStream = outputStream,
                itemId = entity.id,
                cryptoFormatVersion = entity.cryptoFormatVersion
            )
        }

    suspend fun decryptToBytes(entity: VaultFileEntity): ByteArray = withContext(Dispatchers.IO) {
        val out = ByteArrayOutputStream()
        decryptToStream(entity, out)
        out.toByteArray()
    }

    suspend fun decryptToTempPreviewUri(item: VaultItem): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val tempDir = File(context.cacheDir, "dms_temp").apply { mkdirs() }
            val ext = item.displayLabel.substringAfterLast('.', "").take(6).replace(Regex("[^A-Za-z0-9]"), "")
            val tempName = if (ext.isNotBlank()) "${MetadataSanitizer.randomHex(8)}.$ext" else MetadataSanitizer.randomHex(8)
            val tempFile = File(tempDir, tempName)
            FileOutputStream(tempFile).use { fos ->
                decryptToStream(item.entity, fos)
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
                    decryptToStream(item.entity, stream)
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

    private fun encodeMetadataJson(
        label: String,
        mimeType: String,
        sanitizationCode: String,
        folder: String,
        tags: List<String>
    ): String {
        return JSONObject().apply {
            put("label", label)
            put("mimeType", mimeType)
            put("scrub", sanitizationCode)
            if (folder.isNotBlank()) {
                put("folder", folder)
            }
            if (tags.isNotEmpty()) {
                put("tags", JSONArray(tags))
            }
            put("v", VaultCryptoEngine.FORMAT_V2_AAD)
        }.toString()
    }

    private fun sanitizeFolder(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(40)

    private fun sanitizeTags(raw: List<String>): List<String> =
        raw.map { it.trim().removePrefix("#").replace(Regex("\\s+"), "-").take(24) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(8)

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
