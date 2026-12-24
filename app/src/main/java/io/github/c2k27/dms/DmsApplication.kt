package io.github.c2k27.dms

import android.app.Application
import android.content.Context
import android.os.UserManager
import io.github.c2k27.dms.core.audit.AuditEngine
import io.github.c2k27.dms.core.crypto.KeyStoreManager
import io.github.c2k27.dms.core.crypto.VaultCryptoEngine
import io.github.c2k27.dms.core.monitor.DeviceSecurityAssessor
import io.github.c2k27.dms.core.monitor.MonitoringCoordinator
import io.github.c2k27.dms.core.monitor.SecurityMonitorWorker
import io.github.c2k27.dms.core.policy.PolicyEngine
import io.github.c2k27.dms.core.protection.ProtectionEngine
import io.github.c2k27.dms.core.recovery.RecoveryEngine
import io.github.c2k27.dms.core.risk.RiskAssessmentEngine
import io.github.c2k27.dms.core.storage.DmsDatabase
import io.github.c2k27.dms.core.storage.DmsPreferencesRepository
import io.github.c2k27.dms.core.storage.VaultRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Direct Boot-safe Application container wiring all 7 decoupled engines via lazy constructor
 * injection so LOCKED_BOOT_COMPLETED broadcasts never touch credential-encrypted storage
 * before the user unlocks the device.
 */
class DmsApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val keyStoreManager: KeyStoreManager by lazy { KeyStoreManager() }
    val cryptoEngine: VaultCryptoEngine by lazy { VaultCryptoEngine(keyStoreManager) }
    val database: DmsDatabase by lazy { DmsDatabase.getInstance(this) }
    val preferences: DmsPreferencesRepository by lazy { DmsPreferencesRepository(this) }
    val auditEngine: AuditEngine by lazy { AuditEngine(database.auditEventDao(), cryptoEngine) }
    val riskEngine: RiskAssessmentEngine by lazy { RiskAssessmentEngine() }
    val policyEngine: PolicyEngine by lazy { PolicyEngine() }
    val protectionEngine: ProtectionEngine by lazy {
        ProtectionEngine(
            context = this,
            cryptoEngine = cryptoEngine,
            preferences = preferences,
            vaultFileDao = database.vaultFileDao(),
            auditEngine = auditEngine
        )
    }
    val vaultRepository: VaultRepository by lazy {
        VaultRepository(
            context = this,
            vaultFileDao = database.vaultFileDao(),
            cryptoEngine = cryptoEngine,
            auditEngine = auditEngine
        )
    }
    val recoveryEngine: RecoveryEngine by lazy {
        RecoveryEngine(
            context = this,
            vaultRepository = vaultRepository,
            preferences = preferences,
            auditEngine = auditEngine
        )
    }
    val securityAssessor: DeviceSecurityAssessor by lazy {
        DeviceSecurityAssessor(
            context = this,
            cryptoEngine = cryptoEngine,
            protectionEngine = protectionEngine
        )
    }
    val monitoringCoordinator: MonitoringCoordinator by lazy {
        MonitoringCoordinator(
            context = this,
            preferences = preferences,
            riskEngine = riskEngine,
            policyEngine = policyEngine,
            protectionEngine = protectionEngine,
            auditEngine = auditEngine,
            isVaultSessionActiveProvider = { cryptoEngine.isSessionActive() }
        )
    }

    override fun onCreate() {
        super.onCreate()
        val userManager = getSystemService(Context.USER_SERVICE) as? UserManager
        val isUnlocked = userManager?.isUserUnlocked ?: true
        if (!isUnlocked) {
            // Direct Boot mode: defer Room/DataStore/WorkManager init until device is unlocked
            return
        }

        protectionEngine.ensureNotificationChannels()
        SecurityMonitorWorker.schedulePeriodic(this)

        appScope.launch {
            val cfg = preferences.getPolicySnapshot()
            preferences.syncDirectBootUsbWipeConfig(cfg)
            keyStoreManager.setActiveMasterKeyEpoch(cfg.masterKeyEpoch)
            cryptoEngine.ensureMasterKey()
            if (cfg.masterKeyFingerprint.isBlank()) {
                val fp = cryptoEngine.generateKeyFingerprint()
                preferences.updatePolicy { it.copy(masterKeyFingerprint = fp) }
            }
            monitoringCoordinator.evaluateTimersOffline()
        }
    }
}
