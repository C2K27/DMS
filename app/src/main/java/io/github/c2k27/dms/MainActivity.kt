package io.github.c2k27.dms

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.IntentCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.c2k27.dms.core.crypto.BiometricAuthHelper
import io.github.c2k27.dms.core.monitor.DmsMonitoringService
import io.github.c2k27.dms.core.monitor.KeystrokeBurstDetector
import io.github.c2k27.dms.core.monitor.UsbHidGuard
import io.github.c2k27.dms.core.storage.ProtectionStatus
import io.github.c2k27.dms.ui.DmsViewModel
import io.github.c2k27.dms.ui.PendingShareItem
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsLogoMark
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.screens.BackupRecoveryScreen
import io.github.c2k27.dms.ui.screens.DashboardScreen
import io.github.c2k27.dms.ui.screens.MonitoringScreen
import io.github.c2k27.dms.ui.screens.SettingsScreen
import io.github.c2k27.dms.ui.screens.SimulationScreen
import io.github.c2k27.dms.ui.screens.TimersScreen
import io.github.c2k27.dms.ui.screens.VaultScreen
import io.github.c2k27.dms.ui.theme.DmsBackground
import io.github.c2k27.dms.ui.theme.DmsBorder
import io.github.c2k27.dms.ui.theme.DmsHairline
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSurface
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.DmsTheme
import io.github.c2k27.dms.ui.theme.IbmPlexMonoFontFamily
import io.github.c2k27.dms.ui.theme.IbmPlexSansFontFamily
import io.github.c2k27.dms.ui.theme.SpaceGroteskFontFamily

object DmsRoutes {
    const val DASHBOARD = "dashboard"
    const val VAULT = "vault"
    const val MONITORING = "monitoring"
    const val TIMERS = "timers"
    const val BACKUP = "backup_recovery"
    const val SIMULATION = "simulation_testing"
    const val SETTINGS = "settings_limitations"
}

private data class DmsBottomTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PRIMARY_TABS = listOf(
    DmsBottomTab(DmsRoutes.DASHBOARD, R.string.nav_dashboard, Icons.Filled.Shield, Icons.Outlined.Shield, "nav_tab_dashboard"),
    DmsBottomTab(DmsRoutes.VAULT, R.string.nav_vault, Icons.Filled.Lock, Icons.Outlined.Lock, "nav_tab_vault"),
    DmsBottomTab(DmsRoutes.MONITORING, R.string.nav_monitoring, Icons.Filled.Sensors, Icons.Outlined.Sensors, "nav_tab_monitoring"),
    DmsBottomTab(DmsRoutes.TIMERS, R.string.nav_timers, Icons.Filled.Timer, Icons.Outlined.Timer, "nav_tab_timers")
)

class MainActivity : FragmentActivity() {

    private val dmsViewModel: DmsViewModel by viewModels()
    private val keystrokeBurstDetector = KeystrokeBurstDetector()
    private val isWindowFocusedState = mutableStateOf(true)
    private val pendingOpenVaultRouteState = mutableStateOf(false)

    private var inputManager: InputManager? = null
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
        // Enforce FLAG_SECURE + Recents privacy by default until policy state updates them
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }

        inputManager = getSystemService(Context.INPUT_SERVICE) as? InputManager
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

    /**
     * Hardware keystroke-burst interceptor (Rubber Ducky / BadUSB guard).
     * Strictly inspects physical external hardware keyboards (`deviceId > 0`, non-virtual);
     * normal software keyboards and human typing speeds are never affected.
     */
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
                            return true // Swallow automated injected keystroke immediately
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
            // Clear action so orientation changes do not re-enqueue the same intent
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
    val currentRoute = backStackEntry?.destination?.route ?: DmsRoutes.DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }
    var overflowExpanded by remember { mutableStateOf(false) }
    var isLifecyclePaused by remember { mutableStateOf(false) }

    val isSecondaryScreen = currentRoute in setOf(
        DmsRoutes.BACKUP,
        DmsRoutes.SIMULATION,
        DmsRoutes.SETTINGS
    )

    // Clear volatile RAM photo/PDF/note viewer buffers and decoy session if app backgrounds,
    // and track ON_PAUSE/ON_RESUME for the immediate OLED app-switcher privacy curtain.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> isLifecyclePaused = true
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> isLifecyclePaused = false
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    isLifecyclePaused = true
                    viewModel.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Sync split Screen Privacy & App-Switcher Recents flags dynamically
    LaunchedEffect(state.policy.blockScreenshotsEnabled, state.policy.hideInAppSwitcherEnabled) {
        onUpdateScreenPrivacy(
            state.policy.blockScreenshotsEnabled,
            state.policy.hideInAppSwitcherEnabled
        )
    }

    // Navigate directly to Vault when launched via Share-to-DMS
    LaunchedEffect(openVaultRequested) {
        if (openVaultRequested) {
            navController.navigate(DmsRoutes.VAULT) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            onOpenVaultRequestHandled()
        }
    }

    // Request POST_NOTIFICATIONS on Android 13+ when monitoring is enabled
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

    // Show transient status snackbars
    LaunchedEffect(state.statusBannerMessage) {
        state.statusBannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusMessage()
        }
    }

    // Handle temporary decrypted file preview handoff
    LaunchedEffect(state.pendingPreviewUri) {
        state.pendingPreviewUri?.let { (uri, mime) ->
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                activity.startActivity(Intent.createChooser(intent, "Open Temporary Decrypted Copy"))
            } catch (_: Exception) {
                snackbarHostState.showSnackbar("No viewer app installed for $mime.")
            }
            viewModel.consumePreviewUri()
        }
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSecurityAssessment()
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

    val topTitle = when (currentRoute) {
        DmsRoutes.BACKUP -> stringResource(R.string.menu_backup_recovery)
        DmsRoutes.SIMULATION -> stringResource(R.string.menu_simulation)
        DmsRoutes.SETTINGS -> stringResource(R.string.menu_settings)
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
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                    )
                }
            },
            topBar = {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.background(DmsBackground)
                ) {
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
                                    DmsLogoMark(size = 24.dp)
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
                                StatusBadge(text = status.code, tone = statusTone)
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Box {
                                IconButton(
                                    onClick = { overflowExpanded = true },
                                    modifier = Modifier.testTag("topbar_overflow_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = stringResource(R.string.cd_overflow_menu)
                                    )
                                }
                                DropdownMenu(
                                    expanded = overflowExpanded,
                                    onDismissRequest = { overflowExpanded = false },
                                    modifier = Modifier
                                        .background(DmsSurfaceElevated)
                                        .border(0.75.dp, DmsBorder)
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(R.string.menu_backup_recovery),
                                                color = DmsTextPrimary,
                                                fontFamily = IbmPlexSansFontFamily,
                                                fontSize = 14.sp
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Outlined.Backup, contentDescription = null, tint = DmsTextSecondary) },
                                        onClick = {
                                            overflowExpanded = false
                                            navController.navigate(DmsRoutes.BACKUP) { launchSingleTop = true }
                                        },
                                        modifier = Modifier.testTag("menu_item_backup")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(R.string.menu_simulation),
                                                color = DmsTextPrimary,
                                                fontFamily = IbmPlexSansFontFamily,
                                                fontSize = 14.sp
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Outlined.Science, contentDescription = null, tint = DmsTextSecondary) },
                                        onClick = {
                                            overflowExpanded = false
                                            navController.navigate(DmsRoutes.SIMULATION) { launchSingleTop = true }
                                        },
                                        modifier = Modifier.testTag("menu_item_simulation")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(R.string.menu_settings),
                                                color = DmsTextPrimary,
                                                fontFamily = IbmPlexSansFontFamily,
                                                fontSize = 14.sp
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null, tint = DmsTextSecondary) },
                                        onClick = {
                                            overflowExpanded = false
                                            navController.navigate(DmsRoutes.SETTINGS) { launchSingleTop = true }
                                        },
                                        modifier = Modifier.testTag("menu_item_settings")
                                    )
                                }
                            }
                        }
                    )
                    HorizontalDivider(thickness = 0.75.dp, color = DmsHairline)
                }
            },
            bottomBar = {
                if (!useNavigationRail && !isSecondaryScreen) {
                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier.background(DmsSurface)
                    ) {
                        HorizontalDivider(thickness = 0.75.dp, color = DmsHairline)
                        NavigationBar(
                            containerColor = DmsSurface,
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
                                            fontSize = 11.sp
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
                        containerColor = DmsSurface,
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
                                        fontSize = 11.sp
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
                        startDestination = DmsRoutes.DASHBOARD,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .fillMaxHeight()
                    ) {
                        composable(DmsRoutes.DASHBOARD) {
                            DashboardScreen(
                                state = state,
                                onLockNow = { viewModel.lockVaultNow() },
                                onAcknowledgeAttention = { viewModel.clearAttentionState() },
                                onPanicTapLevel1 = { viewModel.triggerPanicTapLevel1() },
                                onPanicCryptographicErase = { viewModel.triggerVaultCryptographicErasure("PANIC_HOLD_CONFIRMED") },
                                onResetInactivityClock = { viewModel.resetInactivityClockNow() },
                                onTogglePanicOption = { key, enabled ->
                                    viewModel.updatePolicy { cfg ->
                                        when (key) {
                                            "lock" -> cfg.copy(panicTapLockVault = enabled)
                                            "clipboard" -> cfg.copy(panicTapClearClipboard = enabled)
                                            "temp" -> cfg.copy(panicTapClearTempData = enabled)
                                            "previews" -> cfg.copy(panicTapHidePreviews = enabled)
                                            "screen" -> cfg.copy(panicTapLockDeviceScreen = enabled)
                                            else -> cfg
                                        }
                                    }
                                },
                                onOpenBackupScreen = {
                                    navController.navigate(DmsRoutes.BACKUP) { launchSingleTop = true }
                                },
                                onOpenVaultTab = { navigateToTab(DmsRoutes.VAULT) }
                            )
                        }

                        composable(DmsRoutes.VAULT) {
                            VaultScreen(
                                state = state,
                                onConfigurePin = { viewModel.configurePin(it) },
                                onUnlockWithPin = { viewModel.unlockWithPin(it) },
                                onRequestBiometricUnlock = {
                                    BiometricAuthHelper.authenticate(
                                        activity = activity,
                                        title = "Unlock DMS Vault",
                                        subtitle = "Authenticate locally to establish a vault session",
                                        onSuccess = { viewModel.onBiometricAuthSucceeded() },
                                        onError = { viewModel.onBiometricAuthFailed(it) },
                                        onFallbackToPin = { /* PIN input remains visible */ }
                                    )
                                },
                                onLockVault = { viewModel.lockVaultNow() },
                                onImportUri = { viewModel.importFileIntoVault(it) },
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
                                onPreviewItem = { viewModel.openVaultItem(it) },
                                onCloseViewer = { viewModel.closeSecureViewer() },
                                onSaveNote = { existing, title, body -> viewModel.saveEncryptedNote(existing, title, body) },
                                onExportDecryptedItem = { item, uri -> viewModel.exportDecryptedCopy(item, uri) },
                                onEraseSingleItem = { viewModel.eraseSingleVaultFile(it) },
                                onEraseEntireVault = { viewModel.triggerVaultCryptographicErasure("VAULT_MANUAL_FULL_ERASE") }
                            )
                        }

                        composable(DmsRoutes.MONITORING) {
                            MonitoringScreen(
                                state = state,
                                onUpdatePolicy = { viewModel.updatePolicy(it) },
                                onToggleAirplaneResponse = { viewModel.toggleAirplaneResponse(it) },
                                onRefreshAssessment = { viewModel.refreshSecurityAssessment() },
                                onTrustUsbDevice = { viewModel.trustUsbDevice(it) },
                                onRevokeTrustedUsbDevice = { viewModel.revokeTrustedUsbDevice(it) }
                            )
                        }

                        composable(DmsRoutes.TIMERS) {
                            TimersScreen(
                                state = state,
                                onUpdatePolicy = { viewModel.updatePolicy(it) },
                                onResetInactivityClock = { viewModel.resetInactivityClockNow() }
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

                        composable(DmsRoutes.SETTINGS) {
                            SettingsScreen(
                                state = state,
                                onUpdatePolicy = { viewModel.updatePolicy(it) },
                                onConfigurePin = { viewModel.configurePin(it) },
                                onConfigureDuressPin = { pin, mode -> viewModel.configureDuressPin(pin, mode) },
                                onUpdateDuressMode = { viewModel.updateDuressActionMode(it) },
                                onRemoveDuressPin = { viewModel.removeDuressPin() },
                                onRequestDeviceAdmin = {
                                    val app = activity.application as DmsApplication
                                    deviceAdminLauncher.launch(app.protectionEngine.createEnableDeviceAdminIntent())
                                },
                                onExecuteAuthorizedDeviceWipe = { token ->
                                    viewModel.triggerAuthorizedDeviceWipe(token)
                                },
                                onRotateMasterKey = { viewModel.rotateVaultMasterKey() }
                            )
                        }
                    }
                }
            }
        }

        // OLED App-Switcher / Focus-Loss Privacy Curtain (covers entire window across Android 8.0-16)
        if (state.policy.hideInAppSwitcherEnabled && (isLifecyclePaused || !isWindowFocused)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DmsPureBlack)
                    .testTag("privacy_recents_curtain"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DmsLogoMark(size = 48.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "DMS",
                        color = DmsTextPrimary,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = (-0.3).sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "PROTECTED SESSION",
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
