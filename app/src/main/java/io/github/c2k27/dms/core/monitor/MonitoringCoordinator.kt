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
import io.github.c2k27.dms.core.protection.ProtectionEngine
import io.github.c2k27.dms.core.risk.RiskAssessmentEngine
import io.github.c2k27.dms.core.risk.RiskEvaluation
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.DmsPreferencesRepository
import io.github.c2k27.dms.core.storage.RiskLevel

data class SimulationResult(
    val scenarioName: String,
    val signals: List<SignalEvent>,
    val riskEvaluation: RiskEvaluation,
    val policyDecision: PolicyDecision,
    val realVaultModified: Boolean = false
)

/**
 * Coordinates the Monitoring, Risk Assessment, Policy, Protection, and Audit engines
 * completely offline, and provides isolated dry-run simulation for Testing Mode.
 */
class MonitoringCoordinator(
    private val context: Context,
    private val preferences: DmsPreferencesRepository,
    private val riskEngine: RiskAssessmentEngine,
    private val policyEngine: PolicyEngine,
    private val protectionEngine: ProtectionEngine,
    private val auditEngine: AuditEngine
) {

    suspend fun handleLiveSignal(event: SignalEvent) {
        val config = preferences.getPolicySnapshot()

        // Track airplane mode start/end timestamps
        if (event.type == SignalType.AIRPLANE_MODE_ON && config.airplaneStartedAtMillis == 0L) {
            preferences.updatePolicy { it.copy(airplaneStartedAtMillis = event.timestamp) }
        } else if (event.type == SignalType.AIRPLANE_MODE_OFF) {
            preferences.updatePolicy { it.copy(airplaneStartedAtMillis = 0L) }
        }

        val updatedConfig = preferences.getPolicySnapshot()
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
     * Evaluates timer thresholds offline (called by WorkManager and foreground ticker).
     */
    suspend fun evaluateTimersOffline(nowMillis: Long = System.currentTimeMillis()) {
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
     * NEVER alters real vault keys, files, or active protection state.
     */
    suspend fun runIsolatedSimulation(
        scenarioName: String,
        signals: List<SignalEvent>,
        recordSimulatedAudit: Boolean = true
    ): SimulationResult {
        val config = preferences.getPolicySnapshot()
        val latest = signals.last()
        val risk = riskEngine.evaluateSignals(signals, latest)
        val decision = policyEngine.evaluate(config, latest, risk)

        if (recordSimulatedAudit) {
            auditEngine.recordEvent(
                eventCode = "SIM_${latest.type.code}",
                riskLevel = risk.level,
                actionTaken = decision.actions.joinToString("+") { it.code }.ifBlank { "NONE_SUPPRESSED" },
                detail = "[SIMULATION] $scenarioName · Score ${risk.score}/100 · ${risk.rationale}",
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
