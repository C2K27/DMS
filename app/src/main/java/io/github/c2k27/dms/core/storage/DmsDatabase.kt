package io.github.c2k27.dms.core.storage

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [VaultFileEntity::class, DecoyFileEntity::class, AuditEventEntity::class],
    version = 3,
    exportSchema = false
)
abstract class DmsDatabase : RoomDatabase() {
    abstract fun vaultFileDao(): VaultFileDao
    abstract fun decoyFileDao(): DecoyFileDao
    abstract fun auditEventDao(): AuditEventDao

    companion object {
        @Volatile
        private var INSTANCE: DmsDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE vault_files ADD COLUMN cryptoFormatVersion INTEGER NOT NULL DEFAULT 1"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `decoy_files` (
                        `id` TEXT NOT NULL,
                        `opaqueAlias` TEXT NOT NULL,
                        `diskFileName` TEXT NOT NULL,
                        `displayLabel` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `folder` TEXT NOT NULL,
                        `tagsCsv` TEXT NOT NULL,
                        `sha256Hash` TEXT NOT NULL,
                        `sequenceOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): DmsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DmsDatabase::class.java,
                    "dms_local_vault.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
