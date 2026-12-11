package io.github.c2k27.dms.core.risk

import io.github.c2k27.dms.core.storage.RiskLevel

enum class SignalType(val code: String, val label: String) {
    NETWORK_DISCONNECTED("NET_DROP", "Network Disconnection"),
    CONNECTIVITY_CHANGED("NET_CFG", "Connectivity Configuration Change"),
    AIRPLANE_MODE_ON("AIRPLANE_ON", "Airplane Mode Activated"),
    AIRPLANE_MODE_OFF("AIRPLANE_OFF", "Airplane Mode Deactivated"),
    AIRPLANE_THRESHOLD_EXCEEDED("AIRPLANE_EXP", "Airplane Mode Threshold Exceeded"),
    USB_CHARGING_ONLY("USB_CHARGE", "USB Wall / Charging Only"),
    USB_DATA_CONNECTED("USB_DATA", "USB Data / Computer Connected"),
    USB_DISCONNECTED("USB_DISC", "USB Disconnected"),
    ADB_ENABLED_CHANGE("ADB_CHANGE", "USB Debugging (ADB) Enabled"),
    UNEXPECTED_RESTART("BOOT_UNEXP", "Unexpected Device Restart"),
    SECURITY_CONFIG_CHANGE("SEC_CFG", "Security Configuration Changed"),
    AUTH_FAILURE("AUTH_FAIL", "Authentication Failure"),
    PROTECTED_ACCESS_ATTEMPT("VAULT_PROBE", "Protected Vault Access Attempt"),
    INACTIVITY_LOCK_EXPIRED("TIMER_LOCK", "Inactivity Lock Timer Expired"),
    INACTIVITY_ERASE_EXPIRED("TIMER_ERASE", "Inactivity Vault Erasure Expired"),
    LOW_BATTERY("BATT_LOW", "Low Battery State"),
    BACKGROUND_RESTRICTED("BG_RESTRICT", "Background Execution Restricted"),
    BADUSB_COMPOSITE_SPOOF("BADUSB_SPOOF", "Spoofed Audio + HID Keyboard USB"),
    BADUSB_UNTRUSTED_HID("BADUSB_HID", "Untrusted Hardware USB Keyboard"),
    BADUSB_INJECTION_BURST("BADUSB_BURST", "Automated Hardware Keystroke Burst")
}

data class SignalEvent(
    val type: SignalType,
    val timestamp: Long = System.currentTimeMillis(),
    val detail: String = "",
    val isSimulated: Boolean = false
)

data class RiskEvaluation(
    val level: RiskLevel,
    val score: Int,
    val rationale: String,
    val contributingSignals: List<SignalType>,
    val falsePositiveSuppressed: Boolean
)
