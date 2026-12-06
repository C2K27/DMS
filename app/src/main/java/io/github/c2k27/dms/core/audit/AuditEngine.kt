package io.github.c2k27.dms.core.audit

import io.github.c2k27.dms.core.crypto.VaultCryptoEngine
import io.github.c2k27.dms.core.storage.AuditEventDao
import io.github.c2k27.dms.core.storage.AuditEventEntity
import io.github.c2k27.dms.core.storage.RiskLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AuditRecord(
    val id: Long,
    val timestamp: Long,
    val eventCode: String,
    val riskLevel: RiskLevel,
    val actionTaken: String,
    val detail: String,
    val isSimulated: Boolean
)

/**
 * Audit Engine (core.audit):
 * Maintains minimal, AES-256-GCM encrypted local security-event records with zero external transmission.
 */
class AuditEngine(
    private val auditEventDao: AuditEventDao,
    private val cryptoEngine: VaultCryptoEngine
) {
    fun observeRecentRecords(limit: Int = 80): Flow<List<AuditRecord>> {
        return auditEventDao.observeRecentEvents(limit).map { entities ->
            entities.map { entity ->
                AuditRecord(
                    id = entity.id,
                    timestamp = entity.timestamp,
                    eventCode = entity.eventCode,
                    riskLevel = RiskLevel.entries.firstOrNull { it.code == entity.riskLevel } ?: RiskLevel.LOW,
                    actionTaken = entity.actionTaken,
                    detail = cryptoEngine.decryptAuditDetail(entity.encryptedDetailBase64, entity.detailIvBase64),
                    isSimulated = entity.isSimulated
                )
            }
        }
    }

    suspend fun recordEvent(
        eventCode: String,
        riskLevel: RiskLevel,
        actionTaken: String,
        detail: String,
        isSimulated: Boolean = false,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val encrypted = cryptoEngine.encryptAuditDetail(detail)
        auditEventDao.insert(
            AuditEventEntity(
                timestamp = timestamp,
                eventCode = eventCode,
                riskLevel = riskLevel.code,
                actionTaken = actionTaken,
                encryptedDetailBase64 = encrypted.ciphertextBase64,
                detailIvBase64 = encrypted.ivBase64,
                isSimulated = isSimulated
            )
        )
    }

    suspend fun clearSimulatedRecords() {
        auditEventDao.clearSimulatedEvents()
    }

    suspend fun clearAllRecords() {
        auditEventDao.clearAllEvents()
    }
}
