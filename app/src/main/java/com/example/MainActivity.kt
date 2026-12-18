package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.AppManagerScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GameProfileScreen
import com.example.ui.screens.PerformanceScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.UltimateGameBoosterTheme
import com.example.ui.viewmodel.BoosterViewModel
import com.example.ui.viewmodel.UiEvent
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_APPS = "apps"
const val ROUTE_PROFILES = "profiles"
const val ROUTE_MONITOR = "monitor"
const val ROUTE_SETTINGS = "settings"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_TABS = listOf(
    NavTab(ROUTE_DASHBOARD, R.string.nav_dashboard, Icons.Filled.Bolt, Icons.Outlined.Bolt, "nav_dashboard"),
    NavTab(ROUTE_APPS, R.string.nav_apps, Icons.Filled.Apps, Icons.Outlined.Apps, "nav_apps"),
    NavTab(ROUTE_PROFILES, R.string.nav_profiles, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_profiles"),
    NavTab(ROUTE_MONITOR, R.string.nav_monitor, Icons.Filled.Speed, Icons.Outlined.Speed, "nav_monitor"),
    NavTab(ROUTE_SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UltimateGameBoosterApp()
        }
    }
}

@Composable
fun UltimateGameBoosterApp(
    viewModel: BoosterViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val navController = rememberNavController()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val filteredApps by viewModel.filteredApps.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val registeredGames by viewModel.registeredGames.collectAsStateWithLifecycle()
    val recentSessions by viewModel.recentSessions.collectAsStateWithLifecycle()
    val isScanningApps by viewModel.isScanningApps.collectAsStateWithLifecycle()
    val metrics by viewModel.metrics.collectAsStateWithLifecycle()
    val vpnStatus by viewModel.vpnStatus.collectAsStateWithLifecycle()
    val gamingState by viewModel.gamingState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val runningApps by viewModel.runningApps.collectAsStateWithLifecycle()
    val isInspectingBg by viewModel.isInspectingBackground.collectAsStateWithLifecycle()
    val selfMemoryMb by viewModel.selfMemoryMb.collectAsStateWithLifecycle()
    val lastOptimization by viewModel.lastOptimizationResult.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val lastDetectedPackage by viewModel.lastDetectedPackage.collectAsStateWithLifecycle()

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onVpnPermissionResult(result.resultCode == Activity.RESULT_OK)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshPermissions()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(event.message)
                    }
                }
                is UiEvent.RequestVpnConsent -> {
                    try {
                        vpnPermissionLauncher.launch(event.intent)
                    } catch (_: Exception) {
                        snackbarHostState.showSnackbar("Unable to open VPN permission dialog on this device.")
                    }
                }
                UiEvent.RequestNotificationPermission -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                is UiEvent.LaunchIntent -> {
                    try {
                        context.startActivity(event.intent)
                    } catch (_: Exception) {
                        snackbarHostState.showSnackbar("Settings screen unavailable on this device.")
                    }
                }
            }
        }
    }

    fun openSystemSettings(action: String) {
        try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Could not open system settings screen.")
            }
        }
    }

    fun navigateToRoute(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    UltimateGameBoosterTheme(darkTheme = settings.darkThemeEnabled) {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NAV_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToRoute(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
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
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NAV_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToRoute(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_DASHBOARD
                        ) {
                            composable(ROUTE_DASHBOARD) {
                                DashboardScreen(
                                    metrics = metrics,
                                    vpnStatus = vpnStatus,
                                    gamingState = gamingState,
                                    settings = settings,
                                    profiles = profiles,
                                    registeredGames = registeredGames,
                                    permissions = permissions,
                                    blockedRulesCount = installedApps.count { it.isBlocked },
                                    onBoostClick = viewModel::onBoostButtonClicked,
                                    onToggleVpnOnly = {
                                        if (vpnStatus.isConnected) viewModel.stopVpnOnly()
                                        else viewModel.startVpnOnly()
                                    },
                                    onSelectGame = viewModel::selectActiveGame,
                                    onSelectProfile = viewModel::selectActiveProfile,
                                    onRequestDndSettings = {
                                        openSystemSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                    },
                                    onNavigateToApps = { navigateToRoute(ROUTE_APPS) },
                                    onNavigateToProfiles = { navigateToRoute(ROUTE_PROFILES) }
                                )
                            }

                            composable(ROUTE_APPS) {
                                AppManagerScreen(
                                    apps = filteredApps,
                                    allAppsCount = installedApps.size,
                                    searchQuery = searchQuery,
                                    selectedCategory = selectedCategory,
                                    vpnBlockMode = settings.vpnBlockMode,
                                    isScanning = isScanningApps,
                                    onSearchChange = viewModel::setSearchQuery,
                                    onCategorySelect = viewModel::setSelectedCategory,
                                    onModeChange = viewModel::setVpnBlockMode,
                                    onToggleBlocked = viewModel::toggleAppBlocked,
                                    onToggleException = viewModel::toggleAppException,
                                    onSelectAllEligible = viewModel::selectAllEligibleApps,
                                    onDeselectAll = viewModel::deselectAllApps,
                                    onSavePreferences = viewModel::saveBlockingPreferences,
                                    onRefreshApps = viewModel::refreshInstalledApps
                                )
                            }

                            composable(ROUTE_PROFILES) {
                                GameProfileScreen(
                                    profiles = profiles,
                                    installedApps = installedApps,
                                    registeredGames = registeredGames,
                                    settings = settings,
                                    permissions = permissions,
                                    lastDetectedPackage = lastDetectedPackage,
                                    onSelectProfile = viewModel::selectActiveProfile,
                                    onUpdateProfile = viewModel::updateProfile,
                                    onToggleRegisteredGame = viewModel::toggleRegisteredGame,
                                    onLaunchGame = viewModel::launchRegisteredGame,
                                    onToggleAutoGamingMode = viewModel::setAutoGamingMode,
                                    onOpenAccessibilitySettings = {
                                        openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    },
                                    onOpenUsageAccessSettings = {
                                        openSystemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                    }
                                )
                            }

                            composable(ROUTE_MONITOR) {
                                PerformanceScreen(
                                    metrics = metrics,
                                    gamingState = gamingState,
                                    runningApps = runningApps,
                                    recentSessions = recentSessions,
                                    selfMemoryMb = selfMemoryMb,
                                    lastOptimization = lastOptimization,
                                    permissions = permissions,
                                    isInspecting = isInspectingBg,
                                    onRefreshBackground = viewModel::refreshBackgroundApps,
                                    onOptimizeSafeAll = viewModel::optimizeSafeBackgroundAll,
                                    onCloseSingleApp = viewModel::closeSingleBackgroundApp,
                                    onOpenAppSettings = viewModel::openAppSystemSettings,
                                    onOpenUsageAccessSettings = {
                                        openSystemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                    },
                                    onClearSessions = viewModel::clearSessions
                                )
                            }

                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    settings = settings,
                                    permissions = permissions,
                                    onSetDarkTheme = viewModel::setDarkTheme,
                                    onSetLanguage = viewModel::setLanguageCode,
                                    onSetAutoGamingMode = viewModel::setAutoGamingMode,
                                    onSetAutoRestoreOnExit = viewModel::setAutoRestoreOnExit,
                                    onSetVpnOnBoost = viewModel::setVpnEnabledOnBoost,
                                    onSetVpnMode = viewModel::setVpnBlockMode,
                                    onSetDndOnBoost = viewModel::setDndEnabledOnBoost,
                                    onSetPersistentNotification = viewModel::setPersistentNotification,
                                    onOpenDndSettings = {
                                        openSystemSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                    },
                                    onOpenBatterySettings = {
                                        openSystemSettings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    },
                                    onOpenAppSettings = {
                                        viewModel.openAppSystemSettings(context.packageName)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
