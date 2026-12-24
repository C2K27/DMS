package io.github.c2k27.dms.core.monitor

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.c2k27.dms.DmsApplication
import io.github.c2k27.dms.R
import io.github.c2k27.dms.core.protection.ProtectionEngine
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Permitted Foreground Service (foregroundServiceType = specialUse) for real-time local
 * offline monitoring of connectivity transitions, USB data states, ADB setting changes,
 * and active protection timer checks.
 */
class DmsMonitoringService : Service() {

    companion object {
        private const val NOTIFICATION_ID = 4101
        private const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"

        fun start(context: Context) {
            val intent = Intent(context, DmsMonitoringService::class.java)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // Gracefully degrade to WorkManager if OS restricts background FGS start
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DmsMonitoringService::class.java))
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var adbObserver: ContentObserver? = null
    private var dynamicReceiver: BroadcastReceiver? = null
    private var lastAdbState: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as DmsApplication
        app.protectionEngine.ensureNotificationChannels()

        val notification = NotificationCompat.Builder(this, ProtectionEngine.CHANNEL_MONITOR)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notification_monitor_title))
            .setContentText(getString(R.string.notification_monitor_body))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            stopSelf()
            return
        }

        lastAdbState = MonitoringCoordinator.isAdbEnabled(this)
        registerDynamicObservers(app)
        startTimerLoop(app)
    }

    private fun registerDynamicObservers(app: DmsApplication) {
        // 1. ConnectivityManager callback for offline connectivity changes / drops
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                serviceScope.launch {
                    app.monitoringCoordinator.handleLiveSignal(
                        SignalEvent(
                            type = SignalType.NETWORK_DISCONNECTED,
                            detail = "Active network transport lost"
                        )
                    )
                }
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                // Passive tracking only; avoids noisy logging on routine cellular handoffs
            }
        }
        try {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        } catch (_: Exception) {
        }

        // 2. USB_STATE + AIRPLANE_MODE dynamic receiver
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    ACTION_USB_STATE -> {
                        val connected = intent.getBooleanExtra("connected", false)
                        val configured = intent.getBooleanExtra("configured", false)
                        val adbFunc = intent.getBooleanExtra("adb", false)
                        val mtpFunc = intent.getBooleanExtra("mtp", false)
                        val ptpFunc = intent.getBooleanExtra("ptp", false)
                        val rndisFunc = intent.getBooleanExtra("rndis", false)

                        val isDataLink = connected && (configured || adbFunc || mtpFunc || ptpFunc || rndisFunc)
                        serviceScope.launch {
                            if (isDataLink) {
                                app.monitoringCoordinator.handleLiveSignal(
                                    SignalEvent(
                                        type = SignalType.USB_DATA_CONNECTED,
                                        detail = "USB data profile active (mtp=$mtpFunc, ptp=$ptpFunc, adb=$adbFunc)"
                                    )
                                )
                            } else if (connected) {
                                app.monitoringCoordinator.handleLiveSignal(
                                    SignalEvent(
                                        type = SignalType.USB_CHARGING_ONLY,
                                        detail = "USB connected without active data interface"
                                    )
                                )
                            }
                        }
                    }

                    Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                        val enabled = intent.getBooleanExtra("state", MonitoringCoordinator.isAirplaneModeEnabled(ctx))
                        serviceScope.launch {
                            app.monitoringCoordinator.handleLiveSignal(
                                SignalEvent(
                                    type = if (enabled) SignalType.AIRPLANE_MODE_ON else SignalType.AIRPLANE_MODE_OFF,
                                    detail = if (enabled) "Airplane mode enabled" else "Airplane mode disabled"
                                )
                            )
                        }
                    }

                    Intent.ACTION_SCREEN_ON,
                    Intent.ACTION_USER_PRESENT -> {
                        serviceScope.launch {
                            app.monitoringCoordinator.drainFallbackAndGraceQueue()
                        }
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_STATE)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        dynamicReceiver = receiver

        // 3. ContentObserver for Settings.Global.ADB_ENABLED
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                val nowEnabled = MonitoringCoordinator.isAdbEnabled(this@DmsMonitoringService)
                if (nowEnabled && !lastAdbState) {
                    serviceScope.launch {
                        app.monitoringCoordinator.handleLiveSignal(
                            SignalEvent(
                                type = SignalType.ADB_ENABLED_CHANGE,
                                detail = "Settings.Global.ADB_ENABLED transitioned to 1"
                            )
                        )
                    }
                }
                lastAdbState = nowEnabled
            }
        }
        try {
            contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ADB_ENABLED),
                false,
                observer
            )
            adbObserver = observer
        } catch (_: Exception) {
        }
    }

    private fun startTimerLoop(app: DmsApplication) {
        serviceScope.launch {
            var tickCounter = 0
            while (isActive) {
                val hasActiveUsbCountdown = app.monitoringCoordinator.hasActiveUsbWipeGraceOrQueue()
                if (hasActiveUsbCountdown) {
                    app.monitoringCoordinator.drainFallbackAndGraceQueue()
                    delay(1_000L)
                } else {
                    if (tickCounter % 30 == 0) {
                        app.monitoringCoordinator.evaluateTimersOffline()
                    }
                    delay(1_000L)
                }
                tickCounter++
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        networkCallback?.let {
            try {
                val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                cm.unregisterNetworkCallback(it)
            } catch (_: Exception) {
            }
        }
        dynamicReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        adbObserver?.let {
            try {
                contentResolver.unregisterContentObserver(it)
            } catch (_: Exception) {
            }
        }
        serviceScope.cancel()
        super.onDestroy()
    }
}
