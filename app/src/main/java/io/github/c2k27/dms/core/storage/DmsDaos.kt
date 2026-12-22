package io.github.c2k27.dms.core.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultFileDao {
    @Query("SELECT * FROM vault_files WHERE erased = 0 ORDER BY sequenceOrder DESC")
    fun observeActiveFiles(): Flow<List<VaultFileEntity>>

    @Query("SELECT * FROM vault_files WHERE erased = 0 ORDER BY sequenceOrder DESC")
    suspend fun getActiveFilesOnce(): List<VaultFileEntity>

    @Query("SELECT * FROM vault_files WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): VaultFileEntity?

    @Query("SELECT COALESCE(MAX(sequenceOrder), 0) FROM vault_files")
    suspend fun getMaxSequenceOrder(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(file: VaultFileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(files: List<VaultFileEntity>)

    @Query("DELETE FROM vault_files WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM vault_files")
    suspend fun deleteAll()
}

@Dao
interface AuditEventDao {
    @Query("SELECT * FROM audit_events ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int = 100): Flow<List<AuditEventEntity>>

    @Query("SELECT * FROM audit_events WHERE isSimulated = 0 ORDER BY timestamp DESC LIMIT :limit")
    fun observeRealEvents(limit: Int = 50): Flow<List<AuditEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: AuditEventEntity): Long

    @Query("DELETE FROM audit_events WHERE isSimulated = 1")
    suspend fun clearSimulatedEvents()

    @Query("DELETE FROM audit_events")
    suspend fun clearAllEvents()
}
