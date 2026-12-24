package io.github.c2k27.dms.core.protection

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.core.storage.UsbWipeTarget

enum class UsbWipeDecision {
    IGNORED_DISARMED,
    IGNORED_SIMULATED,
    IGNORED_FILTERED_PORT_OR_CHARGER,
    IGNORED_UNLOCKED_SCREEN_ON,
    TRIGGER_IMMEDIATE,
    START_GRACE_DELAY
}

enum class UsbGraceCancelOutcome {
    NONE_PENDING,
    CANCELLED_BY_OWNER,
    EXPIRED_WIPE_EXECUTED
}

data class UsbWipeEvaluation(
    val decision: UsbWipeDecision,
    val triggerReason: String,
    val graceDelaySeconds: Int,
    val target: UsbWipeTarget
)

data class DirectBootUsbWipeSnapshot(
    val armed: Boolean,
    val target: UsbWipeTarget,
    val graceDelaySeconds: Int,
    val trustedPortFilterEnabled: Boolean
)

data class PendingFallbackUsbWipe(
    val eventCode: String,
    val detail: String,
    val triggerTimestampMillis: Long,
    val deadlineMillis: Long,
    val target: UsbWipeTarget,
    val queuedDuringDirectBootOrBlocked: Boolean
)

sealed class UsbWipeExecutionResult {
    data class VaultWiped(
        val fallbackFromDeviceReset: Boolean,
        val detail: String
    ) : UsbWipeExecutionResult()

    data class DeviceResetDispatched(
        val detail: String
    ) : UsbWipeExecutionResult()
}

/**
 * Pure deterministic policy evaluator for the opt-in USB-Connect Wipe rule.
 *
 * Safety invariants:
 * - Ships OFF by default and requires explicit "ARM USB WIPE" confirmation.
 * - Never executes real wipes for simulated / dry-run signals.
 * - When Trusted Port / Charger Filter is enabled (default), triggers ONLY on
 *   USB data host links, ADB activation, or untrusted USB HID / spoofed audio-HID devices.
 *   Wall chargers, wireless pads, charging-only cables, benign USB-C audio accessories,
 *   and allowlisted hardware IDs are filtered out.
 * - Only activates while the DMS vault is locked, the screen is off, or the keyguard is locked.
 */
object UsbWipePolicyEvaluator {

    const val ARM_CONFIRMATION_PHRASE = "ARM USB WIPE"
    val GRACE_DELAY_PRESETS_SECONDS: List<Int> = listOf(0, 3, 10, 30)

    fun isQualifyingUsbSignal(
        signalType: SignalType,
        trustedPortFilterEnabled: Boolean
    ): Boolean = when (signalType) {
        SignalType.USB_DATA_CONNECTED,
        SignalType.ADB_ENABLED_CHANGE,
        SignalType.BADUSB_UNTRUSTED_HID,
        SignalType.BADUSB_COMPOSITE_SPOOF,
        SignalType.BADUSB_INJECTION_BURST -> true

        SignalType.USB_CHARGING_ONLY -> !trustedPortFilterEnabled

        else -> false
    }

    fun evaluateTrigger(
        config: DmsPolicyConfig,
        event: SignalEvent,
        isDeviceScreenOn: Boolean,
        isKeyguardLocked: Boolean,
        isVaultSessionActive: Boolean
    ): UsbWipeEvaluation {
        val reason = event.detail.ifBlank { event.type.label }
        val delaySec = config.usbWipeGraceDelaySeconds.coerceIn(0, 30)

        if (event.isSimulated) {
            return UsbWipeEvaluation(
                decision = UsbWipeDecision.IGNORED_SIMULATED,
                triggerReason = reason,
                graceDelaySeconds = delaySec,
                target = config.usbWipeTarget
            )
        }

        if (!config.usbConnectWipeEnabled) {
            return UsbWipeEvaluation(
                decision = UsbWipeDecision.IGNORED_DISARMED,
                triggerReason = reason,
                graceDelaySeconds = delaySec,
                target = config.usbWipeTarget
            )
        }

        if (!isQualifyingUsbSignal(event.type, config.usbWipeTrustedPortFilterEnabled)) {
            return UsbWipeEvaluation(
                decision = UsbWipeDecision.IGNORED_FILTERED_PORT_OR_CHARGER,
                triggerReason = reason,
                graceDelaySeconds = delaySec,
                target = config.usbWipeTarget
            )
        }

        val vaultLocked = config.isVaultLocked || !isVaultSessionActive
        val screenOffOrLocked = !isDeviceScreenOn || isKeyguardLocked
        if (!vaultLocked && !screenOffOrLocked) {
            return UsbWipeEvaluation(
                decision = UsbWipeDecision.IGNORED_UNLOCKED_SCREEN_ON,
                triggerReason = reason,
                graceDelaySeconds = delaySec,
                target = config.usbWipeTarget
            )
        }

        val decision = if (delaySec == 0) {
            UsbWipeDecision.TRIGGER_IMMEDIATE
        } else {
            UsbWipeDecision.START_GRACE_DELAY
        }
        return UsbWipeEvaluation(
            decision = decision,
            triggerReason = reason,
            graceDelaySeconds = delaySec,
            target = config.usbWipeTarget
        )
    }

    fun isDeviceScreenInteractive(context: Context): Boolean {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isInteractive ?: true
        } catch (_: Exception) {
            true
        }
    }

    fun isDeviceKeyguardLocked(context: Context): Boolean {
        return try {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.isKeyguardLocked ?: false
        } catch (_: Exception) {
            false
        }
    }
}
