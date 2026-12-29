package io.github.c2k27.dms.core.storage

import androidx.room.Entity
import androidx.room.PrimaryKey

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

@Entity(tableName = "decoy_files")
data class DecoyFileEntity(
    @PrimaryKey val id: String,
    val opaqueAlias: String,
    val diskFileName: String,
    val displayLabel: String,
    val mimeType: String,
    val sizeBytes: Long,
    val folder: String = "",
    val tagsCsv: String = "",
    val sha256Hash: String = "",
    val sequenceOrder: Long = 0L
)

data class VaultItem(
    val entity: VaultFileEntity,
    val displayLabel: String,
    val mimeType: String,
    val sanitizationCode: String,
    val folder: String = "",
    val tags: List<String> = emptyList(),
    val isDecoy: Boolean = false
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
