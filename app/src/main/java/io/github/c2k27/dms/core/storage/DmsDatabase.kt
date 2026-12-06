package io.github.c2k27.dms.core.storage

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [VaultFileEntity::class, AuditEventEntity::class],
    version = 1,
    exportSchema = false
)
abstract class DmsDatabase : RoomDatabase() {
    abstract fun vaultFileDao(): VaultFileDao
    abstract fun auditEventDao(): AuditEventDao

    companion object {
        @Volatile
        private var INSTANCE: DmsDatabase? = null

        fun getInstance(context: Context): DmsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DmsDatabase::class.java,
                    "dms_local_vault.db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
