package io.github.c2k27.dms

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.c2k27.dms.core.audit.AuditEngine
import io.github.c2k27.dms.core.crypto.KeyBackingType
import io.github.c2k27.dms.core.crypto.VaultCryptoEngine
import io.github.c2k27.dms.core.crypto.VaultKeyProvider
import io.github.c2k27.dms.core.monitor.MonitoringCoordinator
import io.github.c2k27.dms.core.policy.PolicyEngine
import io.github.c2k27.dms.core.protection.ProtectionEngine
import io.github.c2k27.dms.core.risk.RiskAssessmentEngine
import io.github.c2k27.dms.core.storage.DecoyVaultRepository
import io.github.c2k27.dms.core.storage.DmsDatabase
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.core.storage.DmsPreferencesRepository
import io.github.c2k27.dms.core.storage.VaultRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class DmsVaultUsabilityAndDecoyTest {

    private lateinit var context: Context
    private lateinit var db: DmsDatabase
    private lateinit var cryptoEngine: VaultCryptoEngine
    private lateinit var preferences: DmsPreferencesRepository
    private lateinit var auditEngine: AuditEngine
    private lateinit var vaultRepo: VaultRepository
    private lateinit var decoyRepo: DecoyVaultRepository
    private lateinit var protectionEngine: ProtectionEngine
    private lateinit var coordinator: MonitoringCoordinator

    private class MemoryKeyProvider : VaultKeyProvider {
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
        val keyProvider = MemoryKeyProvider()
        cryptoEngine = VaultCryptoEngine(keyProvider)
        cryptoEngine.ensureMasterKey()
        cryptoEngine.ensureAuditKey()
        cryptoEngine.startAuthenticatedSession()
        preferences = DmsPreferencesRepository(context)
        auditEngine = AuditEngine(db.auditEventDao(), cryptoEngine)
        vaultRepo = VaultRepository(context, db.vaultFileDao(), cryptoEngine, auditEngine)
        decoyRepo = DecoyVaultRepository(context, db.decoyFileDao())
        protectionEngine = ProtectionEngine(
            context = context,
            cryptoEngine = cryptoEngine,
            preferences = preferences,
            vaultFileDao = db.vaultFileDao(),
            auditEngine = auditEngine
        )
        coordinator = MonitoringCoordinator(
            context = context,
            preferences = preferences,
            riskEngine = RiskAssessmentEngine(),
            policyEngine = PolicyEngine(),
            protectionEngine = protectionEngine,
            auditEngine = auditEngine,
            isVaultSessionActiveProvider = { cryptoEngine.isSessionActive() },
            screenInteractiveProvider = { false },
            keyguardLockedProvider = { true }
        )
    }

    @After
    fun tearDown() {
        runBlocking {
            decoyRepo.clearAllDecoyItems()
        }
        db.close()
    }

    @Test
    fun stockableDecoyVault_seedsStarterNotesAndRemainsIsolatedFromRealVault() = runBlocking {
        vaultRepo.createEncryptedNote("Secret Key Backup", "real-secret-payload").getOrThrow()

        val firstSeedCount = decoyRepo.seedRealisticStarterNotes()
        assertEquals(4, firstSeedCount)
        val secondSeedCount = decoyRepo.seedRealisticStarterNotes()
        assertEquals(0, secondSeedCount)

        val decoyItems = decoyRepo.getAllDecoyItemsOnce()
        assertEquals(4, decoyItems.size)
        assertTrue(decoyItems.all { it.isDecoy })

        val realEntities = vaultRepo.getActiveEntitiesOnce()
        assertEquals(1, realEntities.size)

        val grocery = decoyItems.first { it.displayLabel.contains("Grocery", ignoreCase = true) }
        val bytes = decoyRepo.readDecoyBytes(grocery)
        assertTrue(String(bytes, Charsets.UTF_8).contains("Weekly Groceries"))

        decoyRepo.clearAllDecoyItems()
        assertEquals(0, decoyRepo.getAllDecoyItemsOnce().size)
        assertEquals(1, vaultRepo.getActiveEntitiesOnce().size)
    }

    @Test
    fun realVault_bulkMoveTagAndEraseOperateCleanly() = runBlocking {
        val note1 = vaultRepo.createEncryptedNote("Alpha", "body-1").getOrThrow()
        val note2 = vaultRepo.createEncryptedNote("Beta", "body-2").getOrThrow()
        val note3 = vaultRepo.createEncryptedNote("Gamma", "body-3").getOrThrow()

        val moveReport = vaultRepo.bulkUpdateMetadata(
            items = listOf(note1, note2),
            newFolder = "Finance",
            tagsToAdd = listOf("tax", "2026")
        )
        assertEquals(2, moveReport.affectedCount)
        assertEquals(0, moveReport.failedCount)

        val refreshed = vaultRepo.getActiveEntitiesOnce().map { vaultRepo.decryptMetadata(it) }
        val movedAlpha = refreshed.first { it.displayLabel.startsWith("Alpha") }
        val untouchedGamma = refreshed.first { it.displayLabel.startsWith("Gamma") }
        assertEquals("Finance", movedAlpha.folder)
        assertTrue(movedAlpha.tags.contains("tax"))
        assertTrue(movedAlpha.tags.contains("2026"))
        assertEquals("", untouchedGamma.folder)

        val eraseReport = vaultRepo.bulkEraseFilesCryptographically(listOf(note1.entity, note2.entity))
        assertEquals(2, eraseReport.affectedCount)
        assertEquals(0, eraseReport.failedCount)
        val remaining = vaultRepo.getActiveEntitiesOnce()
        assertEquals(1, remaining.size)
        assertEquals(note3.entity.id, remaining.first().id)
    }

    @Test
    fun decoyVault_bulkMoveTagAndDeleteWorkWithoutTouchingRealVault() = runBlocking {
        vaultRepo.createEncryptedNote("Real Note", "keep-me").getOrThrow()
        decoyRepo.seedRealisticStarterNotes()
        val allDecoys = decoyRepo.getAllDecoyItemsOnce()
        val subset = allDecoys.take(2)

        val updateReport = decoyRepo.bulkUpdateMetadata(
            items = subset,
            newFolder = "Archive",
            tagsToAdd = listOf("decoy-tag")
        )
        assertEquals(2, updateReport.affectedCount)

        val updatedDecoys = decoyRepo.getAllDecoyItemsOnce()
        val movedCount = updatedDecoys.count { it.folder == "Archive" && it.tags.contains("decoy-tag") }
        assertEquals(2, movedCount)

        val deleteReport = decoyRepo.bulkDeleteDecoyItems(subset)
        assertEquals(2, deleteReport.affectedCount)
        assertEquals(2, decoyRepo.getAllDecoyItemsOnce().size)
        assertEquals(1, vaultRepo.getActiveEntitiesOnce().size)
    }

    @Test
    fun preEraseWarningLeadTimeClampsToHalfOfEraseWindow() {
        val shortTimer = DmsPolicyConfig(
            inactivityEraseEnabled = true,
            inactivityEraseMinutes = 60L,
            preEraseWarningLeadMinutes = 1_440L
        )
        assertEquals(30L * 60_000L, shortTimer.effectivePreEraseWarningLeadMs)

        val longTimer = DmsPolicyConfig(
            inactivityEraseEnabled = true,
            inactivityEraseMinutes = 10_080L,
            preEraseWarningLeadMinutes = 1_440L
        )
        assertEquals(1_440L * 60_000L, longTimer.effectivePreEraseWarningLeadMs)
    }

    @Test
    fun preEraseLocalWarning_firesOncePerCycleAndResetsAfterCheckIn() = runBlocking {
        val anchor = 1_700_000_000_000L
        preferences.updatePolicy { cfg ->
            cfg.copy(
                inactivityLockEnabled = false,
                inactivityEraseEnabled = true,
                inactivityEraseMinutes = 1_440L,
                preEraseWarningEnabled = true,
                preEraseWarningLeadMinutes = 360L,
                lastAuthTimestamp = anchor,
                lastActivityTimestamp = anchor,
                preEraseWarningSentForAuthTimestamp = 0L
            )
        }

        coordinator.evaluateTimersOffline(nowMillis = anchor + (600L * 60_000L))
        assertEquals(0L, preferences.getPolicySnapshot().preEraseWarningSentForAuthTimestamp)

        val insideWarningWindow = anchor + (1_200L * 60_000L)
        coordinator.evaluateTimersOffline(nowMillis = insideWarningWindow)
        assertEquals(anchor, preferences.getPolicySnapshot().preEraseWarningSentForAuthTimestamp)

        val warningEventsFirst = db.auditEventDao().observeRecentEvents(50).first()
            .count { it.eventCode == "PRE_ERASE_WARNING" }
        assertEquals(1, warningEventsFirst)

        coordinator.evaluateTimersOffline(nowMillis = insideWarningWindow + 60_000L)
        val warningEventsSecond = db.auditEventDao().observeRecentEvents(50).first()
            .count { it.eventCode == "PRE_ERASE_WARNING" }
        assertEquals(1, warningEventsSecond)

        val refreshedAnchor = insideWarningWindow + 120_000L
        preferences.updatePolicy { cfg ->
            cfg.copy(
                lastAuthTimestamp = refreshedAnchor,
                lastActivityTimestamp = refreshedAnchor,
                preEraseWarningSentForAuthTimestamp = 0L
            )
        }
        assertFalse(preferences.getPolicySnapshot().preEraseWarningSentForAuthTimestamp == refreshedAnchor)

        coordinator.evaluateTimersOffline(nowMillis = refreshedAnchor + (1_200L * 60_000L))
        assertEquals(refreshedAnchor, preferences.getPolicySnapshot().preEraseWarningSentForAuthTimestamp)
        val warningEventsThird = db.auditEventDao().observeRecentEvents(50).first()
            .count { it.eventCode == "PRE_ERASE_WARNING" }
        assertEquals(2, warningEventsThird)
    }
}
