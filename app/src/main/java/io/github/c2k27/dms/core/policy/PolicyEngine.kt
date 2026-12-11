package io.github.c2k27.dms.core.policy

import io.github.c2k27.dms.core.risk.RiskEvaluation
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.core.storage.ProtectiveResponse
import io.github.c2k27.dms.core.storage.RiskLevel

enum class PolicyAction(val code: String, val label: String) {
    LOCK_VAULT("LOCK_VAULT", "Lock DMS Vault"),
    INVALIDATE_SESSIONS("INVALIDATE_SESSIONS", "Invalidate Active Sessions & Zero RAM Keys"),
    REQUIRE_FRESH_AUTH("REQUIRE_FRESH_AUTH", "Require Fresh Authentication"),
    HIDE_SENSITIVE_PREVIEWS("HIDE_SENSITIVE_PREVIEWS", "Hide Sensitive Notifications & Previews"),
    CLEAR_CLIPBOARD_AND_TEMP("CLEAR_CLIPBOARD_AND_TEMP", "Clear Clipboard & Temporary Files"),
    GENERATE_LOCAL_ALERT("GENERATE_LOCAL_ALERT", "Emit Local Security Alert"),
    LOG_AUDIT_EVENT("LOG_AUDIT_EVENT", "Record Encrypted Audit Event"),
    LOCK_DEVICE_SCREEN("LOCK_DEVICE_SCREEN", "Lock Screen via Device Admin"),
    CRYPTOGRAPHIC_VAULT_ERASE("CRYPTO_VAULT_ERASE", "Destroy Vault Master Key (Cryptographic Erasure)")
}

data class PolicyDecision(
    val actions: Set<PolicyAction>,
    val shouldSetAttention: Boolean,
    val attentionReason: String,
    val summary: String
)

/**
 * Policy Engine (core.policy):
 * Translates user-defined rules + risk assessment into concrete protective actions.
 * Hard safety invariants:
 * - Ordinary charging never triggers alerts or lockdowns.
 * - Airplane mode NEVER triggers cryptographic erasure or full-device factory reset.
 * - Full-device factory reset is NEVER dispatched automatically by signals or timers.
 */
class PolicyEngine {

    fun evaluate(
        config: DmsPolicyConfig,
        event: SignalEvent,
        risk: RiskEvaluation
    ): PolicyDecision {
        val actions = linkedSetOf<PolicyAction>()
        var attention = false
        var attentionReason = ""

        // 1. Ordinary wall charging is explicitly ignored when configured
        if (event.type == SignalType.USB_CHARGING_ONLY && config.ignoreChargingOnly) {
            return PolicyDecision(
                actions = emptySet(),
                shouldSetAttention = false,
                attentionReason = "",
                summary = "Charging-only power source ignored per USB policy."
            )
        }

        // Always record audit event for significant signals
        actions.add(PolicyAction.LOG_AUDIT_EVENT)

        // 2. Event-specific rules
        when (event.type) {
            SignalType.AIRPLANE_THRESHOLD_EXCEEDED -> {
                if (config.airplaneProtectionEnabled) {
                    // Map ONLY user-configured Level 1 responses (never erasure/wipe)
                    config.airplaneResponses.forEach { response ->
                        actions.add(mapResponseToAction(response))
                    }
                    attention = true
                    attentionReason = "Airplane mode exceeded ${config.airplaneThresholdMinutes}m threshold"
                }
            }

            SignalType.USB_DATA_CONNECTED -> {
                if (config.usbProtectionEnabled) {
                    if (config.lockOnUsbDataConnection) {
                        actions.add(PolicyAction.LOCK_VAULT)
                        actions.add(PolicyAction.INVALIDATE_SESSIONS)
                        actions.add(PolicyAction.REQUIRE_FRESH_AUTH)
                        actions.add(PolicyAction.CLEAR_CLIPBOARD_AND_TEMP)
                        actions.add(PolicyAction.HIDE_SENSITIVE_PREVIEWS)
                    }
                    if (config.alertOnUsbDataConnection) {
                        actions.add(PolicyAction.GENERATE_LOCAL_ALERT)
                    }
                    attention = true
                    attentionReason = "USB data/computer host connection detected"
                }
            }

            SignalType.ADB_ENABLED_CHANGE -> {
                if (config.usbProtectionEnabled && config.alertOnAdbEnabledChange) {
                    actions.add(PolicyAction.LOCK_VAULT)
                    actions.add(PolicyAction.INVALIDATE_SESSIONS)
                    actions.add(PolicyAction.REQUIRE_FRESH_AUTH)
                    actions.add(PolicyAction.GENERATE_LOCAL_ALERT)
                    attention = true
                    attentionReason = "USB debugging (ADB) enabled"
                }
            }

            SignalType.INACTIVITY_LOCK_EXPIRED -> {
                if (config.inactivityLockEnabled) {
                    actions.add(PolicyAction.LOCK_VAULT)
                    actions.add(PolicyAction.INVALIDATE_SESSIONS)
                    actions.add(PolicyAction.REQUIRE_FRESH_AUTH)
                    actions.add(PolicyAction.CLEAR_CLIPBOARD_AND_TEMP)
                    actions.add(PolicyAction.HIDE_SENSITIVE_PREVIEWS)
                }
            }

            SignalType.INACTIVITY_ERASE_EXPIRED -> {
                if (config.inactivityEraseEnabled) {
                    actions.add(PolicyAction.CRYPTOGRAPHIC_VAULT_ERASE)
                    actions.add(PolicyAction.INVALIDATE_SESSIONS)
                    actions.add(PolicyAction.CLEAR_CLIPBOARD_AND_TEMP)
                    actions.add(PolicyAction.GENERATE_LOCAL_ALERT)
                    attention = true
                    attentionReason = "Inactivity expiration triggered cryptographic vault erasure"
                } else {
                    actions.add(PolicyAction.LOCK_VAULT)
                    actions.add(PolicyAction.INVALIDATE_SESSIONS)
                }
            }

            SignalType.UNEXPECTED_RESTART -> {
                actions.add(PolicyAction.LOCK_VAULT)
                actions.add(PolicyAction.INVALIDATE_SESSIONS)
                actions.add(PolicyAction.REQUIRE_FRESH_AUTH)
                actions.add(PolicyAction.HIDE_SENSITIVE_PREVIEWS)
                attention = true
                attentionReason = "Device restarted — vault locked until fresh authentication"
            }

            SignalType.BACKGROUND_RESTRICTED -> {
                actions.add(PolicyAction.GENERATE_LOCAL_ALERT)
                attention = true
                attentionReason = "OS restricted background execution; monitoring reliability reduced"
            }

            SignalType.BADUSB_COMPOSITE_SPOOF,
            SignalType.BADUSB_UNTRUSTED_HID,
            SignalType.BADUSB_INJECTION_BURST -> {
                if (config.badUsbGuardEnabled) {
                    if (config.badUsbAutoLockEnabled) {
                        actions.add(PolicyAction.LOCK_VAULT)
                        actions.add(PolicyAction.INVALIDATE_SESSIONS)
                        actions.add(PolicyAction.REQUIRE_FRESH_AUTH)
                        actions.add(PolicyAction.CLEAR_CLIPBOARD_AND_TEMP)
                        actions.add(PolicyAction.HIDE_SENSITIVE_PREVIEWS)
                    }
                    actions.add(PolicyAction.GENERATE_LOCAL_ALERT)
                    attention = true
                    attentionReason = when (event.type) {
                        SignalType.BADUSB_COMPOSITE_SPOOF -> "Spoofed USB audio + HID keyboard accessory detected"
                        SignalType.BADUSB_INJECTION_BURST -> "Automated hardware keystroke injection burst blocked"
                        else -> "Untrusted external hardware keyboard attached"
                    }
                }
            }

            else -> Unit
        }

        val isBadUsbEvent = event.type == SignalType.BADUSB_COMPOSITE_SPOOF ||
            event.type == SignalType.BADUSB_UNTRUSTED_HID ||
            event.type == SignalType.BADUSB_INJECTION_BURST

        // 3. Risk-level escalation rules (for correlated multi-signal threats)
        if (risk.level == RiskLevel.HIGH &&
            event.type != SignalType.INACTIVITY_ERASE_EXPIRED &&
            (!isBadUsbEvent || (config.badUsbGuardEnabled && config.badUsbAutoLockEnabled))
        ) {
            actions.add(PolicyAction.LOCK_VAULT)
            actions.add(PolicyAction.INVALIDATE_SESSIONS)
            actions.add(PolicyAction.REQUIRE_FRESH_AUTH)
            actions.add(PolicyAction.CLEAR_CLIPBOARD_AND_TEMP)
            actions.add(PolicyAction.HIDE_SENSITIVE_PREVIEWS)
            actions.add(PolicyAction.GENERATE_LOCAL_ALERT)
            attention = true
            if (attentionReason.isBlank()) {
                attentionReason = "HIGH risk correlation (${risk.score}/100): ${event.type.label}"
            }
        } else if (risk.level == RiskLevel.ELEVATED &&
            (event.type == SignalType.AUTH_FAILURE || event.type == SignalType.PROTECTED_ACCESS_ATTEMPT || event.type == SignalType.SECURITY_CONFIG_CHANGE)
        ) {
            actions.add(PolicyAction.LOCK_VAULT)
            actions.add(PolicyAction.REQUIRE_FRESH_AUTH)
            actions.add(PolicyAction.GENERATE_LOCAL_ALERT)
            attention = true
            if (attentionReason.isBlank()) {
                attentionReason = "ELEVATED risk (${risk.score}/100): ${event.type.label}"
            }
        }

        val summary = if (actions.size <= 1 && actions.contains(PolicyAction.LOG_AUDIT_EVENT)) {
            "Audit-only (no lockdown): ${risk.rationale}"
        } else {
            "Dispatched ${actions.size} action(s): ${actions.joinToString(", ") { it.code }}"
        }

        return PolicyDecision(
            actions = actions,
            shouldSetAttention = attention,
            attentionReason = attentionReason,
            summary = summary
        )
    }

    private fun mapResponseToAction(response: ProtectiveResponse): PolicyAction = when (response) {
        ProtectiveResponse.LOCK_VAULT -> PolicyAction.LOCK_VAULT
        ProtectiveResponse.INVALIDATE_SESSIONS -> PolicyAction.INVALIDATE_SESSIONS
        ProtectiveResponse.REQUIRE_FRESH_AUTH -> PolicyAction.REQUIRE_FRESH_AUTH
        ProtectiveResponse.HIDE_SENSITIVE_INFO -> PolicyAction.HIDE_SENSITIVE_PREVIEWS
        ProtectiveResponse.CLEAR_CLIPBOARD_AND_TEMP -> PolicyAction.CLEAR_CLIPBOARD_AND_TEMP
        ProtectiveResponse.GENERATE_LOCAL_ALERT -> PolicyAction.GENERATE_LOCAL_ALERT
        ProtectiveResponse.LOG_EVENT -> PolicyAction.LOG_AUDIT_EVENT
        ProtectiveResponse.LOCK_DEVICE_SCREEN -> PolicyAction.LOCK_DEVICE_SCREEN
    }
}
