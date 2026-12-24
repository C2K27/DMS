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
import io.github.c2k27.dms.core.monitor.ConnectedHardwareDevice
import io.github.c2k27.dms.core.monitor.DmsMonitoringService
import io.github.c2k27.dms.core.monitor.MonitoringCoordinator
import io.github.c2k27.dms.core.monitor.SecurityCheckItem
import io.github.c2k27.dms.core.monitor.SimulationResult
import io.github.c2k27.dms.core.monitor.UsbHidGuard
import io.github.c2k27.dms.core.monitor.UsbHidThreatClass
import io.github.c2k27.dms.core.policy.PolicyAction
import io.github.c2k27.dms.core.protection.DeviceWipeResult
import io.github.c2k27.dms.core.recovery.BackupVerificationReport
import io.github.c2k27.dms.core.recovery.GeneratedRecoveryKey
import io.github.c2k27.dms.core.recovery.RestoreTestReport
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.BackupReminderSchedule
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.core.storage.DuressActionMode
import io.github.c2k27.dms.core.storage.PinLockoutPolicy
import io.github.c2k27.dms.core.storage.ProtectiveResponse
import io.github.c2k27.dms.core.storage.RiskLevel
import io.github.c2k27.dms.core.storage.VaultCategoryFilter
import io.github.c2k27.dms.core.storage.VaultItem
import io.github.c2k27.dms.ui.screens.ActiveVaultViewer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Arrays
import java.util.concurrent.atomic.AtomicBoolean

sealed class PendingShareItem {
    data class SharedUri(val uri: Uri, val mimeType: String) : PendingShareItem()
    data class SharedText(val title: String, val body: String) : PendingShareItem()
}

data class DmsUiState(
    val policy: DmsPolicyConfig = DmsPolicyConfig(),
    val vaultItems: List<VaultItem> = emptyList(),
    val vaultFileCount: Int = 0,
    val auditRecords: List<AuditRecord> = emptyList(),
    val securityChecks: List<SecurityCheckItem> = emptyList(),
    val nowMillis: Long = System.currentTimeMillis(),
    val sessionActive: Boolean = false,
    val isDecoySession: Boolean = false,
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
    val activeViewer: ActiveVaultViewer = ActiveVaultViewer.Closed,
    val vaultSearchQuery: String = "",
    val vaultCategoryFilter: VaultCategoryFilter = VaultCategoryFilter.ALL,
    val vaultFolderFilter: String? = null,
    val pendingSharedItems: List<PendingShareItem> = emptyList(),
    val connectedHardwareDevices: List<ConnectedHardwareDevice> = emptyList(),
    val isDuressGestureDryRunActive: Boolean = false,
    val stealthOpenVaultNonce: Long = 0L,
    val isBusy: Boolean = false
) {
    val availableVaultFolders: List<String>
        get() = vaultItems.map { it.folder }.filter { it.isNotBlank() }.distinct().sorted()
    val pinLockoutRemainingMs: Long
        get() = PinLockoutPolicy.remainingLockoutMs(policy.pinLockoutUntilMillis, nowMillis)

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
    private val decoySessionFlow = MutableStateFlow(false)
    private val activeViewerFlow = MutableStateFlow<ActiveVaultViewer>(ActiveVaultViewer.Closed)
    private val vaultSearchQueryFlow = MutableStateFlow("")
    private val vaultCategoryFilterFlow = MutableStateFlow(VaultCategoryFilter.ALL)
    private val vaultFolderFilterFlow = MutableStateFlow<String?>(null)
    private val pendingSharedItemsFlow = MutableStateFlow<List<PendingShareItem>>(emptyList())
    private val connectedHardwareFlow = MutableStateFlow<List<ConnectedHardwareDevice>>(emptyList())
    private val duressDryRunActiveFlow = MutableStateFlow(false)
    private val stealthOpenVaultNonceFlow = MutableStateFlow(0L)
    private val stealthWipeInProgress = AtomicBoolean(false)

    private val auxiliaryFlow = combine(
        securityChecksFlow,
        recoveryKeyFlow,
        verificationReportFlow,
        restoreTestReportFlow,
        simulationResultsFlow
    ) { checks, key, ver, restore, sims ->
        AuxSnapshot(checks, key, ver, restore, sims)
    }

    private val vaultUiFlow = combine(
        decoySessionFlow,
        activeViewerFlow,
        vaultSearchQueryFlow,
        combine(vaultCategoryFilterFlow, vaultFolderFilterFlow) { cat, folder -> cat to folder },
        pendingSharedItemsFlow
    ) { decoy, viewer, query, (category, folder), pendingShares ->
        VaultUiSnapshot(decoy, viewer, query, category, folder, pendingShares)
    }

    private val hardwareAndDuressFlow = combine(
        connectedHardwareFlow,
        duressDryRunActiveFlow,
        stealthOpenVaultNonceFlow
    ) { hw, dryRun, stealthNonce ->
        Triple(hw, dryRun, stealthNonce)
    }

    private val transientFlow = combine(
        nowTicker,
        statusMessageFlow,
        previewUriFlow,
        busyFlow,
        combine(vaultUiFlow, hardwareAndDuressFlow) { v, hd -> v to hd }
    ) { now, msg, preview, busy, (vaultUi, hd) ->
        TransientSnapshot(now, msg, preview, busy, vaultUi, hd.first, hd.second, hd.third)
    }

    val uiState: StateFlow<DmsUiState> = combine(
        app.preferences.policyFlow,
        app.vaultRepository.activeEntities,
        app.auditEngine.observeRecentRecords(80),
        auxiliaryFlow,
        transientFlow
    ) { policy, entities, audits, aux, tr ->
        val isDecoy = tr.vaultUi.isDecoySession
        val realUnlocked = app.cryptoEngine.isSessionActive() && !policy.isVaultLocked
        val effectiveUnlocked = isDecoy || realUnlocked
        val decryptedItems = if (realUnlocked && !isDecoy) {
            entities.map { app.vaultRepository.decryptMetadata(it) }
        } else {
            emptyList()
        }
        DmsUiState(
            policy = policy,
            vaultItems = decryptedItems,
            vaultFileCount = if (isDecoy) 0 else entities.size,
            auditRecords = audits,
            securityChecks = aux.checks,
            nowMillis = tr.now,
            sessionActive = effectiveUnlocked,
            isDecoySession = isDecoy,
            sessionId = if (isDecoy) "DECOY" else app.cryptoEngine.currentSessionId(),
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
            activeViewer = tr.vaultUi.activeViewer,
            vaultSearchQuery = tr.vaultUi.searchQuery,
            vaultCategoryFilter = tr.vaultUi.categoryFilter,
            vaultFolderFilter = tr.vaultUi.folderFilter,
            pendingSharedItems = tr.vaultUi.pendingSharedItems,
            connectedHardwareDevices = tr.connectedHardware,
            isDuressGestureDryRunActive = tr.isDuressGestureDryRunActive,
            stealthOpenVaultNonce = tr.stealthOpenVaultNonce,
            isBusy = tr.isBusy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DmsUiState()
    )

    init {
        refreshSecurityAssessment()
        refreshConnectedHardware()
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

    fun dismissQuickSetupGuide() {
        viewModelScope.launch {
            app.preferences.updatePolicy { it.copy(quickSetupDismissed = true) }
        }
    }

    fun setDuressGestureDryRunActive(active: Boolean) {
        duressDryRunActiveFlow.value = active
    }

    fun setDuressLogoTapGestureEnabled(enabled: Boolean) {
        viewModelScope.launch {
            app.preferences.updatePolicy { it.copy(duressLogoTapGestureEnabled = enabled) }
            app.auditEngine.recordEvent(
                eventCode = "DURESS_GESTURE_CONFIG",
                riskLevel = RiskLevel.LOW,
                actionTaken = if (enabled) "LOGO_TAP_ARMED" else "LOGO_TAP_DISARMED",
                detail = "Lock-screen emblem 7-tap stealth wipe ${if (enabled) "enabled" else "disabled"}."
            )
            statusMessageFlow.value = if (enabled) {
                "Stealth 7-tap logo wipe is now armed."
            } else {
                "Stealth 7-tap logo wipe turned off."
            }
        }
    }

    fun setDuressShakeGestureEnabled(enabled: Boolean) {
        viewModelScope.launch {
            app.preferences.updatePolicy { it.copy(duressShakeGestureEnabled = enabled) }
            app.auditEngine.recordEvent(
                eventCode = "DURESS_GESTURE_CONFIG",
                riskLevel = RiskLevel.LOW,
                actionTaken = if (enabled) "SHAKE_ARMED" else "SHAKE_DISARMED",
                detail = "Foreground shake-to-wipe gesture ${if (enabled) "enabled" else "disabled"}."
            )
            statusMessageFlow.value = if (enabled) {
                "Shake-to-wipe gesture is now armed."
            } else {
                "Shake-to-wipe gesture turned off."
            }
        }
    }

    /**
     * Zero-trace stealth duress wipe and clean Dead Man's Switch reset.
     * Clears all keys, files, logs, alerts, and volatile state, preserves the user's primary PIN,
     * and quietly opens an empty vault with zero warnings or snackbars.
     */
    fun triggerStealthDuressWipe() {
        if (!stealthWipeInProgress.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                executeStealthDuressWipeInternal()
            } finally {
                stealthWipeInProgress.set(false)
            }
        }
    }

    private suspend fun executeStealthDuressWipeInternal() {
        closeSecureViewer()
        vaultSearchQueryFlow.value = ""
        vaultCategoryFilterFlow.value = VaultCategoryFilter.ALL
        vaultFolderFilterFlow.value = null
        pendingSharedItemsFlow.value = emptyList()
        statusMessageFlow.value = null
        previewUriFlow.value = null
        verificationReportFlow.value = null
        restoreTestReportFlow.value = null
        recoveryKeyFlow.value = null
        simulationResultsFlow.value = emptyList()
        decoySessionFlow.value = false

        app.protectionEngine.executeStealthDuressWipeAndReset(
            riskEngine = app.riskEngine,
            openCleanEmptySession = true
        )
        stealthOpenVaultNonceFlow.value = stealthOpenVaultNonceFlow.value + 1L
    }

    fun refreshSecurityAssessment() {
        viewModelScope.launch {
            val policy = app.preferences.getPolicySnapshot()
            app.cryptoEngine.setActiveMasterKeyEpoch(policy.masterKeyEpoch)
            securityChecksFlow.value = app.securityAssessor.runAssessment()
            connectedHardwareFlow.value = UsbHidGuard.scanConnectedHardware(app, policy.trustedUsbDeviceIds)
        }
    }

    fun refreshConnectedHardware() {
        viewModelScope.launch {
            val policy = app.preferences.getPolicySnapshot()
            connectedHardwareFlow.value = UsbHidGuard.scanConnectedHardware(app, policy.trustedUsbDeviceIds)
        }
    }

    fun trustUsbDevice(deviceIdKey: String) {
        viewModelScope.launch {
            app.preferences.updatePolicy { cfg ->
                cfg.copy(trustedUsbDeviceIds = cfg.trustedUsbDeviceIds + deviceIdKey)
            }
            refreshConnectedHardware()
            statusMessageFlow.value = "Hardware device allowlisted: $deviceIdKey"
        }
    }

    fun revokeTrustedUsbDevice(deviceIdKey: String) {
        viewModelScope.launch {
            app.preferences.updatePolicy { cfg ->
                cfg.copy(trustedUsbDeviceIds = cfg.trustedUsbDeviceIds - deviceIdKey)
            }
            refreshConnectedHardware()
            statusMessageFlow.value = "Removed from hardware allowlist: $deviceIdKey"
        }
    }

    fun onExternalHardwareKeyboardAttached(deviceIdKey: String, label: String) {
        viewModelScope.launch {
            val policy = app.preferences.getPolicySnapshot()
            connectedHardwareFlow.value = UsbHidGuard.scanConnectedHardware(app, policy.trustedUsbDeviceIds)
            if (!policy.badUsbGuardEnabled || policy.trustedUsbDeviceIds.contains(deviceIdKey)) return@launch

            val matched = connectedHardwareFlow.value.firstOrNull { it.deviceIdKey == deviceIdKey }
            val signalType = if (matched?.threatClass == UsbHidThreatClass.COMPOSITE_AUDIO_HID_SPOOF) {
                SignalType.BADUSB_COMPOSITE_SPOOF
            } else {
                SignalType.BADUSB_UNTRUSTED_HID
            }
            if (policy.badUsbAutoLockEnabled) {
                closeSecureViewer()
                decoySessionFlow.value = false
            }
            app.monitoringCoordinator.handleLiveSignal(
                SignalEvent(
                    type = signalType,
                    detail = "HID $deviceIdKey ($label)"
                )
            )
            statusMessageFlow.value = if (policy.badUsbAutoLockEnabled) {
                "Untrusted hardware keyboard ($deviceIdKey) detected. Vault locked."
            } else {
                "Alert: untrusted hardware keyboard ($deviceIdKey) attached."
            }
        }
    }

    fun onHardwareKeystrokeBurstDetected(deviceIdKey: String) {
        viewModelScope.launch {
            val policy = app.preferences.getPolicySnapshot()
            if (!policy.badUsbGuardEnabled) return@launch
            if (policy.badUsbAutoLockEnabled) {
                closeSecureViewer()
                decoySessionFlow.value = false
            }
            app.monitoringCoordinator.handleLiveSignal(
                SignalEvent(
                    type = SignalType.BADUSB_INJECTION_BURST,
                    detail = "Automated keystroke burst blocked from $deviceIdKey"
                )
            )
            statusMessageFlow.value = "Automated hardware keystroke burst blocked ($deviceIdKey)."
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
            val existing = app.preferences.getPolicySnapshot()
            if (existing.duressPinConfigured &&
                app.cryptoEngine.verifyPin(newPin, existing.duressPinSaltBase64, existing.duressPinHashBase64)
            ) {
                busyFlow.value = false
                statusMessageFlow.value = "Primary PIN cannot match the configured Duress PIN."
                return@launch
            }
            val credential = app.cryptoEngine.hashPin(newPin)
            val now = System.currentTimeMillis()
            decoySessionFlow.value = false
            app.cryptoEngine.startAuthenticatedSession()
            app.preferences.updatePolicy { cfg ->
                cfg.copy(
                    pinConfigured = true,
                    pinSaltBase64 = credential.saltBase64,
                    pinHashBase64 = credential.hashBase64,
                    isVaultLocked = false,
                    requireFreshAuth = false,
                    failedAuthCount = 0,
                    pinLockoutUntilMillis = 0L,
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

    fun configureDuressPin(duressPin: String, mode: DuressActionMode) {
        if (duressPin.length < 6) {
            statusMessageFlow.value = "Duress PIN must be at least 6 digits."
            return
        }
        viewModelScope.launch {
            busyFlow.value = true
            val cfg = app.preferences.getPolicySnapshot()
            if (!cfg.pinConfigured) {
                busyFlow.value = false
                statusMessageFlow.value = "Configure a primary DMS PIN before adding a Duress PIN."
                return@launch
            }
            if (app.cryptoEngine.verifyPin(duressPin, cfg.pinSaltBase64, cfg.pinHashBase64)) {
                busyFlow.value = false
                statusMessageFlow.value = "Duress PIN must differ from the primary DMS PIN."
                return@launch
            }
            val credential = app.cryptoEngine.hashPin(duressPin)
            app.preferences.updatePolicy {
                it.copy(
                    duressPinConfigured = true,
                    duressPinSaltBase64 = credential.saltBase64,
                    duressPinHashBase64 = credential.hashBase64,
                    duressActionMode = mode
                )
            }
            app.auditEngine.recordEvent(
                eventCode = "AUTH_DURESS_SET",
                riskLevel = RiskLevel.LOW,
                actionTaken = "DURESS_POLICY_UPDATED",
                detail = "MODE=${mode.code}"
            )
            busyFlow.value = false
            statusMessageFlow.value = "Duress PIN saved (${mode.label})."
        }
    }

    fun updateDuressActionMode(mode: DuressActionMode) {
        viewModelScope.launch {
            app.preferences.updatePolicy { it.copy(duressActionMode = mode) }
            app.auditEngine.recordEvent(
                eventCode = "AUTH_DURESS_MODE",
                riskLevel = RiskLevel.LOW,
                actionTaken = "DURESS_MODE_CHANGED",
                detail = "MODE=${mode.code}"
            )
            statusMessageFlow.value = "Duress action set to: ${mode.label}."
        }
    }

    fun removeDuressPin() {
        viewModelScope.launch {
            app.preferences.updatePolicy {
                it.copy(
                    duressPinConfigured = false,
                    duressPinSaltBase64 = "",
                    duressPinHashBase64 = "",
                    duressActionMode = DuressActionMode.DECOY_EMPTY_VAULT
                )
            }
            app.auditEngine.recordEvent(
                eventCode = "AUTH_DURESS_REMOVED",
                riskLevel = RiskLevel.LOW,
                actionTaken = "DURESS_CLEARED",
                detail = "DURESS_CREDENTIAL_REMOVED"
            )
            statusMessageFlow.value = "Duress PIN removed."
        }
    }

    fun unlockWithPin(pin: String) {
        viewModelScope.launch {
            busyFlow.value = true
            val now = System.currentTimeMillis()
            val cfg = app.preferences.getPolicySnapshot()
            val remainingLockout = PinLockoutPolicy.remainingLockoutMs(cfg.pinLockoutUntilMillis, now)
            if (remainingLockout > 0L) {
                busyFlow.value = false
                val secs = ((remainingLockout + 999L) / 1000L).coerceAtLeast(1L)
                statusMessageFlow.value = "PIN entry locked for ${secs}s due to repeated failures."
                return@launch
            }

            val primaryOk = cfg.pinConfigured && app.cryptoEngine.verifyPin(pin, cfg.pinSaltBase64, cfg.pinHashBase64)
            if (primaryOk) {
                onAuthenticationSucceeded("PIN")
            } else if (cfg.duressPinConfigured &&
                app.cryptoEngine.verifyPin(pin, cfg.duressPinSaltBase64, cfg.duressPinHashBase64)
            ) {
                // Coercion-safe silent handling: zero snackbars, zero red alerts.
                if (cfg.duressActionMode == DuressActionMode.SILENT_CRYPTOGRAPHIC_ERASE) {
                    if (stealthWipeInProgress.compareAndSet(false, true)) {
                        try {
                            executeStealthDuressWipeInternal()
                        } finally {
                            stealthWipeInProgress.set(false)
                        }
                    }
                } else {
                    closeSecureViewer()
                    app.cryptoEngine.clearSessionKeys()
                    statusMessageFlow.value = null
                    decoySessionFlow.value = true
                }
            } else {
                val nextFails = cfg.failedAuthCount + 1
                val lockoutDuration = PinLockoutPolicy.computeLockoutDurationMs(nextFails)
                val lockoutUntil = if (lockoutDuration > 0L) now + lockoutDuration else 0L
                app.preferences.updatePolicy {
                    it.copy(
                        failedAuthCount = nextFails,
                        pinLockoutUntilMillis = lockoutUntil
                    )
                }
                app.monitoringCoordinator.handleLiveSignal(
                    SignalEvent(
                        type = SignalType.AUTH_FAILURE,
                        detail = "AUTH_PIN_REJECTED · COUNT=$nextFails"
                    )
                )
                statusMessageFlow.value = if (lockoutDuration > 0L) {
                    "Invalid PIN (attempt #$nextFails). Backoff active: ${lockoutDuration / 1000L}s."
                } else {
                    "Invalid PIN (attempt #$nextFails logged)."
                }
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
        decoySessionFlow.value = false
        app.cryptoEngine.startAuthenticatedSession()
        app.preferences.updatePolicy { cfg ->
            cfg.copy(
                isVaultLocked = false,
                requireFreshAuth = false,
                failedAuthCount = 0,
                pinLockoutUntilMillis = 0L,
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
        closeSecureViewer()
        vaultFolderFilterFlow.value = null
        val wasDecoy = decoySessionFlow.value
        decoySessionFlow.value = false
        if (wasDecoy) {
            statusMessageFlow.value = "Vault locked."
            return
        }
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

    fun onAppBackgrounded() {
        closeSecureViewer()
        if (decoySessionFlow.value) {
            decoySessionFlow.value = false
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

    fun setVaultSearchQuery(query: String) {
        vaultSearchQueryFlow.value = query
    }

    fun setVaultCategoryFilter(category: VaultCategoryFilter) {
        vaultCategoryFilterFlow.value = category
    }

    fun setVaultFolderFilter(folder: String?) {
        vaultFolderFilterFlow.value = folder?.takeIf { it.isNotBlank() }
    }

    fun updateVaultItemMetadata(
        item: VaultItem,
        newLabel: String,
        newFolder: String,
        newTags: List<String>
    ) {
        if (decoySessionFlow.value) {
            statusMessageFlow.value = "Session is read-only."
            return
        }
        viewModelScope.launch {
            busyFlow.value = true
            val result = app.vaultRepository.updateItemMetadata(
                existing = item,
                newLabel = newLabel,
                newFolder = newFolder,
                newTags = newTags
            )
            busyFlow.value = false
            result.fold(
                onSuccess = { updated ->
                    recordUserActivity()
                    statusMessageFlow.value = "Encrypted metadata updated: ${updated.displayLabel}"
                },
                onFailure = { err ->
                    statusMessageFlow.value = "Metadata update failed: ${err.message}"
                }
            )
        }
    }

    fun rotateVaultMasterKey() {
        if (decoySessionFlow.value || !app.cryptoEngine.isSessionActive()) {
            statusMessageFlow.value = "Unlock the Vault tab before rotating the Master Key."
            return
        }
        viewModelScope.launch {
            busyFlow.value = true
            val cfg = app.preferences.getPolicySnapshot()
            val result = app.vaultRepository.rotateMasterKey(cfg.masterKeyEpoch)
            result.fold(
                onSuccess = { report ->
                    app.preferences.updatePolicy { policy ->
                        policy.copy(
                            masterKeyEpoch = report.newEpoch,
                            masterKeyFingerprint = report.newFingerprint
                        )
                    }
                    refreshSecurityAssessment()
                    busyFlow.value = false
                    statusMessageFlow.value = "Master key rotated to epoch v${report.newEpoch} (${report.rotatedObjectCount} object(s) re-wrapped with v2 AAD)."
                },
                onFailure = { err ->
                    busyFlow.value = false
                    statusMessageFlow.value = "Master key rotation failed (previous key preserved): ${err.message}"
                }
            )
        }
    }

    fun openNewNoteEditor() {
        if (decoySessionFlow.value) {
            statusMessageFlow.value = "Session is read-only."
            return
        }
        activeViewerFlow.value = ActiveVaultViewer.NoteViewerEditor(
            existingItem = null,
            initialTitle = "",
            initialBody = "",
            startInEditMode = true
        )
    }

    fun closeSecureViewer() {
        val current = activeViewerFlow.value
        when (current) {
            is ActiveVaultViewer.PhotoViewer -> Arrays.fill(current.imageBytes, 0.toByte())
            is ActiveVaultViewer.PdfViewer -> Arrays.fill(current.pdfBytes, 0.toByte())
            else -> Unit
        }
        activeViewerFlow.value = ActiveVaultViewer.Closed
    }

    fun saveEncryptedNote(existingItem: VaultItem?, title: String, body: String) {
        if (decoySessionFlow.value) {
            closeSecureViewer()
            return
        }
        viewModelScope.launch {
            busyFlow.value = true
            val result = if (existingItem == null) {
                app.vaultRepository.createEncryptedNote(title, body)
            } else {
                app.vaultRepository.updateEncryptedNote(existingItem, title, body)
            }
            busyFlow.value = false
            result.fold(
                onSuccess = { item ->
                    recordUserActivity()
                    closeSecureViewer()
                    statusMessageFlow.value = "Encrypted note sealed: ${item.entity.opaqueAlias}"
                },
                onFailure = { err ->
                    statusMessageFlow.value = "Note save failed: ${err.message}"
                }
            )
        }
    }

    /**
     * Zero-leak preview router:
     * - Image, text, and PDF MIME types decrypt strictly in-app inside DMS (zero external handoff).
     * - Other binary formats (video/archives) use temporary FileProvider handoff.
     */
    fun openVaultItem(item: VaultItem) {
        val mime = item.mimeType.lowercase()
        when {
            mime.startsWith("image/") -> {
                viewModelScope.launch {
                    busyFlow.value = true
                    try {
                        val bytes = app.vaultRepository.decryptToBytes(item.entity)
                        recordUserActivity()
                        activeViewerFlow.value = ActiveVaultViewer.PhotoViewer(item = item, imageBytes = bytes)
                    } catch (e: Exception) {
                        statusMessageFlow.value = "In-memory decryption failed: ${e.message}"
                    } finally {
                        busyFlow.value = false
                    }
                }
            }
            mime.startsWith("text/") -> {
                viewModelScope.launch {
                    busyFlow.value = true
                    try {
                        val bytes = app.vaultRepository.decryptToBytes(item.entity)
                        val text = String(bytes, Charsets.UTF_8)
                        Arrays.fill(bytes, 0.toByte())
                        recordUserActivity()
                        activeViewerFlow.value = ActiveVaultViewer.NoteViewerEditor(
                            existingItem = item,
                            initialTitle = item.displayLabel,
                            initialBody = text,
                            startInEditMode = false
                        )
                    } catch (e: Exception) {
                        statusMessageFlow.value = "In-memory note decryption failed: ${e.message}"
                    } finally {
                        busyFlow.value = false
                    }
                }
            }
            mime == "application/pdf" || item.displayLabel.endsWith(".pdf", ignoreCase = true) -> {
                viewModelScope.launch {
                    busyFlow.value = true
                    try {
                        val bytes = app.vaultRepository.decryptToBytes(item.entity)
                        recordUserActivity()
                        activeViewerFlow.value = ActiveVaultViewer.PdfViewer(item = item, pdfBytes = bytes)
                    } catch (e: Exception) {
                        statusMessageFlow.value = "In-app PDF decryption failed: ${e.message}"
                    } finally {
                        busyFlow.value = false
                    }
                }
            }
            else -> openTemporaryDecryptedPreview(item)
        }
    }

    fun preparePrivateCameraCapture(): Pair<File, Uri> =
        app.vaultRepository.createPrivateCameraCaptureTarget()

    fun onPrivateCameraCaptureComplete(tempFile: File, success: Boolean) {
        if (!success) {
            app.vaultRepository.shredTempCaptureFile(tempFile)
            statusMessageFlow.value = "Camera capture cancelled; temp file shredded."
            return
        }
        if (decoySessionFlow.value) {
            app.vaultRepository.shredTempCaptureFile(tempFile)
            statusMessageFlow.value = "Capture unavailable."
            return
        }
        viewModelScope.launch {
            busyFlow.value = true
            val result = app.vaultRepository.importPrivateCameraCapture(tempFile)
            busyFlow.value = false
            result.fold(
                onSuccess = { item ->
                    recordUserActivity()
                    statusMessageFlow.value = "Zero-gallery capture sealed (EXIF scrubbed): ${item.entity.opaqueAlias}"
                },
                onFailure = { err ->
                    statusMessageFlow.value = "Camera vault seal failed: ${err.message}"
                }
            )
        }
    }

    fun enqueueSharedItems(items: List<PendingShareItem>) {
        if (items.isEmpty()) return
        pendingSharedItemsFlow.value = items
        statusMessageFlow.value = "${items.size} shared item(s) queued. Unlock vault to review & encrypt."
    }

    fun discardPendingSharedItems() {
        pendingSharedItemsFlow.value = emptyList()
        statusMessageFlow.value = "Incoming share queue discarded from memory."
    }

    fun importPendingSharedItems() {
        val queue = pendingSharedItemsFlow.value
        if (queue.isEmpty()) return
        if (decoySessionFlow.value) {
            pendingSharedItemsFlow.value = emptyList()
            statusMessageFlow.value = "Import unavailable."
            return
        }
        viewModelScope.launch {
            busyFlow.value = true
            var imported = 0
            var failed = 0
            for (item in queue) {
                val res = when (item) {
                    is PendingShareItem.SharedUri -> app.vaultRepository.importFileFromUri(item.uri)
                    is PendingShareItem.SharedText -> app.vaultRepository.createEncryptedNote(item.title, item.body)
                }
                if (res.isSuccess) imported++ else failed++
            }
            pendingSharedItemsFlow.value = emptyList()
            busyFlow.value = false
            recordUserActivity()
            statusMessageFlow.value = if (failed == 0) {
                "Scrubbed & sealed $imported shared item(s) into vault."
            } else {
                "Sealed $imported shared item(s); $failed failed."
            }
        }
    }

    fun importFileIntoVault(uri: Uri) {
        if (decoySessionFlow.value) {
            statusMessageFlow.value = "Import unavailable."
            return
        }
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

    private data class VaultUiSnapshot(
        val isDecoySession: Boolean,
        val activeViewer: ActiveVaultViewer,
        val searchQuery: String,
        val categoryFilter: VaultCategoryFilter,
        val folderFilter: String?,
        val pendingSharedItems: List<PendingShareItem>
    )

    private data class TransientSnapshot(
        val now: Long,
        val statusMessage: String?,
        val previewUri: Pair<Uri, String>?,
        val isBusy: Boolean,
        val vaultUi: VaultUiSnapshot,
        val connectedHardware: List<ConnectedHardwareDevice>,
        val isDuressGestureDryRunActive: Boolean,
        val stealthOpenVaultNonce: Long
    )
}
