package io.github.c2k27.dms

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.c2k27.dms.core.crypto.BiometricAuthHelper
import io.github.c2k27.dms.core.monitor.DmsMonitoringService
import io.github.c2k27.dms.core.monitor.KeystrokeBurstDetector
import io.github.c2k27.dms.core.monitor.UsbHidGuard
import io.github.c2k27.dms.core.protection.DuressShakeDetector
import io.github.c2k27.dms.core.storage.ProtectionStatus
import io.github.c2k27.dms.ui.DmsViewModel
import io.github.c2k27.dms.ui.PendingShareItem
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsLogoMark
import io.github.c2k27.dms.ui.components.SpatialBackdrop
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.components.spatialGlass
import io.github.c2k27.dms.ui.components.spatialPressScale
import io.github.c2k27.dms.ui.screens.BackupRecoveryScreen
import io.github.c2k27.dms.ui.screens.ProtectionScreen
import io.github.c2k27.dms.ui.screens.SettingsScreen
import io.github.c2k27.dms.ui.screens.SimulationScreen
import io.github.c2k27.dms.ui.screens.VaultScreen
import io.github.c2k27.dms.ui.theme.DmsGlassBarBg
import io.github.c2k27.dms.ui.theme.DmsGlassDockBg
import io.github.c2k27.dms.ui.theme.DmsGlassRimSoft
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.DmsTheme
import io.github.c2k27.dms.ui.theme.IbmPlexMonoFontFamily
import io.github.c2k27.dms.ui.theme.IbmPlexSansFontFamily
import io.github.c2k27.dms.ui.theme.SpaceGroteskFontFamily

object DmsRoutes {
    const val VAULT = "vault"
    const val PROTECTION = "protection"
    const val SETTINGS = "settings"
    const val BACKUP = "backup_recovery"
    const val SIMULATION = "simulation_testing"
}

private data class DmsBottomTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PRIMARY_TABS = listOf(
    DmsBottomTab(DmsRoutes.VAULT, R.string.nav_vault, Icons.Filled.Lock, Icons.Outlined.Lock, "nav_tab_vault"),
    DmsBottomTab(DmsRoutes.PROTECTION, R.string.nav_protection, Icons.Filled.Shield, Icons.Outlined.Shield, "nav_tab_protection"),
    DmsBottomTab(DmsRoutes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_tab_settings")
)

class MainActivity : FragmentActivity() {

    private val dmsViewModel: DmsViewModel by viewModels()
    private val keystrokeBurstDetector = KeystrokeBurstDetector()
    private val duressShakeDetector = DuressShakeDetector()
    private val isWindowFocusedState = mutableStateOf(true)
    private val pendingOpenVaultRouteState = mutableStateOf(false)

    private var inputManager: InputManager? = null
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null

    private val shakeSensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val ui = dmsViewModel.uiState.value

            if (!ui.policy.duressShakeGestureEnabled ||
                ui.isDuressGestureDryRunActive ||
                ui.sessionActive
            ) {
                duressShakeDetector.reset()
                return
            }
            val triggered = duressShakeDetector.recordAcceleration(
                ax = event.values[0],
                ay = event.values[1],
                az = event.values[2],
                timestampMillis = SystemClock.elapsedRealtime()
            )
            if (triggered) {
                dmsViewModel.armShakeSecondGate()
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val inputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            val device = inputManager?.getInputDevice(deviceId) ?: return
            val trusted = dmsViewModel.uiState.value.policy.trustedUsbDeviceIds
            val inspected = UsbHidGuard.inspectInputDevice(device, trusted)
            if (inspected != null) {
                dmsViewModel.onExternalHardwareKeyboardAttached(
                    deviceIdKey = inspected.deviceIdKey,
                    label = inspected.label
                )
            } else {
                dmsViewModel.refreshConnectedHardware()
            }
        }

        override fun onInputDeviceRemoved(deviceId: Int) {
            keystrokeBurstDetector.reset()
            dmsViewModel.refreshConnectedHardware()
        }

        override fun onInputDeviceChanged(deviceId: Int) {
            dmsViewModel.refreshConnectedHardware()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }

        inputManager = getSystemService(Context.INPUT_SERVICE) as? InputManager
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        handleIncomingShareIntent(intent)

        setContent {
            DmsTheme {
                DmsRootApp(
                    activity = this,
                    viewModel = dmsViewModel,
                    isWindowFocused = isWindowFocusedState.value,
                    openVaultRequested = pendingOpenVaultRouteState.value,
                    onOpenVaultRequestHandled = { pendingOpenVaultRouteState.value = false },
                    onHardwareKeyEvent = { nativeEvent -> handleHardwareKeyEvent(nativeEvent) },
                    onUpdateScreenPrivacy = { blockScreenshots, hideInAppSwitcher ->
                        if (blockScreenshots) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            setRecentsScreenshotEnabled(!hideInAppSwitcher)
                        }
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        try {
            inputManager?.registerInputDeviceListener(inputDeviceListener, null)
        } catch (_: Exception) {
        }
        dmsViewModel.refreshConnectedHardware()
    }

    override fun onResume() {
        super.onResume()
        val sensor = accelerometer
        if (sensor != null) {
            try {
                sensorManager?.registerListener(
                    shakeSensorListener,
                    sensor,
                    SensorManager.SENSOR_DELAY_GAME
                )
            } catch (_: Exception) {
            }
        }
    }

    override fun onPause() {
        super.onPause()
        try {
            sensorManager?.unregisterListener(shakeSensorListener)
        } catch (_: Exception) {
        }
        duressShakeDetector.reset()
        dmsViewModel.clearShakeSecondGate()
    }

    override fun onStop() {
        super.onStop()
        try {
            inputManager?.unregisterInputDeviceListener(inputDeviceListener)
        } catch (_: Exception) {
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        isWindowFocusedState.value = hasFocus
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && handleHardwareKeyEvent(event)) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun handleHardwareKeyEvent(event: KeyEvent): Boolean {
        val policy = dmsViewModel.uiState.value.policy
        if (policy.badUsbGuardEnabled &&
            event.action == KeyEvent.ACTION_DOWN &&
            event.deviceId > 0
        ) {
            val device = event.device ?: return false
            val isExternalKeyboard = !device.isVirtual &&
                (device.sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
            if (isExternalKeyboard) {
                val deviceKey = UsbHidGuard.formatInputDeviceKey(
                    device.vendorId,
                    device.productId,
                    device.descriptor
                )
                if (!policy.trustedUsbDeviceIds.contains(deviceKey)) {
                    val burstDetected = keystrokeBurstDetector.recordHardwareKeyDown(
                        timestampMillis = event.eventTime,
                        deviceId = event.deviceId
                    )
                    if (burstDetected) {
                        dmsViewModel.onHardwareKeystrokeBurstDetected(deviceKey)
                        if (policy.badUsbAutoLockEnabled) {
                            return true
                        }
                    }
                }
            }
        }
        return false
    }

    private fun handleIncomingShareIntent(incoming: Intent?) {
        if (incoming == null) return
        val action = incoming.action ?: return
        val items = mutableListOf<PendingShareItem>()
        when (action) {
            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(incoming, Intent.EXTRA_STREAM, Uri::class.java)
                val sharedText = incoming.getStringExtra(Intent.EXTRA_TEXT)
                val subject = incoming.getStringExtra(Intent.EXTRA_SUBJECT)?.takeIf { it.isNotBlank() }
                    ?: "Shared Note"
                if (streamUri != null) {
                    val mime = incoming.type ?: contentResolver.getType(streamUri) ?: "application/octet-stream"
                    items.add(PendingShareItem.SharedUri(streamUri, mime))
                } else if (!sharedText.isNullOrBlank()) {
                    items.add(PendingShareItem.SharedText(subject, sharedText))
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = IntentCompat.getParcelableArrayListExtra(incoming, Intent.EXTRA_STREAM, Uri::class.java)
                uris?.forEach { uri ->
                    val mime = contentResolver.getType(uri) ?: incoming.type ?: "application/octet-stream"
                    items.add(PendingShareItem.SharedUri(uri, mime))
                }
            }
        }
        if (items.isNotEmpty()) {
            dmsViewModel.enqueueSharedItems(items)
            pendingOpenVaultRouteState.value = true
            incoming.action = Intent.ACTION_MAIN
        }
    }
}

@Composable
private fun DmsRootApp(
    activity: FragmentActivity,
    viewModel: DmsViewModel,
    isWindowFocused: Boolean,
    openVaultRequested: Boolean,
    onOpenVaultRequestHandled: () -> Unit,
    onHardwareKeyEvent: (KeyEvent) -> Boolean,
    onUpdateScreenPrivacy: (blockScreenshots: Boolean, hideInAppSwitcher: Boolean) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DmsRoutes.VAULT
    val snackbarHostState = remember { SnackbarHostState() }
    var isLifecyclePaused by remember { mutableStateOf(false) }

    val isSecondaryScreen = currentRoute in setOf(
        DmsRoutes.BACKUP,
        DmsRoutes.SIMULATION
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> isLifecyclePaused = true
                Lifecycle.Event.ON_RESUME -> {
                    isLifecyclePaused = false
                    viewModel.onAppResumed()
                }
                Lifecycle.Event.ON_STOP -> {
                    isLifecyclePaused = true
                    viewModel.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.policy.blockScreenshotsEnabled, state.policy.hideInAppSwitcherEnabled) {
        onUpdateScreenPrivacy(
            state.policy.blockScreenshotsEnabled,
            state.policy.hideInAppSwitcherEnabled
        )
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(openVaultRequested) {
        if (openVaultRequested) {
            navigateToTab(DmsRoutes.VAULT)
            onOpenVaultRequestHandled()
        }
    }

    LaunchedEffect(state.stealthOpenVaultNonce) {
        if (state.stealthOpenVaultNonce > 0L) {
            snackbarHostState.currentSnackbarData?.dismiss()
            navController.navigate(DmsRoutes.VAULT) {
                popUpTo(navController.graph.findStartDestination().id) {
                    inclusive = false
                }
                launchSingleTop = true
            }
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (state.policy.monitoringServiceEnabled) {
            DmsMonitoringService.start(activity)
        }
    }

    LaunchedEffect(state.policy.monitoringServiceEnabled) {
        if (state.policy.monitoringServiceEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    activity,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    DmsMonitoringService.start(activity)
                } else {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                DmsMonitoringService.start(activity)
            }
        }
    }

    LaunchedEffect(state.statusBannerMessage) {
        state.statusBannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusMessage()
        }
    }

    LaunchedEffect(state.pendingPreviewUri) {
        state.pendingPreviewUri?.let { (uri, mime) ->
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                activity.startActivity(Intent.createChooser(intent, "Open File"))
            } catch (_: Exception) {
                snackbarHostState.showSnackbar("No app installed to open this file type.")
            }
            viewModel.consumePreviewUri()
        }
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSecurityAssessment()
    }

    val topTitle = when (currentRoute) {
        DmsRoutes.BACKUP -> stringResource(R.string.menu_backup_recovery)
        DmsRoutes.SIMULATION -> stringResource(R.string.menu_simulation)
        else -> "DMS"
    }

    val status = state.policy.effectiveProtectionStatus
    val statusTone = when (status) {
        ProtectionStatus.ARMED -> BadgeTone.EMERALD
        ProtectionStatus.LOCKED -> BadgeTone.AMBER
        ProtectionStatus.ATTENTION -> BadgeTone.CRIMSON
    }
    val showPrivacyCurtain = state.policy.hideInAppSwitcherEnabled && (isLifecyclePaused || !isWindowFocused)
    val contentBlurModifier = if (showPrivacyCurtain && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(radius = 22.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
    } else {
        Modifier
    }

    SpatialBackdrop(
        status = status,
        modifier = Modifier.onPreviewKeyEvent { keyEvent -> onHardwareKeyEvent(keyEvent.nativeKeyEvent) }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .then(contentBlurModifier)
        ) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = DmsSurfaceElevated,
                            contentColor = DmsTextPrimary,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                },
                topBar = {
                    FloatingGlassTopBar(
                        title = topTitle,
                        isSecondaryScreen = isSecondaryScreen,
                        statusCode = status.code,
                        statusTone = statusTone,
                        onBack = { navController.popBackStack() }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail && !isSecondaryScreen) {
                        FloatingGlassBottomDock(
                            tabs = PRIMARY_TABS,
                            currentRoute = currentRoute,
                            onSelectTab = { navigateToTab(it) }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail && !isSecondaryScreen) {
                        Box(
                            modifier = Modifier
                                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp)
                                .fillMaxHeight()
                                .spatialGlass(
                                    shape = RoundedCornerShape(22.dp),
                                    containerColor = DmsGlassDockBg,
                                    elevation = 16.dp
                                )
                        ) {
                            NavigationRail(
                                containerColor = Color.Transparent,
                                contentColor = DmsTextPrimary,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                PRIMARY_TABS.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                fontFamily = IbmPlexSansFontFamily,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                fontSize = 11.5.sp
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = DmsTextPrimary,
                                            selectedTextColor = DmsTextPrimary,
                                            indicatorColor = Color.White.copy(alpha = 0.14f),
                                            unselectedIconColor = DmsTextMuted,
                                            unselectedTextColor = DmsTextMuted
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = DmsRoutes.VAULT,
                            enterTransition = {
                                fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                                    scaleIn(
                                        initialScale = 0.975f,
                                        animationSpec = tween(260, easing = FastOutSlowInEasing)
                                    )
                            },
                            exitTransition = {
                                fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing)) +
                                    scaleOut(
                                        targetScale = 1.015f,
                                        animationSpec = tween(190, easing = FastOutSlowInEasing)
                                    )
                            },
                            popEnterTransition = {
                                fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                                    scaleIn(
                                        initialScale = 0.98f,
                                        animationSpec = tween(250, easing = FastOutSlowInEasing)
                                    )
                            },
                            popExitTransition = {
                                fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing)) +
                                    scaleOut(
                                        targetScale = 0.975f,
                                        animationSpec = tween(190, easing = FastOutSlowInEasing)
                                    )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .fillMaxHeight()
                        ) {
                            composable(DmsRoutes.VAULT) {
                                VaultScreen(
                                    state = state,
                                    onConfigurePin = { viewModel.configurePin(it) },
                                    onUnlockWithPin = { viewModel.unlockWithPin(it) },
                                    onRequestBiometricUnlock = {
                                        BiometricAuthHelper.authenticate(
                                            activity = activity,
                                            title = "Unlock DMS Vault",
                                            subtitle = "Verify your identity to open your private files",
                                            onSuccess = { viewModel.onBiometricAuthSucceeded() },
                                            onError = { viewModel.onBiometricAuthFailed(it) },
                                            onFallbackToPin = {}
                                        )
                                    },
                                    onStealthDuressLogoTriggered = { viewModel.triggerStealthDuressWipe() },
                                    onTryCompleteShakeSecondGate = { viewModel.tryCompleteShakeSecondGate() },
                                    onLockVault = { viewModel.lockVaultNow() },
                                    onImportUris = { viewModel.importFilesIntoVault(it) },
                                    onPrepareCameraCapture = { viewModel.preparePrivateCameraCapture() },
                                    onCameraCaptureComplete = { file, ok -> viewModel.onPrivateCameraCaptureComplete(file, ok) },
                                    onImportPendingShares = { viewModel.importPendingSharedItems() },
                                    onDiscardPendingShares = { viewModel.discardPendingSharedItems() },
                                    onNewNote = { viewModel.openNewNoteEditor() },
                                    onSearchQueryChange = { viewModel.setVaultSearchQuery(it) },
                                    onCategoryFilterChange = { viewModel.setVaultCategoryFilter(it) },
                                    onFolderFilterChange = { viewModel.setVaultFolderFilter(it) },
                                    onUpdateItemMetadata = { item, label, folder, tags ->
                                        viewModel.updateVaultItemMetadata(item, label, folder, tags)
                                    },
                                    onBulkMoveItems = { items, folder -> viewModel.bulkMoveVaultItems(items, folder) },
                                    onBulkTagItems = { items, tags -> viewModel.bulkTagVaultItems(items, tags) },
                                    onBulkEraseItems = { items -> viewModel.bulkEraseVaultItems(items) },
                                    onPreviewItem = { viewModel.openVaultItem(it) },
                                    onCloseViewer = { viewModel.closeSecureViewer() },
                                    onSaveNote = { existing, title, body -> viewModel.saveEncryptedNote(existing, title, body) },
                                    onExportDecryptedItem = { item, uri -> viewModel.exportDecryptedCopy(item, uri) },
                                    onEraseSingleItem = { viewModel.eraseSingleVaultFile(it) },
                                    onEraseEntireVault = { viewModel.triggerVaultCryptographicErasure("VAULT_MANUAL_FULL_ERASE") },
                                    onOpenBackupScreen = {
                                        navController.navigate(DmsRoutes.BACKUP) { launchSingleTop = true }
                                    },
                                    onDismissQuickSetup = { viewModel.dismissQuickSetupGuide() }
                                )
                            }

                            composable(DmsRoutes.PROTECTION) {
                                ProtectionScreen(
                                    state = state,
                                    onUpdatePolicy = { viewModel.updatePolicy(it) },
                                    onLockNow = { viewModel.lockVaultNow() },
                                    onOpenVaultTab = { navigateToTab(DmsRoutes.VAULT) },
                                    onAcknowledgeAttention = { viewModel.clearAttentionState() },
                                    onResetInactivityClock = { viewModel.resetInactivityClockNow() },
                                    onPanicTapLevel1 = { viewModel.triggerPanicTapLevel1() },
                                    onPanicCryptographicErase = { viewModel.triggerVaultCryptographicErasure("PANIC_HOLD_CONFIRMED") },
                                    onArmUsbConnectWipe = { viewModel.armUsbConnectWipe() },
                                    onDisarmUsbConnectWipe = { viewModel.disarmUsbConnectWipe() },
                                    onSetUsbWipeTarget = { viewModel.setUsbWipeTarget(it) },
                                    onSetUsbWipeGraceDelay = { viewModel.setUsbWipeGraceDelay(it) },
                                    onSetUsbWipeTrustedPortFilter = { viewModel.setUsbWipeTrustedPortFilter(it) },
                                    onRequestDeviceAdmin = {
                                        val app = activity.application as DmsApplication
                                        deviceAdminLauncher.launch(app.protectionEngine.createEnableDeviceAdminIntent())
                                    },
                                    onOpenBackupScreen = {
                                        navController.navigate(DmsRoutes.BACKUP) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(DmsRoutes.SETTINGS) {
                                SettingsScreen(
                                    state = state,
                                    onUpdatePolicy = { viewModel.updatePolicy(it) },
                                    onConfigurePin = { viewModel.configurePin(it) },
                                    onConfigureDuressPin = { pin, mode -> viewModel.configureDuressPin(pin, mode) },
                                    onUpdateDuressMode = { viewModel.updateDuressActionMode(it) },
                                    onRemoveDuressPin = { viewModel.removeDuressPin() },
                                    onSetDuressLogoTapEnabled = { viewModel.setDuressLogoTapGestureEnabled(it) },
                                    onSetDuressShakeEnabled = { viewModel.setDuressShakeGestureEnabled(it) },
                                    onSetDuressDryRunActive = { viewModel.setDuressGestureDryRunActive(it) },
                                    onArmUsbConnectWipe = { viewModel.armUsbConnectWipe() },
                                    onDisarmUsbConnectWipe = { viewModel.disarmUsbConnectWipe() },
                                    onSetUsbWipeTarget = { viewModel.setUsbWipeTarget(it) },
                                    onSetUsbWipeGraceDelay = { viewModel.setUsbWipeGraceDelay(it) },
                                    onSetUsbWipeTrustedPortFilter = { viewModel.setUsbWipeTrustedPortFilter(it) },
                                    onOpenBackupScreen = {
                                        navController.navigate(DmsRoutes.BACKUP) { launchSingleTop = true }
                                    },
                                    onOpenSimulationScreen = {
                                        navController.navigate(DmsRoutes.SIMULATION) { launchSingleTop = true }
                                    },
                                    onRefreshAssessment = { viewModel.refreshSecurityAssessment() },
                                    onTrustUsbDevice = { viewModel.trustUsbDevice(it) },
                                    onRevokeTrustedUsbDevice = { viewModel.revokeTrustedUsbDevice(it) },
                                    onRequestDeviceAdmin = {
                                        val app = activity.application as DmsApplication
                                        deviceAdminLauncher.launch(app.protectionEngine.createEnableDeviceAdminIntent())
                                    },
                                    onExecuteAuthorizedDeviceWipe = { token ->
                                        viewModel.triggerAuthorizedDeviceWipe(token)
                                    },
                                    onRotateMasterKey = { viewModel.rotateVaultMasterKey() },
                                    onSeedStarterDecoyNotes = { viewModel.seedStarterDecoyNotes() },
                                    onAddDecoyNote = { title, body, folder ->
                                        viewModel.addDecoyNoteFromSettings(title, body, folder)
                                    },
                                    onImportDecoyUris = { uris -> viewModel.importFilesIntoDecoyVault(uris) },
                                    onClearDecoyVault = { viewModel.clearDecoyVaultContents() }
                                )
                            }

                            composable(
                                route = DmsRoutes.BACKUP,
                                enterTransition = {
                                    slideInHorizontally(
                                        initialOffsetX = { it / 5 },
                                        animationSpec = tween(260, easing = FastOutSlowInEasing)
                                    ) + fadeIn(tween(220))
                                },
                                popExitTransition = {
                                    slideOutHorizontally(
                                        targetOffsetX = { it / 5 },
                                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                                    ) + fadeOut(tween(180))
                                }
                            ) {
                                BackupRecoveryScreen(
                                    state = state,
                                    onSetBackupSchedule = { s, d -> viewModel.setBackupSchedule(s, d) },
                                    onExportContainer = { uri, pw -> viewModel.exportBackupContainer(uri, pw) },
                                    onVerifyContainer = { uri -> viewModel.verifyBackupContainer(uri) },
                                    onRunRestoreTest = { uri, pw -> viewModel.runNonDestructiveRestoreTest(uri, pw) },
                                    onRestoreIntoVault = { uri, pw -> viewModel.restoreBackupIntoLiveVault(uri, pw) },
                                    onGenerateRecoveryKey = { viewModel.generateNewRecoveryKey() }
                                )
                            }

                            composable(
                                route = DmsRoutes.SIMULATION,
                                enterTransition = {
                                    slideInHorizontally(
                                        initialOffsetX = { it / 5 },
                                        animationSpec = tween(260, easing = FastOutSlowInEasing)
                                    ) + fadeIn(tween(220))
                                },
                                popExitTransition = {
                                    slideOutHorizontally(
                                        targetOffsetX = { it / 5 },
                                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                                    ) + fadeOut(tween(180))
                                }
                            ) {
                                SimulationScreen(
                                    state = state,
                                    onRunScenario = { name, signals -> viewModel.runSimulationScenario(name, signals) },
                                    onClearSimulationHistory = { viewModel.clearSimulationHistory() }
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showPrivacyCurtain,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DmsPureBlack.copy(alpha = 0.88f))
                    .testTag("privacy_recents_curtain"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .spatialGlass(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = DmsGlassDockBg,
                            elevation = 20.dp
                        )
                        .padding(horizontal = 36.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    DmsLogoMark(size = 56.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "DMS",
                        color = DmsTextPrimary,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.4).sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "OFFLINE PRIVATE VAULT",
                        color = DmsTextMuted,
                        fontFamily = IbmPlexMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingGlassTopBar(
    title: String,
    isSecondaryScreen: Boolean,
    statusCode: String,
    statusTone: BadgeTone,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .defaultMinSize(minHeight = 56.dp)
                .spatialGlass(
                    shape = RoundedCornerShape(18.dp),
                    containerColor = DmsGlassBarBg,
                    elevation = 12.dp
                )
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (isSecondaryScreen) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("topbar_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = DmsTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                } else {
                    DmsLogoMark(size = 26.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                }
                AnimatedContent(
                    targetState = title,
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    },
                    label = "topbar_title_transition"
                ) { animatedTitle ->
                    Text(
                        text = animatedTitle,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isSecondaryScreen) 17.sp else 18.5.sp,
                        letterSpacing = (-0.3).sp,
                        color = DmsTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!isSecondaryScreen) {
                Spacer(modifier = Modifier.width(10.dp))
                AnimatedContent(
                    targetState = statusCode to statusTone,
                    transitionSpec = {
                        (fadeIn(tween(220)) + scaleIn(animationSpec = tween(220), initialScale = 0.94f)) togetherWith
                            (fadeOut(tween(160)) + scaleOut(animationSpec = tween(160), targetScale = 0.96f))
                    },
                    label = "topbar_status_transition"
                ) { (code, tone) ->
                    StatusBadge(text = code, tone = tone)
                }
            }
        }
    }
}

@Composable
private fun FloatingGlassBottomDock(
    tabs: List<DmsBottomTab>,
    currentRoute: String,
    onSelectTab: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .spatialGlass(
                    shape = RoundedCornerShape(22.dp),
                    containerColor = DmsGlassDockBg,
                    elevation = 18.dp
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val interactionSource = remember { MutableInteractionSource() }
                val activeFill by animateColorAsState(
                    targetValue = if (selected) Color.White.copy(alpha = 0.13f) else Color.Transparent,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    label = "dock_tab_fill"
                )
                val activeBorder by animateColorAsState(
                    targetValue = if (selected) DmsGlassRimSoft else Color.Transparent,
                    animationSpec = tween(durationMillis = 220),
                    label = "dock_tab_border"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) DmsTextPrimary else DmsTextMuted,
                    animationSpec = tween(durationMillis = 200),
                    label = "dock_tab_tint"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.07f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "dock_tab_scale"
                )
                val label = stringResource(tab.labelRes)
                val pillShape = RoundedCornerShape(16.dp)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 52.dp)
                        .spatialPressScale(interactionSource, pressedScale = 0.96f)
                        .clip(pillShape)
                        .background(activeFill)
                        .border(0.8.dp, activeBorder, pillShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectTab(tab.route) }
                        )
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .testTag(tab.testTag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier
                            .size(21.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = label,
                        color = if (selected) DmsTextPrimary else DmsTextSecondary.copy(alpha = 0.78f),
                        fontFamily = IbmPlexSansFontFamily,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
