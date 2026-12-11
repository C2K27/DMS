package io.github.c2k27.dms.core.monitor

import android.content.Context
import android.hardware.input.InputManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.view.InputDevice
import java.util.Locale

enum class UsbHidThreatClass(val code: String, val label: String) {
    BENIGN_AUDIO("BENIGN_AUDIO", "Audio-Only Accessory"),
    BENIGN_OTHER("BENIGN_OTHER", "Standard USB Peripheral"),
    TRUSTED_HARDWARE("TRUSTED_HW", "Allowlisted Hardware"),
    UNTRUSTED_HID_KEYBOARD("UNTRUSTED_HID", "Untrusted Hardware Keyboard"),
    COMPOSITE_AUDIO_HID_SPOOF("AUDIO_HID_SPOOF", "Spoofed Audio + HID Keyboard")
}

data class ConnectedHardwareDevice(
    val deviceIdKey: String,
    val label: String,
    val sourceType: String, // "USB" or "INPUT"
    val interfaceSummary: String,
    val threatClass: UsbHidThreatClass,
    val isTrusted: Boolean
)

/**
 * Pure deterministic detector for automated hardware keystroke injection (Rubber Ducky / BadUSB).
 *
 * Human typing (even 120 WPM) averages ~90-140ms per key. Automated HID payloads routinely
 * inject >= 10 key-down events inside <= 350ms (<= 25-35ms average gap).
 * Ignores software IME / virtual keyboards (`deviceId <= 0`).
 */
class KeystrokeBurstDetector(
    private val burstCountThreshold: Int = 10,
    private val maxWindowMillis: Long = 350L,
    private val maxAverageGapMillis: Long = 25L,
    private val triggerCooldownMillis: Long = 3_000L
) {
    private val timestamps = ArrayDeque<Long>()
    private var lastDeviceId: Int = -1
    private var lastTriggerMillis: Long = 0L

    @Synchronized
    fun recordHardwareKeyDown(timestampMillis: Long, deviceId: Int): Boolean {
        if (deviceId <= 0) return false
        if (deviceId != lastDeviceId) {
            timestamps.clear()
            lastDeviceId = deviceId
        }
        timestamps.addLast(timestampMillis)
        while (timestamps.isNotEmpty() && (timestampMillis - timestamps.first()) > maxWindowMillis) {
            timestamps.removeFirst()
        }
        if (timestamps.size < burstCountThreshold) return false

        val span = (timestamps.last() - timestamps.first()).coerceAtLeast(0L)
        val gaps = (timestamps.size - 1).coerceAtLeast(1)
        val avgGap = span / gaps
        if (avgGap <= maxAverageGapMillis) {
            if (timestampMillis - lastTriggerMillis >= triggerCooldownMillis) {
                lastTriggerMillis = timestampMillis
                timestamps.clear()
                return true
            }
        }
        return false
    }

    @Synchronized
    fun reset() {
        timestamps.clear()
        lastDeviceId = -1
    }
}

/**
 * Offline USB Interface & External Hardware Keyboard Inspector.
 *
 * Detects classic BadUSB / Rubber Ducky / spoofed USB-C headphone DAC attacks by inspecting
 * real Android `UsbInterface` classes and `InputDevice` descriptors without root privileges:
 * - Audio-only USB-C headphones (`USB_CLASS_AUDIO` without HID keyboard) -> BENIGN_AUDIO
 * - Composite `USB_CLASS_AUDIO` + `USB_CLASS_HID` keyboard protocol -> COMPOSITE_AUDIO_HID_SPOOF
 * - Untrusted `USB_CLASS_HID` keyboard or external hardware keyboard -> UNTRUSTED_HID_KEYBOARD
 * - User-allowlisted `VID:PID` or descriptor IDs -> TRUSTED_HARDWARE
 */
object UsbHidGuard {

    // USB HID Interface Subclass/Protocol constants (USB HID 1.11 spec)
    private const val HID_SUBCLASS_BOOT = 1
    private const val HID_PROTOCOL_KEYBOARD = 1

    /**
     * Pure deterministic classification helper for unit testing and live inspection.
     */
    fun classifyUsbInterfaces(
        hasAudioInterface: Boolean,
        hasHidKeyboardInterface: Boolean,
        isTrusted: Boolean
    ): UsbHidThreatClass = when {
        isTrusted -> UsbHidThreatClass.TRUSTED_HARDWARE
        hasAudioInterface && hasHidKeyboardInterface -> UsbHidThreatClass.COMPOSITE_AUDIO_HID_SPOOF
        hasHidKeyboardInterface -> UsbHidThreatClass.UNTRUSTED_HID_KEYBOARD
        hasAudioInterface -> UsbHidThreatClass.BENIGN_AUDIO
        else -> UsbHidThreatClass.BENIGN_OTHER
    }

    fun formatUsbDeviceKey(vendorId: Int, productId: Int): String =
        String.format(Locale.US, "USB:%04X:%04X", vendorId and 0xFFFF, productId and 0xFFFF)

    fun formatInputDeviceKey(vendorId: Int, productId: Int, descriptor: String): String {
        return if (vendorId != 0 || productId != 0) {
            formatUsbDeviceKey(vendorId, productId)
        } else {
            "KBD:${descriptor.take(12).uppercase(Locale.US)}"
        }
    }

    fun inspectUsbDevice(
        device: UsbDevice,
        trustedIds: Set<String>
    ): ConnectedHardwareDevice {
        var hasAudio = false
        var hasHidKeyboard = false
        var hasHidConsumer = false
        var hasMassStorage = false

        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            when (iface.interfaceClass) {
                UsbConstants.USB_CLASS_AUDIO -> hasAudio = true
                UsbConstants.USB_CLASS_MASS_STORAGE -> hasMassStorage = true
                UsbConstants.USB_CLASS_HID -> {
                    if (iface.interfaceProtocol == HID_PROTOCOL_KEYBOARD ||
                        (iface.interfaceSubclass == HID_SUBCLASS_BOOT && iface.interfaceProtocol == HID_PROTOCOL_KEYBOARD)
                    ) {
                        hasHidKeyboard = true
                    } else {
                        // Media/volume buttons on legitimate USB-C headsets typically use
                        // HID protocol 0 (none) rather than boot keyboard protocol 1.
                        hasHidConsumer = true
                    }
                }
            }
        }

        val key = formatUsbDeviceKey(device.vendorId, device.productId)
        val isTrusted = trustedIds.contains(key)
        val threatClass = classifyUsbInterfaces(
            hasAudioInterface = hasAudio,
            hasHidKeyboardInterface = hasHidKeyboard,
            isTrusted = isTrusted
        )

        val flags = buildList {
            if (hasAudio) add("AUDIO")
            if (hasHidKeyboard) add("HID_KEYBOARD")
            if (hasHidConsumer) add("HID_MEDIA")
            if (hasMassStorage) add("STORAGE")
            if (isEmpty()) add("CLASS_${device.deviceClass}")
        }.joinToString(" + ")

        val friendlyName = device.productName?.takeIf { it.isNotBlank() }
            ?: device.manufacturerName?.takeIf { it.isNotBlank() }
            ?: "USB Device $key"

        return ConnectedHardwareDevice(
            deviceIdKey = key,
            label = friendlyName,
            sourceType = "USB",
            interfaceSummary = flags,
            threatClass = threatClass,
            isTrusted = isTrusted
        )
    }

    fun inspectInputDevice(
        device: InputDevice,
        trustedIds: Set<String>
    ): ConnectedHardwareDevice? {
        if (device.isVirtual) return null
        val isExternal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            device.isExternal
        } else {
            device.id > 0 && !device.name.contains("gpio", ignoreCase = true) &&
                !device.name.contains("qpnp", ignoreCase = true) &&
                !device.name.contains("pmic", ignoreCase = true)
        }
        if (!isExternal) return null

        val isAlphabeticKeyboard =
            (device.sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
        if (!isAlphabeticKeyboard) return null

        val key = formatInputDeviceKey(device.vendorId, device.productId, device.descriptor)
        val isTrusted = trustedIds.contains(key)
        return ConnectedHardwareDevice(
            deviceIdKey = key,
            label = device.name.ifBlank { "External Keyboard ($key)" },
            sourceType = "INPUT",
            interfaceSummary = "EXTERNAL_HID_KEYBOARD",
            threatClass = if (isTrusted) UsbHidThreatClass.TRUSTED_HARDWARE else UsbHidThreatClass.UNTRUSTED_HID_KEYBOARD,
            isTrusted = isTrusted
        )
    }

    /**
     * Scans both UsbManager attached peripherals and InputManager external alphabetic keyboards,
     * deduplicating by hardware key so a USB keyboard appears once with its richest interface summary.
     */
    fun scanConnectedHardware(
        context: Context,
        trustedIds: Set<String>
    ): List<ConnectedHardwareDevice> {
        val byKey = linkedMapOf<String, ConnectedHardwareDevice>()

        try {
            val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            usbManager?.deviceList?.values?.forEach { usb ->
                val inspected = inspectUsbDevice(usb, trustedIds)
                byKey[inspected.deviceIdKey] = inspected
            }
        } catch (_: Exception) {
            // Ignore restricted USB host queries on devices without OTG
        }

        try {
            val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
            inputManager?.inputDeviceIds?.forEach { id ->
                val inputDevice = inputManager.getInputDevice(id) ?: return@forEach
                val inspected = inspectInputDevice(inputDevice, trustedIds) ?: return@forEach
                val existing = byKey[inspected.deviceIdKey]
                if (existing == null) {
                    byKey[inspected.deviceIdKey] = inspected
                } else if (existing.threatClass == UsbHidThreatClass.BENIGN_AUDIO && !inspected.isTrusted) {
                    // USB device exposed Audio over UsbManager AND registered an external alphabetic keyboard!
                    byKey[inspected.deviceIdKey] = existing.copy(
                        interfaceSummary = "${existing.interfaceSummary} + EXTERNAL_HID_KEYBOARD",
                        threatClass = UsbHidThreatClass.COMPOSITE_AUDIO_HID_SPOOF
                    )
                }
            }
        } catch (_: Exception) {
            // Best-effort input enumeration
        }

        return byKey.values.toList()
    }
}
