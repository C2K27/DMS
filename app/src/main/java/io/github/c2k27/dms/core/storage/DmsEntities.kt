package io.github.c2k27.dms.core.storage

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Zero-metadata SQLite vault table:
 * - No plaintext original filenames, no plaintext original file dates, no absolute device paths.
 * - Randomized opaque storage ID & filename (`<randomHex>.dmsenc`).
 * - User-facing metadata (sanitized display label, MIME type, scrub status) is AES-256-GCM
 *   encrypted inside [encryptedMetadataBase64] with the AndroidKeyStore master key.
 */
@Entity(tableName = "vault_files")
data class VaultFileEntity(
    @PrimaryKey val id: String,
    val opaqueAlias: String,
    val encryptedFileName: String,
    val sizeBytes: Long,
    val wrappedKeyBase64: String,
    val keyIvBase64: String,
    val fileIvBase64: String,
    val encryptedMetadataBase64: String,
    val metadataIvBase64: String,
    val sha256Hash: String,
    val sequenceOrder: Long,
    val erased: Boolean = false,
    val cryptoFormatVersion: Int = 1
)

/**
 * Decrypted in-memory representation of a vault item (exists only while vault is unlocked).
 * Folder and tags are stored inside [VaultFileEntity.encryptedMetadataBase64] so zero
 * plaintext organization labels exist in SQLite when the vault is locked.
 */
data class VaultItem(
    val entity: VaultFileEntity,
    val displayLabel: String,
    val mimeType: String,
    val sanitizationCode: String,
    val folder: String = "",
    val tags: List<String> = emptyList()
)

@Entity(tableName = "audit_events")
data class AuditEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val eventCode: String,
    val riskLevel: String,
    val actionTaken: String,
    val encryptedDetailBase64: String,
    val detailIvBase64: String,
    val isSimulated: Boolean = false
)
