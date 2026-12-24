package io.github.c2k27.dms

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.BatteryManager
import android.os.UserManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.c2k27.dms.core.audit.AuditEngine
import io.github.c2k27.dms.core.crypto.KeyBackingType
import io.github.c2k27.dms.core.crypto.VaultCryptoEngine
import io.github.c2k27.dms.core.crypto.VaultKeyProvider
import io.github.c2k27.dms.core.monitor.DmsSignalReceiver
import io.github.c2k27.dms.core.monitor.MonitoringCoordinator
import io.github.c2k27.dms.core.policy.PolicyEngine
import io.github.c2k27.dms.core.protection.PendingFallbackUsbWipe
import io.github.c2k27.dms.core.protection.ProtectionEngine
import io.github.c2k27.dms.core.protection.UsbGraceCancelOutcome
import io.github.c2k27.dms.core.protection.UsbWipeDecision
import io.github.c2k27.dms.core.protection.UsbWipeExecutionResult
import io.github.c2k27.dms.core.protection.UsbWipePolicyEvaluator
import io.github.c2k27.dms.core.risk.RiskAssessmentEngine
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.DmsDatabase
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.core.storage.DmsPreferencesRepository
import io.github.c2k27.dms.core.storage.RiskLevel
import io.github.c2k27.dms.core.storage.UsbWipeTarget
import io.github.c2k27.dms.core.storage.VaultRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class DmsUsbConnectWipeTest {

    private lateinit var context: Context
    private lateinit var db: DmsDatabase
    private lateinit var keyProvider: MemoryKeyProvider
    private lateinit var cryptoEngine: VaultCryptoEngine
    private lateinit var preferences: DmsPreferencesRepository
    private lateinit var auditEngine: AuditEngine
    private lateinit var vaultRepo: VaultRepository
    private lateinit var riskEngine: RiskAssessmentEngine
    private lateinit var policyEngine: PolicyEngine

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
        keyProvider = MemoryKeyProvider()
        cryptoEngine = VaultCryptoEngine(keyProvider)
        preferences = DmsPreferencesRepository(context)
        auditEngine = AuditEngine(db.auditEventDao(), cryptoEngine)
        vaultRepo = VaultRepository(context, db.vaultFileDao(), cryptoEngine, auditEngine)
        riskEngine = RiskAssessmentEngine()
        policyEngine = PolicyEngine()
        preferences.clearFallbackUsbWipe()
    }

    @After
    fun tearDown() {
        preferences.clearFallbackUsbWipe()
        db.close()
    }

    @Test
    fun policyDefaultsOffAndTrustedPortFilterDistinguishesChargersFromDataHosts() {
        val defaultPolicy = DmsPolicyConfig()
        assertFalse(defaultPolicy.usbConnectWipeEnabled)
        assertEquals(UsbWipeTarget.APP_VAULT_ONLY, defaultPolicy.usbWipeTarget)
        assertEquals(10, defaultPolicy.usbWipeGraceDelaySeconds)
        assertTrue(defaultPolicy.usbWipeTrustedPortFilterEnabled)

        // Disarmed ignores everything
        val disarmedEval = UsbWipePolicyEvaluator.evaluateTrigger(
            config = defaultPolicy,
            event = SignalEvent(SignalType.USB_DATA_CONNECTED, detail = "PC host"),
            isDeviceScreenOn = false,
            isKeyguardLocked = true,
            isVaultSessionActive = false
        )
        assertEquals(UsbWipeDecision.IGNORED_DISARMED, disarmedEval.decision)

        // Armed with Trusted Port Filter ON ignores wall/AC chargers
        val armedLocked = defaultPolicy.copy(
            usbConnectWipeEnabled = true,
            isVaultLocked = true,
            usbWipeTrustedPortFilterEnabled = true,
            usbWipeGraceDelaySeconds = 10
        )
        val chargerEval = UsbWipePolicyEvaluator.evaluateTrigger(
            config = armedLocked,
            event = SignalEvent(SignalType.USB_CHARGING_ONLY, detail = "Wall charger"),
            isDeviceScreenOn = false,
            isKeyguardLocked = true,
            isVaultSessionActive = false
        )
        assertEquals(UsbWipeDecision.IGNORED_FILTERED_PORT_OR_CHARGER, chargerEval.decision)

        // Data host, ADB, and untrusted USB HID trigger grace delay when locked
        for (signal in listOf(
            SignalType.USB_DATA_CONNECTED,
            SignalType.ADB_ENABLED_CHANGE,
            SignalType.BADUSB_UNTRUSTED_HID,
            SignalType.BADUSB_COMPOSITE_SPOOF
        )) {
            val eval = UsbWipePolicyEvaluator.evaluateTrigger(
                config = armedLocked,
                event = SignalEvent(signal, detail = "Test $signal"),
                isDeviceScreenOn = true,
                isKeyguardLocked = false,
                isVaultSessionActive = false
            )
            assertEquals("Expected grace delay for $signal", UsbWipeDecision.START_GRACE_DELAY, eval.decision)
        }

        // Strict mode (Trusted Port Filter OFF) also triggers on charging-only USB
        val strictEval = UsbWipePolicyEvaluator.evaluateTrigger(
            config = armedLocked.copy(usbWipeTrustedPortFilterEnabled = false, usbWipeGraceDelaySeconds = 0),
            event = SignalEvent(SignalType.USB_CHARGING_ONLY, detail = "Unknown USB power"),
            isDeviceScreenOn = false,
            isKeyguardLocked = true,
            isVaultSessionActive = false
        )
        assertEquals(UsbWipeDecision.TRIGGER_IMMEDIATE, strictEval.decision)
    }

    @Test
    fun lockedAndScreenOffGateBlocksAccidentalTriggersWhileVaultUnlocked() {
        val armedUnlocked = DmsPolicyConfig(
            usbConnectWipeEnabled = true,
            isVaultLocked = false,
            usbWipeGraceDelaySeconds = 0,
            usbWipeTrustedPortFilterEnabled = true
        )

        // Vault unlocked + screen ON + keyguard unlocked -> ignored cleanly
        val activeUseEval = UsbWipePolicyEvaluator.evaluateTrigger(
            config = armedUnlocked,
            event = SignalEvent(SignalType.USB_DATA_CONNECTED, detail = "Owner plugged PC while unlocked"),
            isDeviceScreenOn = true,
            isKeyguardLocked = false,
            isVaultSessionActive = true
        )
        assertEquals(UsbWipeDecision.IGNORED_UNLOCKED_SCREEN_ON, activeUseEval.decision)

        // Screen OFF even if vault session hadn't locked yet -> triggers!
        val screenOffEval = UsbWipePolicyEvaluator.evaluateTrigger(
            config = armedUnlocked,
            event = SignalEvent(SignalType.USB_DATA_CONNECTED, detail = "Plugged while screen off"),
            isDeviceScreenOn = false,
            isKeyguardLocked = false,
            isVaultSessionActive = true
        )
        assertEquals(UsbWipeDecision.TRIGGER_IMMEDIATE, screenOffEval.decision)

        // Simulated events NEVER trigger real wipe
        val simEval = UsbWipePolicyEvaluator.evaluateTrigger(
            config = armedUnlocked.copy(isVaultLocked = true),
            event = SignalEvent(SignalType.USB_DATA_CONNECTED, detail = "SIM", isSimulated = true),
            isDeviceScreenOn = false,
            isKeyguardLocked = true,
            isVaultSessionActive = false
        )
        assertEquals(UsbWipeDecision.IGNORED_SIMULATED, simEval.decision)
    }

    @Test
    fun graceDelayStartsCountdownAndPrimaryOwnerAuthCancelsAccidentalPlug() = runBlocking {
        val protectionEngine = ProtectionEngine(context, cryptoEngine, preferences, db.vaultFileDao(), auditEngine)
        val coordinator = MonitoringCoordinator(
            context = context,
            preferences = preferences,
            riskEngine = riskEngine,
            policyEngine = policyEngine,
            protectionEngine = protectionEngine,
            auditEngine = auditEngine,
            isVaultSessionActiveProvider = { false },
            screenInteractiveProvider = { true },
            keyguardLockedProvider = { false }
        )

        val created = vaultRepo.createEncryptedNote("Safe Note", "Must survive cancelled plug").getOrThrow()
        preferences.updatePolicy {
            it.copy(
                isVaultLocked = true,
                usbConnectWipeEnabled = true,
                usbWipeTarget = UsbWipeTarget.APP_VAULT_ONLY,
                usbWipeGraceDelaySeconds = 10,
                usbWipeTrustedPortFilterEnabled = true
            )
        }

        val t0 = 1_700_000_000_000L
        coordinator.handleLiveSignal(
            SignalEvent(
                type = SignalType.USB_DATA_CONNECTED,
                timestamp = t0,
                detail = "Car infotainment USB hub"
            )
        )

        val afterAttach = preferences.getPolicySnapshot()
        assertEquals(t0 + 10_000L, afterAttach.usbWipePendingDeadlineMillis)
        assertNotNull(preferences.peekFallbackUsbWipe())
        assertEquals(1, db.vaultFileDao().getActiveFilesOnce().size)

        // Owner unlocks with primary PIN 4 seconds later (before 10s deadline)
        val outcome = coordinator.cancelPendingUsbWipeOnOwnerAuth(nowMillis = t0 + 4_000L)
        assertEquals(UsbGraceCancelOutcome.CANCELLED_BY_OWNER, outcome)
        assertNull(preferences.peekFallbackUsbWipe())
        assertEquals(0L, preferences.getPolicySnapshot().usbWipePendingDeadlineMillis)

        // Vault file remains completely intact and decryptable
        assertEquals(1, db.vaultFileDao().getActiveFilesOnce().size)
        val decrypted = String(vaultRepo.decryptToBytes(created.entity), Charsets.UTF_8)
        assertEquals("Must survive cancelled plug", decrypted)
    }

    @Test
    fun overdueUnlockAfterGraceExpiryExecutesVaultWipeInsteadOfCancelling() = runBlocking {
        val protectionEngine = ProtectionEngine(context, cryptoEngine, preferences, db.vaultFileDao(), auditEngine)
        val coordinator = MonitoringCoordinator(
            context = context,
            preferences = preferences,
            riskEngine = riskEngine,
            policyEngine = policyEngine,
            protectionEngine = protectionEngine,
            auditEngine = auditEngine,
            isVaultSessionActiveProvider = { false },
            screenInteractiveProvider = { false },
            keyguardLockedProvider = { true }
        )

        vaultRepo.createEncryptedNote("Sensitive", "Should erase after 3s grace expiry").getOrThrow()
        preferences.updatePolicy {
            it.copy(
                isVaultLocked = true,
                usbConnectWipeEnabled = true,
                usbWipeTarget = UsbWipeTarget.APP_VAULT_ONLY,
                usbWipeGraceDelaySeconds = 3
            )
        }

        val t0 = 1_700_000_000_000L
        coordinator.handleLiveSignal(
            SignalEvent(SignalType.USB_DATA_CONNECTED, timestamp = t0, detail = "Forensic host")
        )

        // Owner tries to cancel 5 seconds later (deadline was t0 + 3s) -> overdue wipe runs!
        val outcome = coordinator.cancelPendingUsbWipeOnOwnerAuth(nowMillis = t0 + 5_000L)
        assertEquals(UsbGraceCancelOutcome.EXPIRED_WIPE_EXECUTED, outcome)
        assertEquals(0, db.vaultFileDao().getActiveFilesOnce().size)
        assertEquals(0, db.auditEventDao().observeRecentEvents(50).first().size)
        assertNull(preferences.peekFallbackUsbWipe())
    }

    @Test
    fun zeroSecondVaultOnlyUsbConnectWipePerformsImmediateZeroTraceErasurePreservingPin() = runBlocking {
        val protectionEngine = ProtectionEngine(context, cryptoEngine, preferences, db.vaultFileDao(), auditEngine)
        val coordinator = MonitoringCoordinator(
            context = context,
            preferences = preferences,
            riskEngine = riskEngine,
            policyEngine = policyEngine,
            protectionEngine = protectionEngine,
            auditEngine = auditEngine,
            isVaultSessionActiveProvider = { false },
            screenInteractiveProvider = { false },
            keyguardLockedProvider = { true }
        )

        val pinCred = cryptoEngine.hashPin("482910")
        vaultRepo.createEncryptedNote("Secret Doc", "Confidential payload").getOrThrow()
        preferences.updatePolicy {
            it.copy(
                pinConfigured = true,
                pinSaltBase64 = pinCred.saltBase64,
                pinHashBase64 = pinCred.hashBase64,
                isVaultLocked = true,
                usbConnectWipeEnabled = true,
                usbWipeTarget = UsbWipeTarget.APP_VAULT_ONLY,
                usbWipeGraceDelaySeconds = 0
            )
        }

        coordinator.handleLiveSignal(
            SignalEvent(SignalType.USB_DATA_CONNECTED, detail = "Untrusted USB data host")
        )

        assertEquals(0, db.vaultFileDao().getActiveFilesOnce().size)
        assertEquals(0, db.auditEventDao().observeRecentEvents(50).first().size)
        assertNull(preferences.peekFallbackUsbWipe())

        val postPolicy = preferences.getPolicySnapshot()
        assertTrue(postPolicy.pinConfigured)
        assertTrue(cryptoEngine.verifyPin("482910", postPolicy.pinSaltBase64, postPolicy.pinHashBase64))
        assertEquals(RiskLevel.LOW, postPolicy.currentRiskLevel)
        assertEquals("", postPolicy.lastAttentionReason)
        assertEquals(0L, postPolicy.usbWipePendingDeadlineMillis)
    }

    @Test
    fun directBootUsbAttachQueuesFallbackWipeAndDrainsOnNextUnlock() = runBlocking {
        vaultRepo.createEncryptedNote("DirectBoot Secret", "Wipe on wake").getOrThrow()
        preferences.updatePolicy {
            it.copy(
                isVaultLocked = true,
                usbConnectWipeEnabled = true,
                usbWipeTarget = UsbWipeTarget.APP_VAULT_ONLY,
                usbWipeGraceDelaySeconds = 0,
                usbWipeTrustedPortFilterEnabled = true
            )
        }

        // Simulate Direct Boot (device booted, user not unlocked yet)
        val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
        Shadows.shadowOf(userManager).setUserUnlocked(false)

        // 1. Wall AC charger during Direct Boot must NOT enqueue a fallback wipe
        val stickyAc = Intent(Intent.ACTION_BATTERY_CHANGED).apply {
            putExtra(BatteryManager.EXTRA_PLUGGED, BatteryManager.BATTERY_PLUGGED_AC)
        }
        context.sendStickyBroadcast(stickyAc)
        DmsSignalReceiver().onReceive(context, Intent(Intent.ACTION_POWER_CONNECTED))
        assertNull(preferences.peekFallbackUsbWipe())

        // 2. USB device attach during Direct Boot MUST enqueue fallback wipe in Device Protected Storage
        DmsSignalReceiver().onReceive(context, Intent(UsbManager.ACTION_USB_DEVICE_ATTACHED))
        val queued = preferences.peekFallbackUsbWipe()
        assertNotNull(queued)
        assertTrue(queued!!.queuedDuringDirectBootOrBlocked)
        assertEquals(UsbWipeTarget.APP_VAULT_ONLY, queued.target)

        // 3. User unlocks phone -> coordinator drains Fallback Wipe Queue and executes vault wipe
        Shadows.shadowOf(userManager).setUserUnlocked(true)
        val protectionEngine = ProtectionEngine(context, cryptoEngine, preferences, db.vaultFileDao(), auditEngine)
        val coordinator = MonitoringCoordinator(
            context = context,
            preferences = preferences,
            riskEngine = riskEngine,
            policyEngine = policyEngine,
            protectionEngine = protectionEngine,
            auditEngine = auditEngine
        )

        val result = coordinator.drainFallbackAndGraceQueue(nowMillis = queued.deadlineMillis + 1_000L)
        assertTrue(result is UsbWipeExecutionResult.VaultWiped)
        assertFalse((result as UsbWipeExecutionResult.VaultWiped).fallbackFromDeviceReset)
        assertEquals(0, db.vaultFileDao().getActiveFilesOnce().size)
        assertNull(preferences.peekFallbackUsbWipe())
    }

    @Test
    fun fullDeviceResetDispatchesWhenAdminActiveAndFallsBackImmediatelyWhenMissingOrOemBlocked() = runBlocking {
        // Case A: Device Admin OFF -> falls back immediately to zero-trace App Vault wipe
        vaultRepo.createEncryptedNote("Case A", "Admin missing fallback").getOrThrow()
        val engineNoAdmin = ProtectionEngine(context, cryptoEngine, preferences, db.vaultFileDao(), auditEngine)
        assertFalse(engineNoAdmin.isDeviceAdminActive())

        val fallbackNoAdmin = engineNoAdmin.executeUsbConnectWipe(
            target = UsbWipeTarget.FULL_DEVICE_RESET,
            reason = "USB host attached while admin off",
            riskEngine = riskEngine
        )
        assertTrue(fallbackNoAdmin is UsbWipeExecutionResult.VaultWiped)
        assertTrue((fallbackNoAdmin as UsbWipeExecutionResult.VaultWiped).fallbackFromDeviceReset)
        assertEquals(0, db.vaultFileDao().getActiveFilesOnce().size)

        // Activate Device Admin in Robolectric shadow
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        Shadows.shadowOf(dpm).setActiveAdmin(engineNoAdmin.adminComponent)

        // Case B: Device Admin ACTIVE -> dispatches wipeData(0) cleanly
        var wipeFlagsObserved: Int? = null
        val engineWithAdmin = ProtectionEngine(
            context = context,
            cryptoEngine = cryptoEngine,
            preferences = preferences,
            vaultFileDao = db.vaultFileDao(),
            auditEngine = auditEngine,
            deviceWipeInvoker = { flags -> wipeFlagsObserved = flags }
        )
        assertTrue(engineWithAdmin.isDeviceAdminActive())

        val dispatched = engineWithAdmin.executeUsbConnectWipe(
            target = UsbWipeTarget.FULL_DEVICE_RESET,
            reason = "USB host attached with admin active",
            riskEngine = riskEngine
        )
        assertTrue(dispatched is UsbWipeExecutionResult.DeviceResetDispatched)
        assertEquals(0, wipeFlagsObserved)

        // Case C: Device Admin ACTIVE but OEM / Android policy throws SecurityException ->
        // falls back IMMEDIATELY to zero-trace App Vault wipe!
        vaultRepo.createEncryptedNote("Case C", "OEM blocked wipeData fallback").getOrThrow()
        val engineOemBlocked = ProtectionEngine(
            context = context,
            cryptoEngine = cryptoEngine,
            preferences = preferences,
            vaultFileDao = db.vaultFileDao(),
            auditEngine = auditEngine,
            deviceWipeInvoker = { throw SecurityException("OEM/MDM policy denied wipeData") }
        )
        val fallbackOemBlocked = engineOemBlocked.executeUsbConnectWipe(
            target = UsbWipeTarget.FULL_DEVICE_RESET,
            reason = "USB host attached on OEM-restricted ROM",
            riskEngine = riskEngine
        )
        assertTrue(fallbackOemBlocked is UsbWipeExecutionResult.VaultWiped)
        assertTrue((fallbackOemBlocked as UsbWipeExecutionResult.VaultWiped).fallbackFromDeviceReset)
        assertEquals(0, db.vaultFileDao().getActiveFilesOnce().size)
        assertEquals(0, db.auditEventDao().observeRecentEvents(50).first().size)
    }

    @Test
    fun isolatedDryRunSimulationNeverModifiesVaultOrFallbackQueue() = runBlocking {
        val protectionEngine = ProtectionEngine(context, cryptoEngine, preferences, db.vaultFileDao(), auditEngine)
        val coordinator = MonitoringCoordinator(
            context = context,
            preferences = preferences,
            riskEngine = riskEngine,
            policyEngine = policyEngine,
            protectionEngine = protectionEngine,
            auditEngine = auditEngine
        )

        val created = vaultRepo.createEncryptedNote("DryRun Safe", "Untouched by simulation").getOrThrow()
        preferences.updatePolicy {
            it.copy(
                isVaultLocked = true,
                usbConnectWipeEnabled = true,
                usbWipeTarget = UsbWipeTarget.APP_VAULT_ONLY,
                usbWipeGraceDelaySeconds = 0
            )
        }

        val sim = coordinator.runIsolatedSimulation(
            scenarioName = "USB-Connect Wipe Dry-Run",
            signals = listOf(SignalEvent(SignalType.USB_DATA_CONNECTED, detail = "SIM_USB", isSimulated = true))
        )

        assertFalse(sim.realVaultModified)
        assertTrue(sim.policyDecision.summary.contains("USB-WIPE DRY-RUN"))
        assertNull(preferences.peekFallbackUsbWipe())
        assertEquals(1, db.vaultFileDao().getActiveFilesOnce().size)
        assertEquals("Untouched by simulation", String(vaultRepo.decryptToBytes(created.entity), Charsets.UTF_8))

        // Verify fallback queue clears cleanly when disarmed
        preferences.enqueueFallbackUsbWipe(
            PendingFallbackUsbWipe(
                eventCode = "USB_DATA_CONNECTED",
                detail = "Queued during sleep",
                triggerTimestampMillis = 1000L,
                deadlineMillis = 11_000L,
                target = UsbWipeTarget.APP_VAULT_ONLY,
                queuedDuringDirectBootOrBlocked = true
            )
        )
        assertNotNull(preferences.peekFallbackUsbWipe())
        coordinator.disarmUsbConnectWipe()
        assertNull(preferences.peekFallbackUsbWipe())
        assertFalse(preferences.getPolicySnapshot().usbConnectWipeEnabled)
    }
}
