package io.github.c2k27.dms

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.c2k27.dms.core.audit.AuditEngine
import io.github.c2k27.dms.core.crypto.KeyBackingType
import io.github.c2k27.dms.core.crypto.VaultCryptoEngine
import io.github.c2k27.dms.core.crypto.VaultKeyProvider
import io.github.c2k27.dms.core.protection.ProtectionEngine
import io.github.c2k27.dms.core.recovery.RecoveryEngine
import io.github.c2k27.dms.core.risk.RiskAssessmentEngine
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.DmsDatabase
import io.github.c2k27.dms.core.storage.DmsPreferencesRepository
import io.github.c2k27.dms.core.storage.RiskLevel
import io.github.c2k27.dms.core.storage.VaultRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class DmsVaultAndBackupV2Test {

    private lateinit var context: Context
    private lateinit var db: DmsDatabase
    private lateinit var keyProvider: EpochMemoryKeyProvider
    private lateinit var cryptoEngine: VaultCryptoEngine
    private lateinit var auditEngine: AuditEngine
    private lateinit var vaultRepo: VaultRepository
    private lateinit var recoveryEngine: RecoveryEngine

    private class EpochMemoryKeyProvider : VaultKeyProvider {
        private val keys = mutableMapOf<Int, SecretKey>()
        private var epoch = 1
        private var auditKey: SecretKey? = null

        private fun gen(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

        override fun getActiveMasterKeyEpoch(): Int = epoch
        override fun setActiveMasterKeyEpoch(epoch: Int) {
            this.epoch = epoch.coerceAtLeast(1)
        }
        override fun getOrCreateVaultMasterKey(): SecretKey = getOrCreateVaultMasterKeyForEpoch(epoch)
        override fun getVaultMasterKeyOrNull(): SecretKey? = getVaultMasterKeyForEpochOrNull(epoch)
        override fun getOrCreateVaultMasterKeyForEpoch(epoch: Int): SecretKey =
            keys.getOrPut(epoch.coerceAtLeast(1)) { gen() }
        override fun getVaultMasterKeyForEpochOrNull(epoch: Int): SecretKey? = keys[epoch.coerceAtLeast(1)]
        override fun destroyVaultMasterKeyForEpoch(epoch: Int): Boolean {
            keys.remove(epoch.coerceAtLeast(1))
            return true
        }
        override fun getOrCreateAuditKey(): SecretKey = auditKey ?: gen().also { auditKey = it }
        override fun destroyAuditKey(): Boolean {
            auditKey = null
            return true
        }
        override fun hasVaultMasterKey(): Boolean = keys.containsKey(epoch)
        override fun destroyVaultMasterKey(): Boolean {
            keys.clear()
            return true
        }
        override fun getKeyBackingType(): KeyBackingType =
            if (hasVaultMasterKey()) KeyBackingType.TEE else KeyBackingType.UNINITIALIZED
        override fun computeFingerprintHex(seed: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(seed).take(12).joinToString(":") { "%02X".format(it) }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, DmsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        keyProvider = EpochMemoryKeyProvider()
        cryptoEngine = VaultCryptoEngine(keyProvider)
        auditEngine = AuditEngine(db.auditEventDao(), cryptoEngine)
        vaultRepo = VaultRepository(context, db.vaultFileDao(), cryptoEngine, auditEngine)
        recoveryEngine = RecoveryEngine(
            context = context,
            vaultRepository = vaultRepo,
            preferences = DmsPreferencesRepository(context),
            auditEngine = auditEngine
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun vaultItemRenameEncryptedFoldersTagsAndMasterKeyRotation() = runBlocking {
        val originalBytes = "Top secret passport scan payload".toByteArray(Charsets.UTF_8)
        val created = vaultRepo.importDecryptedBytes(
            originalName = "scan_001.pdf",
            mimeType = "application/pdf",
            bytes = originalBytes,
            folder = "Personal",
            tags = listOf("passport", "travel")
        ).getOrThrow()

        assertEquals(VaultCryptoEngine.FORMAT_V2_AAD, created.entity.cryptoFormatVersion)
        assertEquals("Personal", created.folder)
        assertEquals(listOf("passport", "travel"), created.tags)

        // Rename and update encrypted folder/tags
        val updated = vaultRepo.updateItemMetadata(
            existing = created,
            newLabel = "Passport 2026.pdf",
            newFolder = "IDs",
            newTags = listOf("#passport", "gov-id", "passport") // dedup + strip '#'
        ).getOrThrow()

        assertEquals("Passport 2026.pdf", updated.displayLabel)
        assertEquals("IDs", updated.folder)
        assertEquals(listOf("passport", "gov-id"), updated.tags)

        // Verify persisted SQLite row contains zero plaintext label/folder/tags
        val persistedEntity = db.vaultFileDao().getById(created.entity.id)!!
        assertFalse(persistedEntity.encryptedMetadataBase64.contains("Passport"))
        assertFalse(persistedEntity.encryptedMetadataBase64.contains("IDs"))
        assertFalse(persistedEntity.encryptedMetadataBase64.contains("gov-id"))

        // Rotate Master Key epoch 1 -> 2 and verify metadata + file bytes stay intact
        val rotation = vaultRepo.rotateMasterKey(currentEpoch = 1).getOrThrow()
        assertEquals(1, rotation.previousEpoch)
        assertEquals(2, rotation.newEpoch)
        assertEquals(1, rotation.rotatedObjectCount)
        assertEquals(2, cryptoEngine.getActiveMasterKeyEpoch())

        val reloadedEntity = db.vaultFileDao().getById(created.entity.id)!!
        val decryptedMeta = vaultRepo.decryptMetadata(reloadedEntity)
        assertEquals("Passport 2026.pdf", decryptedMeta.displayLabel)
        assertEquals("IDs", decryptedMeta.folder)
        assertEquals(listOf("passport", "gov-id"), decryptedMeta.tags)
        assertArrayEquals(originalBytes, vaultRepo.decryptToBytes(reloadedEntity))
    }

    @Test
    fun streamingDmsVaultV2MultiChunkRoundTripTamperAndTruncationRejection() = runBlocking {
        // Create 3 items: 0-byte empty note, small text note, and 150 KiB binary file (>2 chunks at 64 KiB)
        val largeBytes = ByteArray(150 * 1024).also { SecureRandom().nextBytes(it) }
        val smallBytes = "Emergency seed recovery checklist".toByteArray(Charsets.UTF_8)
        val emptyBytes = ByteArray(0)

        vaultRepo.importDecryptedBytes(
            originalName = "checklist.txt",
            mimeType = "text/plain",
            bytes = smallBytes,
            folder = "Finance",
            tags = listOf("offline", "primary")
        ).getOrThrow()
        vaultRepo.importDecryptedBytes(
            originalName = "large_evidence.bin",
            mimeType = "application/octet-stream",
            bytes = largeBytes,
            folder = "Work",
            tags = listOf("multi-chunk")
        ).getOrThrow()
        vaultRepo.importDecryptedBytes(
            originalName = "empty.txt",
            mimeType = "text/plain",
            bytes = emptyBytes
        ).getOrThrow()

        // Export streaming DMSVAULT_V2 container (lower KDF iterations only in test for speed)
        val archiveOut = ByteArrayOutputStream()
        val exportReport = recoveryEngine.exportEncryptedContainer(
            outputStream = archiveOut,
            recoveryPassword = "correct-horse-battery-staple",
            kdfIterations = 12_000,
            chunkSize = 64 * 1024
        )
        val archiveBytes = archiveOut.toByteArray()

        assertEquals(RecoveryEngine.FORMAT_VERSION_V2, exportReport.formatVersion)
        assertEquals(3, exportReport.fileCount)
        assertEquals((largeBytes.size + smallBytes.size).toLong(), exportReport.totalPayloadBytes)
        assertTrue(archiveBytes.copyOfRange(0, 8).contentEquals("DMSVLT02".toByteArray(Charsets.US_ASCII)))

        // 1. Structural & full-archive SHA-256 verification
        val verifyReport = recoveryEngine.verifyBackupIntegrity(ByteArrayInputStream(archiveBytes))
        assertTrue(verifyReport.isValidFormat)
        assertTrue(verifyReport.sha256Matches)
        assertEquals(RecoveryEngine.FORMAT_VERSION_V2, verifyReport.formatVersion)
        assertEquals(3, verifyReport.fileCount)
        assertEquals(exportReport.containerSha256, verifyReport.containerSha256)

        // 2. Non-destructive restore test passes with right password and rejects wrong password
        val testOk = recoveryEngine.runNonDestructiveRestoreTest(
            ByteArrayInputStream(archiveBytes),
            "correct-horse-battery-staple"
        )
        assertTrue(testOk.success)
        assertEquals(3, testOk.verifiedFileCount)
        assertEquals(exportReport.totalPayloadBytes, testOk.verifiedTotalBytes)

        val testWrongPw = recoveryEngine.runNonDestructiveRestoreTest(
            ByteArrayInputStream(archiveBytes),
            "wrong-password-123"
        )
        assertFalse(testWrongPw.success)

        // 3. Single-bit flip in chunk payload must fail authentication
        val flipped = archiveBytes.copyOf()
        val midIdx = flipped.size / 2
        flipped[midIdx] = (flipped[midIdx].toInt() xor 0x01).toByte()
        assertFalse(
            recoveryEngine.runNonDestructiveRestoreTest(
                ByteArrayInputStream(flipped),
                "correct-horse-battery-staple"
            ).success
        )

        // 4. Truncated archive must fail both integrity check and restore test
        val truncated = archiveBytes.copyOf(archiveBytes.size - 20)
        assertFalse(recoveryEngine.verifyBackupIntegrity(ByteArrayInputStream(truncated)).isValidFormat)
        assertFalse(
            recoveryEngine.runNonDestructiveRestoreTest(
                ByteArrayInputStream(truncated),
                "correct-horse-battery-staple"
            ).success
        )

        // 5. Full live restore into fresh empty vault preserves folder, tags, and exact bytes
        db.vaultFileDao().deleteAll()
        assertEquals(0, db.vaultFileDao().getActiveFilesOnce().size)

        val liveRestore = recoveryEngine.restoreContainerFromStream(
            ByteArrayInputStream(archiveBytes),
            "correct-horse-battery-staple"
        )
        assertTrue(liveRestore.success)
        assertEquals(3, liveRestore.verifiedFileCount)

        val restoredEntities = db.vaultFileDao().getActiveFilesOnce()
        assertEquals(3, restoredEntities.size)
        val restoredByName = restoredEntities.associateBy { vaultRepo.decryptMetadata(it).displayLabel }

        val restoredChecklist = vaultRepo.decryptMetadata(restoredByName.getValue("checklist.txt"))
        assertEquals("Finance", restoredChecklist.folder)
        assertEquals(listOf("offline", "primary"), restoredChecklist.tags)
        assertArrayEquals(smallBytes, vaultRepo.decryptToBytes(restoredChecklist.entity))

        val restoredLarge = vaultRepo.decryptMetadata(restoredByName.getValue("large_evidence.bin"))
        assertEquals("Work", restoredLarge.folder)
        assertEquals(listOf("multi-chunk"), restoredLarge.tags)
        assertArrayEquals(largeBytes, vaultRepo.decryptToBytes(restoredLarge.entity))

        val restoredEmpty = vaultRepo.decryptMetadata(restoredByName.getValue("empty.txt"))
        assertArrayEquals(emptyBytes, vaultRepo.decryptToBytes(restoredEmpty.entity))
    }

    @Test
    fun legacyDmsVaultV1ReadVerifyAndRestoreFallbackRemainsSupported() = runBlocking {
        val password = "legacy-backup-passphrase"
        val fileBytes = "Legacy v1 secret document".toByteArray(Charsets.UTF_8)
        val fileSha = MessageDigest.getInstance("SHA-256").digest(fileBytes).joinToString("") { "%02x".format(it) }

        val manifestJson = JSONObject().apply {
            put("version", 1)
            put("createdAt", 1_700_000_000_000L)
            put("fileCount", 1)
            put(
                "files",
                JSONArray().put(
                    JSONObject().apply {
                        put("originalName", "legacy_doc.txt")
                        put("mimeType", "text/plain")
                        put("sizeBytes", fileBytes.size.toLong())
                        put("sha256", fileSha)
                        put("contentBase64", Base64.getEncoder().encodeToString(fileBytes))
                    }
                )
            )
        }.toString().toByteArray(Charsets.UTF_8)

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val iterations = 12_000
        val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, iterations, 256))
            .encoded
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(manifestJson)

        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val ivB64 = Base64.getEncoder().encodeToString(iv)
        val ctB64 = Base64.getEncoder().encodeToString(ct)
        val containerSha = MessageDigest.getInstance("SHA-256")
            .digest("DMSVAULT_V1|$iterations|$saltB64|$ivB64|$ctB64".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        val v1JsonBytes = JSONObject().apply {
            put("format", "DMSVAULT_V1")
            put("kdf", "PBKDF2WithHmacSHA256")
            put("iterations", iterations)
            put("createdAt", 1_700_000_000_000L)
            put("fileCount", 1)
            put("saltBase64", saltB64)
            put("ivBase64", ivB64)
            put("ciphertextBase64", ctB64)
            put("containerSha256", containerSha)
        }.toString().toByteArray(Charsets.UTF_8)

        val verify = recoveryEngine.verifyBackupIntegrity(ByteArrayInputStream(v1JsonBytes))
        assertTrue(verify.isValidFormat)
        assertTrue(verify.sha256Matches)
        assertEquals(RecoveryEngine.FORMAT_VERSION_V1, verify.formatVersion)

        val restoreTest = recoveryEngine.runNonDestructiveRestoreTest(ByteArrayInputStream(v1JsonBytes), password)
        assertTrue(restoreTest.success)
        assertEquals(RecoveryEngine.FORMAT_VERSION_V1, restoreTest.formatVersion)
        assertEquals(1, restoreTest.verifiedFileCount)

        val live = recoveryEngine.restoreContainerFromStream(ByteArrayInputStream(v1JsonBytes), password)
        assertTrue(live.success)
        assertEquals(1, live.verifiedFileCount)
        val entity = db.vaultFileDao().getActiveFilesOnce().single()
        assertEquals("legacy_doc.txt", vaultRepo.decryptMetadata(entity).displayLabel)
        assertArrayEquals(fileBytes, vaultRepo.decryptToBytes(entity))
    }

    @Test
    fun stealthDuressWipeDestroysAllKeysPurgesAuditLogsAndResetsDmsState() = runBlocking {
        val prefs = DmsPreferencesRepository(context)
        val riskEngine = RiskAssessmentEngine()
        val protectionEngine = ProtectionEngine(
            context = context,
            cryptoEngine = cryptoEngine,
            preferences = prefs,
            vaultFileDao = db.vaultFileDao(),
            auditEngine = auditEngine
        )

        // Seed primary PIN, rotated epoch-2 key, encrypted file, audit trail, risk signals, and alert state
        val primaryPin = cryptoEngine.hashPin("918273")
        vaultRepo.importDecryptedBytes(
            originalName = "keys.txt",
            mimeType = "text/plain",
            bytes = "Top secret seed".toByteArray(Charsets.UTF_8),
            folder = "Finance"
        ).getOrThrow()
        vaultRepo.rotateMasterKey(currentEpoch = 1).getOrThrow()
        val oldEpoch2Key = keyProvider.getVaultMasterKeyForEpochOrNull(2)
        val oldAuditKey = keyProvider.getOrCreateAuditKey()

        riskEngine.evaluateSignals(
            listOf(
                SignalEvent(SignalType.AIRPLANE_MODE_ON),
                SignalEvent(SignalType.USB_DATA_CONNECTED)
            ),
            SignalEvent(SignalType.USB_DATA_CONNECTED)
        )
        auditEngine.recordEvent("TEST_SENSITIVE", RiskLevel.HIGH, "LOCK_VAULT", "Prior security event")
        prefs.updatePolicy { cfg ->
            cfg.copy(
                pinConfigured = true,
                pinSaltBase64 = primaryPin.saltBase64,
                pinHashBase64 = primaryPin.hashBase64,
                masterKeyEpoch = 2,
                failedAuthCount = 4,
                pinLockoutUntilMillis = System.currentTimeMillis() + 60_000L,
                airplaneStartedAtMillis = System.currentTimeMillis() - 30_000L,
                lastBackupTimestamp = System.currentTimeMillis() - 10_000L,
                lastBackupSha256 = "abcdef123456",
                lastBackupFileCount = 1,
                recoveryKeyFingerprint = "AA:BB:CC",
                lastBackupVerifiedTimestamp = System.currentTimeMillis() - 5_000L,
                lastBackupVerifiedFileCount = 1,
                lastBackupVerifiedFormatVersion = 2,
                lastBackupHealthPassed = true,
                currentRiskLevel = RiskLevel.HIGH,
                lastAttentionReason = "Suspicious USB host connected"
            )
        }

        // Execute zero-trace stealth duress wipe and DMS reset
        protectionEngine.executeStealthDuressWipeAndReset(
            riskEngine = riskEngine,
            openCleanEmptySession = true
        )

        // 1. Vault files, ciphertext blobs, and ALL audit logs (zero wipe entry!) must be gone
        assertTrue(db.vaultFileDao().getActiveFilesOnce().isEmpty())
        assertTrue(auditEngine.observeRecentRecords(50).first().isEmpty())
        val vaultDir = java.io.File(context.filesDir, "dms_vault")
        assertFalse(vaultDir.exists() && (vaultDir.listFiles()?.isNotEmpty() == true))

        // 2. Old master key epoch 2 and old audit key destroyed; fresh epoch-1 keys provisioned & session open
        assertEquals(1, cryptoEngine.getActiveMasterKeyEpoch())
        assertTrue(cryptoEngine.isSessionActive())
        assertTrue(keyProvider.getVaultMasterKeyForEpochOrNull(2) == null)
        assertFalse(oldEpoch2Key?.encoded.contentEquals(keyProvider.getOrCreateVaultMasterKey().encoded))
        assertFalse(oldAuditKey.encoded.contentEquals(keyProvider.getOrCreateAuditKey().encoded))

        // 3. Primary PIN preserved while DMS alerts, timers, lockouts, and backup pointers reset cleanly
        val after = prefs.getPolicySnapshot()
        assertTrue(after.pinConfigured)
        assertEquals(primaryPin.saltBase64, after.pinSaltBase64)
        assertEquals(primaryPin.hashBase64, after.pinHashBase64)
        assertTrue(cryptoEngine.verifyPin("918273", after.pinSaltBase64, after.pinHashBase64))
        assertFalse(after.isVaultLocked)
        assertEquals(1, after.masterKeyEpoch)
        assertEquals(RiskLevel.LOW, after.currentRiskLevel)
        assertEquals("", after.lastAttentionReason)
        assertEquals(0, after.failedAuthCount)
        assertEquals(0L, after.pinLockoutUntilMillis)
        assertEquals(0L, after.airplaneStartedAtMillis)
        assertEquals(0L, after.lastBackupTimestamp)
        assertEquals("", after.lastBackupSha256)
        assertEquals(0, after.lastBackupFileCount)
        assertEquals("", after.recoveryKeyFingerprint)
        assertEquals(0L, after.lastBackupVerifiedTimestamp)
        assertEquals(0, after.lastBackupVerifiedFileCount)
        assertEquals(0, after.lastBackupVerifiedFormatVersion)
        assertFalse(after.lastBackupHealthPassed)
    }
}
