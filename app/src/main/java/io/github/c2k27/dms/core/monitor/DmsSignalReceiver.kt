package io.github.c2k27.dms.core.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.UserManager
import io.github.c2k27.dms.DmsApplication
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.DmsPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Direct Boot-aware BroadcastReceiver capturing offline system signals without Wi-Fi or mobile data:
 * - LOCKED_BOOT_COMPLETED / BOOT_COMPLETED (unexpected restarts)
 * - ACTION_AIRPLANE_MODE_CHANGED
 * - ACTION_POWER_CONNECTED / DISCONNECTED (distinguishing wall charging vs USB host)
 * - USB_DEVICE_ATTACHED / DETACHED
 */
class DmsSignalReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val isUserUnlocked = userManager?.isUserUnlocked ?: true

        // During Direct Boot (before first unlock), credential-encrypted storage is locked;
        // store boot restart marker in Device Protected Storage for evaluation upon unlock.
        if (action == Intent.ACTION_LOCKED_BOOT_COMPLETED || !isUserUnlocked) {
            DmsPreferencesRepository(context.applicationContext)
                .recordDirectBootEvent(SignalType.UNEXPECTED_RESTART.code)
            return
        }

        val app = context.applicationContext as? DmsApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    Intent.ACTION_BOOT_COMPLETED -> {
                        app.monitoringCoordinator.handleLiveSignal(
                            SignalEvent(
                                type = SignalType.UNEXPECTED_RESTART,
                                detail = "Device completed boot sequence"
                            )
                        )
                        SecurityMonitorWorker.schedulePeriodic(context)
                    }

                    Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                        val enabled = intent.getBooleanExtra("state", MonitoringCoordinator.isAirplaneModeEnabled(context))
                        app.monitoringCoordinator.handleLiveSignal(
                            SignalEvent(
                                type = if (enabled) SignalType.AIRPLANE_MODE_ON else SignalType.AIRPLANE_MODE_OFF,
                                detail = if (enabled) "Airplane mode toggled ON" else "Airplane mode toggled OFF"
                            )
                        )
                    }

                    Intent.ACTION_POWER_CONNECTED -> {
                        val classified = MonitoringCoordinator.classifyPowerConnection(context)
                        app.monitoringCoordinator.handleLiveSignal(
                            SignalEvent(
                                type = classified,
                                detail = if (classified == SignalType.USB_CHARGING_ONLY) {
                                    "Wall/AC/wireless charger attached"
                                } else {
                                    "USB power/data interface attached"
                                }
                            )
                        )
                    }

                    Intent.ACTION_POWER_DISCONNECTED,
                    UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                        app.monitoringCoordinator.handleLiveSignal(
                            SignalEvent(
                                type = SignalType.USB_DISCONNECTED,
                                detail = "External power/USB interface removed"
                            )
                        )
                    }

                    UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                        val policy = app.preferences.getPolicySnapshot()
                        val devices = UsbHidGuard.scanConnectedHardware(context, policy.trustedUsbDeviceIds)
                        val spoof = devices.firstOrNull { it.threatClass == UsbHidThreatClass.COMPOSITE_AUDIO_HID_SPOOF }
                        val untrustedHid = devices.firstOrNull { it.threatClass == UsbHidThreatClass.UNTRUSTED_HID_KEYBOARD }
                        val allBenignAudioOrTrusted = devices.isNotEmpty() && devices.all {
                            it.threatClass == UsbHidThreatClass.BENIGN_AUDIO || it.threatClass == UsbHidThreatClass.TRUSTED_HARDWARE
                        }

                        when {
                            spoof != null -> {
                                app.monitoringCoordinator.handleLiveSignal(
                                    SignalEvent(
                                        type = SignalType.BADUSB_COMPOSITE_SPOOF,
                                        detail = "USB ${spoof.deviceIdKey} (${spoof.interfaceSummary})"
                                    )
                                )
                            }
                            untrustedHid != null -> {
                                app.monitoringCoordinator.handleLiveSignal(
                                    SignalEvent(
                                        type = SignalType.BADUSB_UNTRUSTED_HID,
                                        detail = "HID ${untrustedHid.deviceIdKey} (${untrustedHid.interfaceSummary})"
                                    )
                                )
                            }
                            allBenignAudioOrTrusted -> {
                                // Normal audio-only USB-C headphones or user-allowlisted hardware:
                                // intentionally do not trigger false-positive USB data lockdowns.
                            }
                            else -> {
                                app.monitoringCoordinator.handleLiveSignal(
                                    SignalEvent(
                                        type = SignalType.USB_DATA_CONNECTED,
                                        detail = "USB peripheral/data device attached"
                                    )
                                )
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
