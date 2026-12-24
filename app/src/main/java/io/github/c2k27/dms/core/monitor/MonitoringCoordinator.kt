package io.github.c2k27.dms.core.monitor

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.os.BatteryManager
import android.provider.Settings
import io.github.c2k27.dms.core.audit.AuditEngine
import io.github.c2k27.dms.core.policy.PolicyAction
import io.github.c2k27.dms.core.policy.PolicyDecision
import io.github.c2k27.dms.core.policy.PolicyEngine
import io.github.c2k27.dms.core.protection.PendingFallbackUsbWipe
import io.github.c2k27.dms.core.protection.ProtectionEngine
import io.github.c2k27.dms.core.protection.UsbGraceCancelOutcome
import io.github.c2k27.dms.core.protection.UsbWipeDecision
import io.github.c2k27.dms.core.protection.UsbWipeExecutionResult
import io.github.c2k27.dms.core.protection.UsbWipePolicyEvaluator
import io.github.c2k27.dms.core.risk.RiskAssessmentEngine
import io.github.c2k27.dms.core.risk.RiskEvaluation
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.DmsPreferencesRepository
import io.github.c2k27.dms.core.storage.RiskLevel
import java.util.concurrent.atomic.AtomicBoolean

data class SimulationResult(
    val scenarioName: String,
    val signals: List<SignalEvent>,
    val riskEvaluation: RiskEvaluation,
    val policyDecision: PolicyDecision,
    val realVaultModified: Boolean = false
)

/**
 * Coordinates the Monitoring, Risk Assessment, Policy, Protection, USB-Connect Wipe,
 * and Audit engines completely offline, plus isolated dry-run simulation for Testing Mode.
 */
class MonitoringCoordinator(
    private val context: Context,
    private val preferences: DmsPreferencesRepository,
    private val riskEngine: RiskAssessmentEngine,
    private val policyEngine: PolicyEngine,
    private val protectionEngine: ProtectionEngine,
    private val auditEngine: AuditEngine,
    private val isVaultSessionActiveProvider: () -> Boolean = { false },
    private val screenInteractiveProvider: () -> Boolean = { UsbWipePolicyEvaluator.isDeviceScreenInteractive(context) },
    private val keyguardLockedProvider: () -> Boolean = { UsbWipePolicyEvaluator.isDeviceKeyguardLocked(context) }
) {
    private val usbWipeInFlight = AtomicBoolean(false)

    suspend fun handleLiveSignal(event: SignalEvent) {
        val config = preferences.getPolicySnapshot()

        // Track airplane mode start/end timestamps
        if (event.type == SignalType.AIRPLANE_MODE_ON && config.airplaneStartedAtMillis == 0L) {
            preferences.updatePolicy { it.copy(airplaneStartedAtMillis = event.timestamp) }
        } else if (event.type == SignalType.AIRPLANE_MODE_OFF) {
            preferences.updatePolicy { it.copy(airplaneStartedAtMillis = 0L) }
        }

        val updatedConfig = preferences.getPolicySnapshot()

        // Evaluate opt-in USB-Connect Wipe rule first (strictly gated & non-simulated)
        val usbEval = UsbWipePolicyEvaluator.evaluateTrigger(
            config = updatedConfig,
            event = event,
            isDeviceScreenOn = screenInteractiveProvider(),
            isKeyguardLocked = keyguardLockedProvider(),
            isVaultSessionActive = isVaultSessionActiveProvider()
        )
        when (usbEval.decision) {
            UsbWipeDecision.TRIGGER_IMMEDIATE -> {
                // Persist fallback entry before execution in case process is terminated mid-wipe
                preferences.enqueueFallbackUsbWipe(
                    PendingFallbackUsbWipe(
                        eventCode = event.type.code,
                        detail = usbEval.triggerReason,
                        triggerTimestampMillis = event.timestamp,
                        deadlineMillis = event.timestamp,
                        target = usbEval.target,
                        queuedDuringDirectBootOrBlocked = false
                    )
                )
                executeUsbWipeGuarded(
                    target = usbEval.target,
                    reason = usbEval.triggerReason
                )
                return
            }

            UsbWipeDecision.START_GRACE_DELAY -> {
                val proposedDeadline = event.timestamp + (usbEval.graceDelaySeconds * 1000L)
                val existingDeadline = updatedConfig.usbWipePendingDeadlineMillis
                val effectiveDeadline = if (existingDeadline > 0L) {
                    minOf(existingDeadline, proposedDeadline)
                } else {
                    proposedDeadline
                }
                preferences.enqueueFallbackUsbWipe(
                    PendingFallbackUsbWipe(
                        eventCode = event.type.code,
                        detail = usbEval.triggerReason,
                        triggerTimestampMillis = event.timestamp,
                        deadlineMillis = effectiveDeadline,
                        target = usbEval.target,
                        queuedDuringDirectBootOrBlocked = false
                    )
                )
                preferences.updatePolicy { cfg ->
                    cfg.copy(
                        isVaultLocked = true,
                        requireFreshAuth = true,
                        usbWipePendingDeadlineMillis = effectiveDeadline,
                        usbWipePendingReason = usbEval.triggerReason
                    )
                }
                val remainingSec = (((effectiveDeadline - System.currentTimeMillis()) + 999L) / 1000L)
                    .toInt()
                    .coerceAtLeast(1)
                protectionEngine.postUsbGraceCountdownNotification(remainingSec, usbEval.target)
            }

            else -> Unit
        }

        val risk = riskEngine.ingestAndEvaluate(event)
        val decision = policyEngine.evaluate(updatedConfig, event, risk)

        // Update persisted risk/attention indicators
        if (decision.shouldSetAttention) {
            preferences.updatePolicy { cfg ->
                cfg.copy(
                    currentRiskLevel = risk.level,
                    lastAttentionReason = decision.attentionReason
                )
            }
        } else if (risk.level == RiskLevel.LOW &&
            (event.type == SignalType.AIRPLANE_MODE_OFF || event.type == SignalType.USB_DISCONNECTED)
        ) {
            preferences.updatePolicy { cfg ->
                cfg.copy(currentRiskLevel = RiskLevel.LOW)
            }
        }

        if (decision.actions.isEmpty()) return

        if (decision.actions.contains(PolicyAction.CRYPTOGRAPHIC_VAULT_ERASE)) {
            protectionEngine.executeVaultCryptographicErasure(reason = event.detail.ifBlank { event.type.label })
        } else {
            protectionEngine.executeLevel1Protection(
                actions = decision.actions,
                reason = "${event.type.label}: ${event.detail.ifBlank { risk.rationale }}",
                riskLevel = risk.level,
                eventCode = event.type.code
            )
        }
    }

    /**
     * Drains the Device Protected Storage Fallback Wipe Queue and evaluates any active USB grace
     * countdown. Called on boot/unlock, screen wake, app resume, foreground service ticks, and
     * WorkManager watchdog runs so missed USB attaches during sleep or Direct Boot still execute.
     */
    suspend fun drainFallbackAndGraceQueue(
        nowMillis: Long = System.currentTimeMillis()
    ): UsbWipeExecutionResult? {
        val config = preferences.getPolicySnapshot()
        val queued = preferences.peekFallbackUsbWipe()

        if (!config.usbConnectWipeEnabled) {
            if (queued != null || config.usbWipePendingDeadlineMillis > 0L) {
                preferences.clearFallbackUsbWipe()
                protectionEngine.cancelUsbGraceNotification()
                preferences.updatePolicy {
                    it.copy(usbWipePendingDeadlineMillis = 0L, usbWipePendingReason = "")
                }
            }
            return null
        }

        if (queued != null) {
            val effectiveDeadline = when {
                queued.deadlineMillis > 0L && config.usbWipePendingDeadlineMillis > 0L ->
                    minOf(queued.deadlineMillis, config.usbWipePendingDeadlineMillis)
                queued.deadlineMillis > 0L -> queued.deadlineMillis
                else -> config.usbWipePendingDeadlineMillis
            }

            if (effectiveDeadline <= 0L || nowMillis >= effectiveDeadline) {
                return executeUsbWipeGuarded(
                    target = queued.target,
                    reason = queued.detail
                )
            }

            // Still inside grace window: sync deadline into DataStore & refresh countdown notification
            if (config.usbWipePendingDeadlineMillis != effectiveDeadline ||
                config.usbWipePendingReason != queued.detail
            ) {
                preferences.updatePolicy { cfg ->
                    cfg.copy(
                        isVaultLocked = true,
                        requireFreshAuth = true,
                        usbWipePendingDeadlineMillis = effectiveDeadline,
                        usbWipePendingReason = queued.detail
                    )
                }
            }
            val remainingSec = (((effectiveDeadline - nowMillis) + 999L) / 1000L)
                .toInt()
                .coerceAtLeast(1)
            protectionEngine.postUsbGraceCountdownNotification(remainingSec, queued.target)
            return null
        }

        if (config.usbWipePendingDeadlineMillis > 0L) {
            if (nowMillis >= config.usbWipePendingDeadlineMillis) {
                return executeUsbWipeGuarded(
                    target = config.usbWipeTarget,
                    reason = config.usbWipePendingReason.ifBlank { "USB-Connect Wipe grace timer expired" }
                )
            }
            val remainingSec = (((config.usbWipePendingDeadlineMillis - nowMillis) + 999L) / 1000L)
                .toInt()
                .coerceAtLeast(1)
            protectionEngine.postUsbGraceCountdownNotification(remainingSec, config.usbWipeTarget)
        }
        return null
    }

    /**
     * Cancels an active USB-Connect Wipe grace countdown ONLY after primary PIN or biometric
     * authentication succeeds before the grace deadline expires.
     */
    suspend fun cancelPendingUsbWipeOnOwnerAuth(
        nowMillis: Long = System.currentTimeMillis()
    ): UsbGraceCancelOutcome {
        val config = preferences.getPolicySnapshot()
        val queued = preferences.peekFallbackUsbWipe()
        val deadline = when {
            queued != null && queued.deadlineMillis > 0L && config.usbWipePendingDeadlineMillis > 0L ->
                minOf(queued.deadlineMillis, config.usbWipePendingDeadlineMillis)
            queued != null && queued.deadlineMillis > 0L -> queued.deadlineMillis
            else -> config.usbWipePendingDeadlineMillis
        }

        if (queued == null && deadline <= 0L) return UsbGraceCancelOutcome.NONE_PENDING

        // If the grace deadline already expired while the app was asleep, execute now instead of cancelling.
        if (config.usbConnectWipeEnabled && (deadline <= 0L || nowMillis >= deadline)) {
            drainFallbackAndGraceQueue(nowMillis)
            return UsbGraceCancelOutcome.EXPIRED_WIPE_EXECUTED
        }

        preferences.clearFallbackUsbWipe()
        protectionEngine.cancelUsbGraceNotification()
        preferences.updatePolicy { cfg ->
            cfg.copy(
                usbWipePendingDeadlineMillis = 0L,
                usbWipePendingReason = ""
            )
        }
        auditEngine.recordEvent(
            eventCode = "USB_WIPE_CANCELLED",
            riskLevel = RiskLevel.LOW,
            actionTaken = "GRACE_CANCELLED_OWNER_AUTH",
            detail = "Pending USB-Connect Wipe cancelled via primary owner authentication before grace deadline."
        )
        return UsbGraceCancelOutcome.CANCELLED_BY_OWNER
    }

    /**
     * Immediately disarms USB-Connect Wipe and clears any pending grace timer or fallback queue.
     */
    suspend fun disarmUsbConnectWipe() {
        preferences.clearFallbackUsbWipe()
        protectionEngine.cancelUsbGraceNotification()
        preferences.updatePolicy { cfg ->
            cfg.copy(
                usbConnectWipeEnabled = false,
                usbWipePendingDeadlineMillis = 0L,
                usbWipePendingReason = ""
            )
        }
    }

    fun hasActiveUsbWipeGraceOrQueue(): Boolean {
        return preferences.peekFallbackUsbWipe() != null
    }

    private suspend fun executeUsbWipeGuarded(
        target: io.github.c2k27.dms.core.storage.UsbWipeTarget,
        reason: String
    ): UsbWipeExecutionResult? {
        if (!usbWipeInFlight.compareAndSet(false, true)) return null
        return try {
            protectionEngine.executeUsbConnectWipe(
                target = target,
                reason = reason,
                riskEngine = riskEngine,
                openCleanEmptySession = false
            )
        } finally {
            usbWipeInFlight.set(false)
        }
    }

    /**
     * Evaluates fallback wipe queue and timer thresholds offline (called by WorkManager and foreground ticker).
     */
    suspend fun evaluateTimersOffline(nowMillis: Long = System.currentTimeMillis()) {
        // 0. Drain any pending USB-Connect Wipe fallback queue or expired grace countdown FIRST
        val usbResult = drainFallbackAndGraceQueue(nowMillis)
        if (usbResult != null) {
            return
        }

        // Consume any pending Direct Boot unexpected restart recorded before unlock
        preferences.consumePendingDirectBootEvent()?.let { (_, ts) ->
            handleLiveSignal(
                SignalEvent(
                    type = SignalType.UNEXPECTED_RESTART,
                    timestamp = ts,
                    detail = "Direct Boot LOCKED_BOOT_COMPLETED recorded prior to unlock"
                )
            )
        }

        val config = preferences.getPolicySnapshot()

        // 1. Check Airplane Mode elapsed threshold
        val airplaneOnNow = isAirplaneModeEnabled(context)
        if (airplaneOnNow && config.airplaneProtectionEnabled) {
            val started = if (config.airplaneStartedAtMillis > 0L) {
                config.airplaneStartedAtMillis
            } else {
                preferences.updatePolicy { it.copy(airplaneStartedAtMillis = nowMillis) }
                nowMillis
            }
            val thresholdMs = config.airplaneThresholdMinutes.coerceAtLeast(1L) * 60_000L
            if ((nowMillis - started) >= thresholdMs && !config.isVaultLocked) {
                handleLiveSignal(
                    SignalEvent(
                        type = SignalType.AIRPLANE_THRESHOLD_EXCEEDED,
                        timestamp = nowMillis,
                        detail = "Airplane mode active for >= ${config.airplaneThresholdMinutes}m"
                    )
                )
            }
        } else if (!airplaneOnNow && config.airplaneStartedAtMillis > 0L) {
            preferences.updatePolicy { it.copy(airplaneStartedAtMillis = 0L) }
        }

        // 2. Check Inactivity Lock Timer (anchored to lastAuthTimestamp / lastActivityTimestamp)
        val anchor = maxOf(config.lastAuthTimestamp, config.lastActivityTimestamp)
        if (config.inactivityLockEnabled && !config.isVaultLocked && anchor > 0L) {
            val lockMs = config.inactivityLockMinutes.coerceAtLeast(1L) * 60_000L
            if ((nowMillis - anchor) >= lockMs) {
                handleLiveSignal(
                    SignalEvent(
                        type = SignalType.INACTIVITY_LOCK_EXPIRED,
                        timestamp = nowMillis,
                        detail = "Inactivity lock threshold (${config.inactivityLockMinutes}m) elapsed"
                    )
                )
            }
        }

        // 3. Check Inactivity Cryptographic Vault Erasure Timer
        if (config.inactivityEraseEnabled && config.lastAuthTimestamp > 0L) {
            val eraseMs = config.inactivityEraseMinutes.coerceAtLeast(5L) * 60_000L
            if ((nowMillis - config.lastAuthTimestamp) >= eraseMs) {
                handleLiveSignal(
                    SignalEvent(
                        type = SignalType.INACTIVITY_ERASE_EXPIRED,
                        timestamp = nowMillis,
                        detail = "Inactivity expiration (${config.inactivityEraseMinutes}m) elapsed"
                    )
                )
            }
        }
    }

    /**
     * Pure isolated dry-run simulation for Simulation & Testing Mode.
     * NEVER alters real vault keys, files, fallback queue, or active protection state.
     */
    suspend fun runIsolatedSimulation(
        scenarioName: String,
        signals: List<SignalEvent>,
        recordSimulatedAudit: Boolean = true
    ): SimulationResult {
        val config = preferences.getPolicySnapshot()
        val latest = signals.last()
        val risk = riskEngine.evaluateSignals(signals, latest)
        val baseDecision = policyEngine.evaluate(config, latest, risk)

        // Reflect what USB-Connect Wipe WOULD do when armed & locked, strictly in dry-run output
        val simulatedUsbEval = UsbWipePolicyEvaluator.evaluateTrigger(
            config = config,
            event = latest.copy(isSimulated = false),
            isDeviceScreenOn = false,
            isKeyguardLocked = true,
            isVaultSessionActive = false
        )
        val usbNote = when (simulatedUsbEval.decision) {
            UsbWipeDecision.TRIGGER_IMMEDIATE ->
                " · USB-WIPE DRY-RUN: Would execute ${simulatedUsbEval.target.shortBadge} immediately (0s)"
            UsbWipeDecision.START_GRACE_DELAY ->
                " · USB-WIPE DRY-RUN: Would start ${simulatedUsbEval.graceDelaySeconds}s grace countdown (${simulatedUsbEval.target.shortBadge})"
            UsbWipeDecision.IGNORED_FILTERED_PORT_OR_CHARGER ->
                if (config.usbConnectWipeEnabled) " · USB-WIPE DRY-RUN: Ignored by Trusted Port/Charger Filter" else ""
            else -> ""
        }
        val decision = if (usbNote.isNotEmpty()) {
            baseDecision.copy(summary = baseDecision.summary + usbNote)
        } else {
            baseDecision
        }

        if (recordSimulatedAudit) {
            auditEngine.recordEvent(
                eventCode = "SIM_${latest.type.code}",
                riskLevel = risk.level,
                actionTaken = decision.actions.joinToString("+") { it.code }.ifBlank { "NONE_SUPPRESSED" },
                detail = "[SIMULATION] $scenarioName · Score ${risk.score}/100 · ${risk.rationale}$usbNote",
                isSimulated = true
            )
        }

        return SimulationResult(
            scenarioName = scenarioName,
            signals = signals,
            riskEvaluation = risk,
            policyDecision = decision,
            realVaultModified = false
        )
    }

    companion object {
        fun isAirplaneModeEnabled(context: Context): Boolean {
            return try {
                Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
            } catch (_: Exception) {
                false
            }
        }

        fun isAdbEnabled(context: Context): Boolean {
            return try {
                Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) != 0
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Distinguishes wall/wireless charging from USB computer/host data connections using
         * BatteryManager plugged status and UsbManager attached devices/accessories.
         */
        fun classifyPowerConnection(context: Context): SignalType {
            val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            val hasUsbDevices = try {
                !usbManager?.deviceList.isNullOrEmpty() || !usbManager?.accessoryList.isNullOrEmpty()
            } catch (_: Exception) {
                false
            }

            return when {
                hasUsbDevices || plugged == BatteryManager.BATTERY_PLUGGED_USB -> SignalType.USB_DATA_CONNECTED
                plugged == BatteryManager.BATTERY_PLUGGED_AC || plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> SignalType.USB_CHARGING_ONLY
                else -> SignalType.USB_DISCONNECTED
            }
        }
    }
}
