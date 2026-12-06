package io.github.c2k27.dms.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.c2k27.dms.DmsApplication
import io.github.c2k27.dms.core.audit.AuditRecord
import io.github.c2k27.dms.core.crypto.BiometricAuthHelper
import io.github.c2k27.dms.core.crypto.BiometricStatus
import io.github.c2k27.dms.core.crypto.KeyBackingType
import io.github.c2k27.dms.core.monitor.DmsMonitoringService
import io.github.c2k27.dms.core.monitor.MonitoringCoordinator
import io.github.c2k27.dms.core.monitor.SecurityCheckItem
import io.github.c2k27.dms.core.monitor.SimulationResult
import io.github.c2k27.dms.core.policy.PolicyAction
import io.github.c2k27.dms.core.protection.DeviceWipeResult
import io.github.c2k27.dms.core.recovery.BackupVerificationReport
import io.github.c2k27.dms.core.recovery.GeneratedRecoveryKey
import io.github.c2k27.dms.core.recovery.RestoreTestReport
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.BackupReminderSchedule
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.core.storage.ProtectiveResponse
import io.github.c2k27.dms.core.storage.RiskLevel
import io.github.c2k27.dms.core.storage.VaultItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class DmsUiState(
    val policy: DmsPolicyConfig = DmsPolicyConfig(),
    val vaultItems: List<VaultItem> = emptyList(),
    val vaultFileCount: Int = 0,
    val auditRecords: List<AuditRecord> = emptyList(),
    val securityChecks: List<SecurityCheckItem> = emptyList(),
    val nowMillis: Long = System.currentTimeMillis(),
    val sessionActive: Boolean = false,
    val sessionId: String? = null,
    val keyBackingType: KeyBackingType = KeyBackingType.TEE,
    val biometricStatus: BiometricStatus = BiometricStatus.UNAVAILABLE,
    val isDeviceAdminActive: Boolean = false,
    val isDeviceOwner: Boolean = false,
    val isAirplaneModeActiveNow: Boolean = false,
    val isAdbEnabledNow: Boolean = false,
    val generatedRecoveryKey: GeneratedRecoveryKey? = null,
    val lastVerificationReport: BackupVerificationReport? = null,
    val lastRestoreTestReport: RestoreTestReport? = null,
    val simulationResults: List<SimulationResult> = emptyList(),
    val statusBannerMessage: String? = null,
    val pendingPreviewUri: Pair<Uri, String>? = null,
    val isBusy: Boolean = false
) {
    val inactivityLockRemainingMs: Long
        get() {
            if (!policy.inactivityLockEnabled || policy.isVaultLocked) return 0L
            val anchor = maxOf(policy.lastAuthTimestamp, policy.lastActivityTimestamp)
            val deadline = anchor + (policy.inactivityLockMinutes.coerceAtLeast(1L) * 60_000L)
            return (deadline - nowMillis).coerceAtLeast(0L)
        }

    val inactivityEraseRemainingMs: Long
        get() {
            if (!policy.inactivityEraseEnabled) return 0L
            val deadline = policy.lastAuthTimestamp + (policy.inactivityEraseMinutes.coerceAtLeast(5L) * 60_000L)
            return (deadline - nowMillis).coerceAtLeast(0L)
        }

    val airplaneElapsedMs: Long
        get() {
            if (!isAirplaneModeActiveNow || policy.airplaneStartedAtMillis <= 0L) return 0L
            return (nowMillis - policy.airplaneStartedAtMillis).coerceAtLeast(0L)
        }
}

class DmsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DmsApplication

    private val nowTicker = MutableStateFlow(System.currentTimeMillis())
    private val securityChecksFlow = MutableStateFlow<List<SecurityCheckItem>>(emptyList())
    private val recoveryKeyFlow = MutableStateFlow<GeneratedRecoveryKey?>(null)
    private val verificationReportFlow = MutableStateFlow<BackupVerificationReport?>(null)
    private val restoreTestReportFlow = MutableStateFlow<RestoreTestReport?>(null)
    private val simulationResultsFlow = MutableStateFlow<List<SimulationResult>>(emptyList())
    private val statusMessageFlow = MutableStateFlow<String?>(null)
    private val previewUriFlow = MutableStateFlow<Pair<Uri, String>?>(null)
    private val busyFlow = MutableStateFlow(false)

    private val auxiliaryFlow = combine(
        securityChecksFlow,
        recoveryKeyFlow,
        verificationReportFlow,
        restoreTestReportFlow,
        simulationResultsFlow
    ) { checks, key, ver, restore, sims ->
        AuxSnapshot(checks, key, ver, restore, sims)
    }

    private val transientFlow = combine(
        nowTicker,
        statusMessageFlow,
        previewUriFlow,
        busyFlow
    ) { now, msg, preview, busy ->
        TransientSnapshot(now, msg, preview, busy)
    }

    val uiState: StateFlow<DmsUiState> = combine(
        app.preferences.policyFlow,
        app.vaultRepository.activeEntities,
        app.auditEngine.observeRecentRecords(80),
        auxiliaryFlow,
        transientFlow
    ) { policy, entities, audits, aux, tr ->
        val unlocked = app.cryptoEngine.isSessionActive() && !policy.isVaultLocked
        val decryptedItems = if (unlocked) {
            entities.map { app.vaultRepository.decryptMetadata(it) }
        } else {
            emptyList()
        }
        DmsUiState(
            policy = policy,
            vaultItems = decryptedItems,
            vaultFileCount = entities.size,
            auditRecords = audits,
            securityChecks = aux.checks,
            nowMillis = tr.now,
            sessionActive = unlocked,
            sessionId = app.cryptoEngine.currentSessionId(),
            keyBackingType = app.cryptoEngine.getKeyBackingType(),
            biometricStatus = BiometricAuthHelper.checkStatus(app),
            isDeviceAdminActive = app.protectionEngine.isDeviceAdminActive(),
            isDeviceOwner = app.protectionEngine.isDeviceOwner(),
            isAirplaneModeActiveNow = MonitoringCoordinator.isAirplaneModeEnabled(app),
            isAdbEnabledNow = MonitoringCoordinator.isAdbEnabled(app),
            generatedRecoveryKey = aux.recoveryKey,
            lastVerificationReport = aux.verificationReport,
            lastRestoreTestReport = aux.restoreTestReport,
            simulationResults = aux.simulations,
            statusBannerMessage = tr.statusMessage,
            pendingPreviewUri = tr.previewUri,
            isBusy = tr.isBusy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DmsUiState()
    )

    init {
        refreshSecurityAssessment()
        startLiveClockAndWatchdog()
    }

    private fun startLiveClockAndWatchdog() {
        viewModelScope.launch {
            var tickCount = 0
            while (isActive) {
                nowTicker.value = System.currentTimeMillis()
                if (tickCount % 15 == 0) {
                    app.monitoringCoordinator.evaluateTimersOffline(nowTicker.value)
                }
                tickCount++
                delay(1_000L)
            }
        }
    }

    fun consumeStatusMessage() {
        statusMessageFlow.value = null
    }

    fun consumePreviewUri() {
        previewUriFlow.value = null
    }

    fun refreshSecurityAssessment() {
        viewModelScope.launch {
            securityChecksFlow.value = app.securityAssessor.runAssessment()
        }
    }

    fun recordUserActivity() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            app.preferences.updatePolicy { it.copy(lastActivityTimestamp = now) }
        }
    }

    // --- Authentication & Session Management ---

    fun configurePin(newPin: String) {
        if (newPin.length < 4) {
            statusMessageFlow.value = "PIN must be at least 4 digits."
            return
        }
        viewModelScope.launch {
            busyFlow.value = true
            val credential = app.cryptoEngine.hashPin(newPin)
            val now = System.currentTimeMillis()
            app.cryptoEngine.startAuthenticatedSession()
            app.preferences.updatePolicy { cfg ->
                cfg.copy(
                    pinConfigured = true,
                    pinSaltBase64 = credential.saltBase64,
                    pinHashBase64 = credential.hashBase64,
                    isVaultLocked = false,
                    requireFreshAuth = false,
                    failedAuthCount = 0,
                    lastAuthTimestamp = now,
                    lastActivityTimestamp = now,
                    lastAttentionReason = ""
                )
            }
            app.auditEngine.recordEvent(
                eventCode = "AUTH_PIN_SET",
                riskLevel = RiskLevel.LOW,
                actionTaken = "SESSION_OPENED",
                detail = "PBKDF2_CREDENTIAL_UPDATED"
            )
            busyFlow.value = false
            statusMessageFlow.value = "DMS PIN configured. Vault unlocked."
        }
    }

    fun unlockWithPin(pin: String) {
        viewModelScope.launch {
            busyFlow.value = true
            val cfg = app.preferences.getPolicySnapshot()
            val ok = cfg.pinConfigured && app.cryptoEngine.verifyPin(pin, cfg.pinSaltBase64, cfg.pinHashBase64)
            if (ok) {
                onAuthenticationSucceeded("PIN")
            } else {
                val nextFails = cfg.failedAuthCount + 1
                app.preferences.updatePolicy { it.copy(failedAuthCount = nextFails) }
                app.monitoringCoordinator.handleLiveSignal(
                    SignalEvent(
                        type = SignalType.AUTH_FAILURE,
                        detail = "AUTH_PIN_REJECTED · COUNT=$nextFails"
                    )
                )
                statusMessageFlow.value = "Invalid PIN (attempt #$nextFails logged)."
            }
            busyFlow.value = false
        }
    }

    fun onBiometricAuthSucceeded() {
        viewModelScope.launch {
            onAuthenticationSucceeded("BIOMETRIC")
        }
    }

    fun onBiometricAuthFailed(reason: String) {
        viewModelScope.launch {
            val cfg = app.preferences.getPolicySnapshot()
            val nextFails = cfg.failedAuthCount + 1
            app.preferences.updatePolicy { it.copy(failedAuthCount = nextFails) }
            app.monitoringCoordinator.handleLiveSignal(
                SignalEvent(
                    type = SignalType.AUTH_FAILURE,
                    detail = "AUTH_BIOMETRIC_REJECTED · COUNT=$nextFails"
                )
            )
            statusMessageFlow.value = reason
        }
    }

    private suspend fun onAuthenticationSucceeded(method: String) {
        val now = System.currentTimeMillis()
        app.cryptoEngine.startAuthenticatedSession()
        app.preferences.updatePolicy { cfg ->
            cfg.copy(
                isVaultLocked = false,
                requireFreshAuth = false,
                failedAuthCount = 0,
                lastAuthTimestamp = now,
                lastActivityTimestamp = now,
                currentRiskLevel = RiskLevel.LOW,
                lastAttentionReason = ""
            )
        }
        app.auditEngine.recordEvent(
            eventCode = "AUTH_UNLOCK",
            riskLevel = RiskLevel.LOW,
            actionTaken = "SESSION_ESTABLISHED",
            detail = "METHOD=$method"
        )
        statusMessageFlow.value = "Vault unlocked ($method)."
    }

    fun lockVaultNow(reason: String = "MANUAL_LOCK") {
        viewModelScope.launch {
            app.protectionEngine.executeLevel1Protection(
                actions = setOf(
                    PolicyAction.LOCK_VAULT,
                    PolicyAction.INVALIDATE_SESSIONS,
                    PolicyAction.REQUIRE_FRESH_AUTH,
                    PolicyAction.CLEAR_CLIPBOARD_AND_TEMP,
                    PolicyAction.LOG_AUDIT_EVENT
                ),
                reason = reason,
                riskLevel = RiskLevel.LOW,
                eventCode = "VAULT_LOCKED"
            )
            statusMessageFlow.value = "Vault locked & session keys zeroed."
        }
    }

    fun clearAttentionState() {
        viewModelScope.launch {
            app.riskEngine.clearWindow()
            app.preferences.updatePolicy { it.copy(currentRiskLevel = RiskLevel.LOW, lastAttentionReason = "") }
            statusMessageFlow.value = "Security attention state acknowledged."
        }
    }

    // --- Emergency Panic Actions ---

    fun triggerPanicTapLevel1() {
        viewModelScope.launch {
            val cfg = app.preferences.getPolicySnapshot()
            val actions = linkedSetOf(
                PolicyAction.INVALIDATE_SESSIONS,
                PolicyAction.REQUIRE_FRESH_AUTH,
                PolicyAction.LOG_AUDIT_EVENT
            )
            if (cfg.panicTapLockVault) actions.add(PolicyAction.LOCK_VAULT)
            if (cfg.panicTapClearClipboard || cfg.panicTapClearTempData) {
                actions.add(PolicyAction.CLEAR_CLIPBOARD_AND_TEMP)
            }
            if (cfg.panicTapHidePreviews) actions.add(PolicyAction.HIDE_SENSITIVE_PREVIEWS)
            if (cfg.panicTapLockDeviceScreen) actions.add(PolicyAction.LOCK_DEVICE_SCREEN)

            val report = app.protectionEngine.executeLevel1Protection(
                actions = actions,
                reason = "PANIC_LEVEL1_TAP",
                riskLevel = RiskLevel.HIGH,
                eventCode = "PANIC_LEVEL1"
            )
            statusMessageFlow.value = "Panic Level 1 executed: ${report.executedActions.joinToString(", ")}"
        }
    }

    fun triggerVaultCryptographicErasure(reason: String) {
        viewModelScope.launch {
            busyFlow.value = true
            app.protectionEngine.executeVaultCryptographicErasure(reason)
            busyFlow.value = false
            statusMessageFlow.value = "Vault keys destroyed & encrypted blobs purged. External copies are unaffected."
        }
    }

    fun triggerAuthorizedDeviceWipe(confirmationToken: String) {
        viewModelScope.launch {
            when (val res = app.protectionEngine.executeAuthorizedDeviceWipe(confirmationToken)) {
                is DeviceWipeResult.Dispatched -> {
                    statusMessageFlow.value = "Factory reset dispatched via DevicePolicyManager."
                }
                is DeviceWipeResult.NotAuthorized -> {
                    statusMessageFlow.value = res.reason
                }
                is DeviceWipeResult.Failed -> {
                    statusMessageFlow.value = res.error
                }
            }
        }
    }

    // --- Vault File Operations ---

    fun importFileIntoVault(uri: Uri) {
        viewModelScope.launch {
            busyFlow.value = true
            val result = app.vaultRepository.importFileFromUri(uri)
            busyFlow.value = false
            result.fold(
                onSuccess = { item ->
                    recordUserActivity()
                    statusMessageFlow.value = "Metadata scrubbed (${item.sanitizationCode}) & sealed: ${item.entity.opaqueAlias}"
                },
                onFailure = { err ->
                    statusMessageFlow.value = "Import failed: ${err.message}"
                }
            )
        }
    }

    fun openTemporaryDecryptedPreview(item: VaultItem) {
        viewModelScope.launch {
            busyFlow.value = true
            val result = app.vaultRepository.decryptToTempPreviewUri(item)
            busyFlow.value = false
            result.fold(
                onSuccess = { uri ->
                    recordUserActivity()
                    previewUriFlow.value = uri to item.mimeType
                },
                onFailure = { err ->
                    statusMessageFlow.value = "Decryption failed: ${err.message}"
                }
            )
        }
    }

    fun exportDecryptedCopy(item: VaultItem, destinationUri: Uri) {
        viewModelScope.launch {
            busyFlow.value = true
            val result = app.vaultRepository.exportDecryptedCopyToUri(item, destinationUri)
            busyFlow.value = false
            result.fold(
                onSuccess = { statusMessageFlow.value = "Decrypted copy exported via SAF." },
                onFailure = { err -> statusMessageFlow.value = "Export failed: ${err.message}" }
            )
        }
    }

    fun eraseSingleVaultFile(item: VaultItem) {
        viewModelScope.launch {
            busyFlow.value = true
            val result = app.vaultRepository.eraseFileCryptographically(item.entity)
            busyFlow.value = false
            result.fold(
                onSuccess = { statusMessageFlow.value = "Cryptographically erased: ${item.entity.opaqueAlias}" },
                onFailure = { err -> statusMessageFlow.value = "File erasure failed: ${err.message}" }
            )
        }
    }

    // --- Policy & Rule Configuration ---

    fun updatePolicy(transform: (DmsPolicyConfig) -> DmsPolicyConfig) {
        viewModelScope.launch {
            app.preferences.updatePolicy(transform)
            val updated = app.preferences.getPolicySnapshot()
            if (updated.monitoringServiceEnabled) {
                DmsMonitoringService.start(app)
            } else {
                DmsMonitoringService.stop(app)
            }
        }
    }

    fun toggleAirplaneResponse(response: ProtectiveResponse) {
        updatePolicy { cfg ->
            val next = cfg.airplaneResponses.toMutableSet()
            if (next.contains(response)) next.remove(response) else next.add(response)
            cfg.copy(airplaneResponses = next)
        }
    }

    fun resetInactivityClockNow() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            app.preferences.updatePolicy { it.copy(lastAuthTimestamp = now, lastActivityTimestamp = now) }
            app.auditEngine.recordEvent(
                eventCode = "TIMER_CHECKIN",
                riskLevel = RiskLevel.LOW,
                actionTaken = "CLOCK_RESET",
                detail = "User check-in refreshed inactivity lock and expiration countdown anchors."
            )
            statusMessageFlow.value = "Inactivity countdown anchor refreshed."
        }
    }

    // --- Backup & Recovery ---

    fun generateNewRecoveryKey() {
        viewModelScope.launch {
            val key = app.recoveryEngine.generateRecoveryKey()
            recoveryKeyFlow.value = key
            app.preferences.updatePolicy { it.copy(recoveryKeyFingerprint = key.fingerprint) }
            app.auditEngine.recordEvent(
                eventCode = "RECOVERY_KEY_GEN",
                riskLevel = RiskLevel.LOW,
                actionTaken = "24WORD_KEY_CREATED",
                detail = "Generated offline 24-word recovery key (${key.fingerprint}). Store offline."
            )
            statusMessageFlow.value = "24-word recovery key generated. Record offline now."
        }
    }

    fun exportBackupContainer(destinationUri: Uri, recoveryPassword: String) {
        viewModelScope.launch {
            busyFlow.value = true
            val result = app.recoveryEngine.exportEncryptedContainerToUri(destinationUri, recoveryPassword)
            busyFlow.value = false
            result.fold(
                onSuccess = { report ->
                    statusMessageFlow.value = "Exported ${report.fileCount} file(s) to .dmsvault (SHA-256 ${report.containerSha256.take(12)}…)"
                },
                onFailure = { err ->
                    statusMessageFlow.value = "Backup export failed: ${err.message}"
                }
            )
        }
    }

    fun verifyBackupContainer(uri: Uri) {
        viewModelScope.launch {
            busyFlow.value = true
            val report = app.recoveryEngine.verifyBackupIntegrityFromUri(uri)
            verificationReportFlow.value = report
            busyFlow.value = false
            statusMessageFlow.value = report.message
        }
    }

    fun runNonDestructiveRestoreTest(uri: Uri, recoveryPassword: String) {
        viewModelScope.launch {
            busyFlow.value = true
            val report = app.recoveryEngine.runNonDestructiveRestoreTestFromUri(uri, recoveryPassword)
            restoreTestReportFlow.value = report
            busyFlow.value = false
            statusMessageFlow.value = report.message
        }
    }

    fun restoreBackupIntoLiveVault(uri: Uri, recoveryPassword: String) {
        viewModelScope.launch {
            busyFlow.value = true
            val report = app.recoveryEngine.restoreContainerIntoLiveVault(uri, recoveryPassword)
            restoreTestReportFlow.value = report
            busyFlow.value = false
            statusMessageFlow.value = report.message
        }
    }

    fun setBackupSchedule(schedule: BackupReminderSchedule, customDays: Long? = null) {
        updatePolicy { cfg ->
            cfg.copy(
                backupReminderSchedule = schedule,
                customBackupReminderDays = customDays ?: cfg.customBackupReminderDays
            )
        }
    }

    // --- Isolated Simulation & Testing Mode ---

    fun runSimulationScenario(scenarioName: String, signals: List<SignalEvent>) {
        viewModelScope.launch {
            val result = app.monitoringCoordinator.runIsolatedSimulation(
                scenarioName = scenarioName,
                signals = signals.map { it.copy(isSimulated = true) }
            )
            simulationResultsFlow.value = (listOf(result) + simulationResultsFlow.value).take(20)
            statusMessageFlow.value = "Simulation complete [$scenarioName]: ${result.riskEvaluation.level.code} (${result.riskEvaluation.score}/100)"
        }
    }

    fun clearSimulationHistory() {
        viewModelScope.launch {
            simulationResultsFlow.value = emptyList()
            app.auditEngine.clearSimulatedRecords()
            statusMessageFlow.value = "Simulated test logs cleared."
        }
    }

    private data class AuxSnapshot(
        val checks: List<SecurityCheckItem>,
        val recoveryKey: GeneratedRecoveryKey?,
        val verificationReport: BackupVerificationReport?,
        val restoreTestReport: RestoreTestReport?,
        val simulations: List<SimulationResult>
    )

    private data class TransientSnapshot(
        val now: Long,
        val statusMessage: String?,
        val previewUri: Pair<Uri, String>?,
        val isBusy: Boolean
    )
}
