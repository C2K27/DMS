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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.screens.BackupRecoveryScreen
import io.github.c2k27.dms.ui.screens.ProtectionScreen
import io.github.c2k27.dms.ui.screens.SettingsScreen
import io.github.c2k27.dms.ui.screens.SimulationScreen
import io.github.c2k27.dms.ui.screens.VaultScreen
import io.github.c2k27.dms.ui.theme.DmsBackground
import io.github.c2k27.dms.ui.theme.DmsHairline
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSurface
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsSurfaceRecessed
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

@OptIn(ExperimentalMaterial3Api::class)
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DmsBackground)
            .onPreviewKeyEvent { keyEvent -> onHardwareKeyEvent(keyEvent.nativeKeyEvent) }
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = DmsBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = DmsSurfaceElevated,
                        contentColor = DmsTextPrimary,
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            topBar = {
                Column(modifier = Modifier.background(DmsBackground)) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = DmsBackground,
                            titleContentColor = DmsTextPrimary,
                            navigationIconContentColor = DmsTextPrimary,
                            actionIconContentColor = DmsTextSecondary
                        ),
                        navigationIcon = {
                            if (isSecondaryScreen) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier.testTag("topbar_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_navigate_back)
                                    )
                                }
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (!isSecondaryScreen) {
                                    DmsLogoMark(size = 26.dp)
                                }
                                Text(
                                    text = topTitle,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isSecondaryScreen) 18.sp else 19.sp,
                                    letterSpacing = (-0.3).sp,
                                    color = DmsTextPrimary
                                )
                            }
                        },
                        actions = {
                            if (!isSecondaryScreen) {
                                StatusBadge(
                                    text = status.code,
                                    tone = statusTone,
                                    modifier = Modifier.padding(end = 16.dp)
                                )
                            }
                        }
                    )
                    HorizontalDivider(thickness = 0.75.dp, color = DmsHairline)
                }
            },
            bottomBar = {
                if (!useNavigationRail && !isSecondaryScreen) {
                    Column(modifier = Modifier.background(DmsSurfaceRecessed)) {
                        HorizontalDivider(thickness = 0.75.dp, color = DmsHairline)
                        NavigationBar(
                            containerColor = DmsSurfaceRecessed,
                            contentColor = DmsTextPrimary,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            PRIMARY_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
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
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = DmsTextPrimary,
                                        selectedTextColor = DmsTextPrimary,
                                        indicatorColor = DmsSurfaceElevated,
                                        unselectedIconColor = DmsTextMuted,
                                        unselectedTextColor = DmsTextMuted
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail && !isSecondaryScreen) {
                    NavigationRail(
                        containerColor = DmsSurfaceRecessed,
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
                                    indicatorColor = DmsSurfaceElevated,
                                    unselectedIconColor = DmsTextMuted,
                                    unselectedTextColor = DmsTextMuted
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                    VerticalDivider(thickness = 0.75.dp, color = DmsHairline)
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

                        composable(DmsRoutes.BACKUP) {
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

                        composable(DmsRoutes.SIMULATION) {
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

        if (state.policy.hideInAppSwitcherEnabled && (isLifecyclePaused || !isWindowFocused)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DmsPureBlack)
                    .testTag("privacy_recents_curtain"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DmsLogoMark(size = 56.dp)
                    Spacer(modifier = Modifier.height(16.dp))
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
