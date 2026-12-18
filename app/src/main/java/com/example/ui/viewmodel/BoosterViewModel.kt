package com.example.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BoosterApplication
import com.example.data.db.AppRuleEntity
import com.example.data.db.GameSessionEntity
import com.example.data.db.GamingProfileEntity
import com.example.data.model.AppCategory
import com.example.data.model.DeviceMetrics
import com.example.data.model.GamingModeState
import com.example.data.model.InstalledAppInfo
import com.example.data.model.PermissionReadiness
import com.example.data.model.RunningAppInfo
import com.example.data.model.VpnBlockMode
import com.example.data.model.VpnStatus
import com.example.data.prefs.UserSettings
import com.example.manager.OptimizationResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class RequestVpnConsent(val intent: Intent) : UiEvent
    data object RequestNotificationPermission : UiEvent
    data class LaunchIntent(val intent: Intent) : UiEvent
}

class BoosterViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as BoosterApplication).appContainer
    private val repository = container.repository
    private val preferences = container.preferences
    private val vpnManager = container.vpnManager
    private val appBlockingManager = container.appBlockingManager
    private val performanceMonitor = container.performanceMonitor
    private val backgroundOptimizer = container.backgroundOptimizer
    private val gamingModeManager = container.gamingModeManager
    private val gameDetectionManager = container.gameDetectionManager

    val settings: StateFlow<UserSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val installedApps: StateFlow<List<InstalledAppInfo>> = repository.installedAppsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profiles: StateFlow<List<GamingProfileEntity>> = repository.profilesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val registeredGames: StateFlow<List<AppRuleEntity>> = repository.registeredGamesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSessions: StateFlow<List<GameSessionEntity>> = repository.recentSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isScanningApps: StateFlow<Boolean> = repository.isScanningApps
    val metrics: StateFlow<DeviceMetrics> = performanceMonitor.metrics
    val vpnStatus: StateFlow<VpnStatus> = vpnManager.vpnStatus
    val gamingState: StateFlow<GamingModeState> = gamingModeManager.gamingState
    val lastDetectedPackage: StateFlow<String?> = gameDetectionManager.lastDetectedPackage

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<AppCategory?>(null)
    val selectedCategory: StateFlow<AppCategory?> = _selectedCategory.asStateFlow()

    private val _runningApps = MutableStateFlow<List<RunningAppInfo>>(emptyList())
    val runningApps: StateFlow<List<RunningAppInfo>> = _runningApps.asStateFlow()

    private val _isInspectingBackground = MutableStateFlow(false)
    val isInspectingBackground: StateFlow<Boolean> = _isInspectingBackground.asStateFlow()

    private val _selfMemoryMb = MutableStateFlow(0)
    val selfMemoryMb: StateFlow<Int> = _selfMemoryMb.asStateFlow()

    private val _lastOptimizationResult = MutableStateFlow<OptimizationResult?>(null)
    val lastOptimizationResult: StateFlow<OptimizationResult?> = _lastOptimizationResult.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionReadiness())
    val permissions: StateFlow<PermissionReadiness> = _permissions.asStateFlow()

    private val _uiEvents = MutableSharedFlow<UiEvent>()
    val uiEvents: SharedFlow<UiEvent> = _uiEvents.asSharedFlow()

    private var pendingBoostAfterVpnGrant = false

    val filteredApps: StateFlow<List<InstalledAppInfo>> = combine(
        installedApps,
        _searchQuery,
        _selectedCategory
    ) { apps, query, category ->
        val q = query.trim().lowercase()
        apps.filter { app ->
            val matchesCat = category == null || app.category == category
            val matchesQuery = q.isEmpty() ||
                app.appName.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshPermissions()
        performanceMonitor.startMonitoring(2500L)
        viewModelScope.launch {
            repository.ensureDefaultProfiles()
            repository.refreshInstalledApps()
            refreshBackgroundApps()
        }
    }

    fun refreshPermissions() {
        val ctx = getApplication<Application>()
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        _permissions.value = PermissionReadiness(
            hasVpnPermission = vpnManager.hasVpnPermission(),
            hasDndPermission = gamingModeManager.hasDndPermission(),
            hasUsageStatsPermission = backgroundOptimizer.hasUsageStatsPermission(),
            hasAccessibilityEnabled = gameDetectionManager.isAccessibilityServiceEnabled(),
            hasNotificationPermission = hasNotif
        )
    }

    fun onBoostButtonClicked() {
        viewModelScope.launch {
            refreshPermissions()
            if (gamingState.value.isActive) {
                gamingModeManager.deactivateGamingMode()
                _uiEvents.emit(UiEvent.ShowMessage("Gaming Mode stopped. Network & DND restored."))
                return@launch
            }

            val currentSettings = settings.value
            if (currentSettings.vpnEnabledOnBoost) {
                val prepareIntent = vpnManager.prepareVpnIntent()
                if (prepareIntent != null) {
                    pendingBoostAfterVpnGrant = true
                    _uiEvents.emit(UiEvent.RequestVpnConsent(prepareIntent))
                    return@launch
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !_permissions.value.hasNotificationPermission &&
                currentSettings.persistentNotificationEnabled
            ) {
                _uiEvents.emit(UiEvent.RequestNotificationPermission)
            }

            executeBoostActivation()
        }
    }

    fun onVpnPermissionResult(granted: Boolean) {
        refreshPermissions()
        viewModelScope.launch {
            if (granted) {
                if (pendingBoostAfterVpnGrant) {
                    pendingBoostAfterVpnGrant = false
                    executeBoostActivation()
                } else {
                    _uiEvents.emit(UiEvent.ShowMessage("Local VPN permission granted."))
                }
            } else {
                pendingBoostAfterVpnGrant = false
                // Still allow non-VPN parts or inform clearly
                _uiEvents.emit(
                    UiEvent.ShowMessage(
                        "VPN permission denied. Local firewall cannot block app traffic without VPN consent."
                    )
                )
            }
        }
    }

    fun startVpnOnly() {
        viewModelScope.launch {
            refreshPermissions()
            val prepareIntent = vpnManager.prepareVpnIntent()
            if (prepareIntent != null) {
                _uiEvents.emit(UiEvent.RequestVpnConsent(prepareIntent))
                return@launch
            }
            val currentSettings = settings.value
            val blocked = appBlockingManager.computeBlockedPackages(
                mode = currentSettings.vpnBlockMode,
                installedApps = installedApps.value,
                rules = repository.getAllRulesOnce(),
                activeGamePackage = currentSettings.selectedGamePackage
            )
            if (blocked.isEmpty()) {
                _uiEvents.emit(
                    UiEvent.ShowMessage("No blocked apps targeted. Select apps in App Manager first.")
                )
            } else {
                vpnManager.startLocalVpn(
                    blockedPackages = blocked,
                    mode = currentSettings.vpnBlockMode,
                    allowedGamePackage = currentSettings.selectedGamePackage
                )
                _uiEvents.emit(
                    UiEvent.ShowMessage("Local VPN firewall active (${blocked.size} app(s) blocked).")
                )
            }
        }
    }

    fun stopVpnOnly() {
        vpnManager.stopLocalVpn()
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShowMessage("Local VPN firewall stopped. Normal access restored."))
        }
    }

    private suspend fun executeBoostActivation() {
        val state = gamingModeManager.activateGamingMode()
        _uiEvents.emit(UiEvent.ShowMessage(state.statusMessage))
    }

    // App Manager actions
    fun refreshInstalledApps() {
        viewModelScope.launch {
            repository.refreshInstalledApps()
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: AppCategory?) {
        _selectedCategory.value = category
    }

    fun toggleAppBlocked(app: InstalledAppInfo, blocked: Boolean) {
        viewModelScope.launch {
            repository.setAppBlocked(app, blocked)
            gamingModeManager.applyNewVpnRulesIfActive()
        }
    }

    fun toggleAppException(app: InstalledAppInfo, exception: Boolean) {
        viewModelScope.launch {
            repository.setAppException(app, exception)
            gamingModeManager.applyNewVpnRulesIfActive()
        }
    }

    fun toggleRegisteredGame(app: InstalledAppInfo, registered: Boolean) {
        viewModelScope.launch {
            repository.setRegisteredGame(app, registered)
            if (!registered && settings.value.selectedGamePackage == app.packageName) {
                preferences.setSelectedGamePackage(null)
            }
            gamingModeManager.applyNewVpnRulesIfActive()
        }
    }

    fun selectAllEligibleApps() {
        viewModelScope.launch {
            val eligible = filteredApps.value.filter {
                !it.isSystemApp && !it.isRegisteredGame && !it.isException
            }
            repository.bulkUpdateBlocked(eligible, blocked = true)
            gamingModeManager.applyNewVpnRulesIfActive()
            _uiEvents.emit(UiEvent.ShowMessage("Selected ${eligible.size} eligible app(s) for blocking."))
        }
    }

    fun deselectAllApps() {
        viewModelScope.launch {
            repository.bulkUpdateBlocked(installedApps.value, blocked = false)
            gamingModeManager.applyNewVpnRulesIfActive()
            _uiEvents.emit(UiEvent.ShowMessage("Cleared all blocked apps."))
        }
    }

    fun saveBlockingPreferences() {
        viewModelScope.launch {
            val snapshot = installedApps.value.map { app ->
                AppRuleEntity(
                    packageName = app.packageName,
                    appName = app.appName,
                    categoryName = app.category.name,
                    isBlocked = app.isBlocked,
                    isException = app.isException,
                    isRegisteredGame = app.isRegisteredGame
                )
            }
            repository.saveAppRules(snapshot)
            gamingModeManager.applyNewVpnRulesIfActive()
            _uiEvents.emit(UiEvent.ShowMessage("Blocking preferences saved."))
        }
    }

    fun setVpnBlockMode(mode: VpnBlockMode) {
        viewModelScope.launch {
            preferences.setVpnBlockMode(mode)
            gamingModeManager.applyNewVpnRulesIfActive()
        }
    }

    // Profile & Game Actions
    fun selectActiveProfile(profileId: Long) {
        viewModelScope.launch {
            preferences.setActiveProfileId(profileId)
            val profile = repository.getProfileById(profileId)
            if (profile != null) {
                runCatching { VpnBlockMode.valueOf(profile.blockMode) }.getOrNull()?.let {
                    preferences.setVpnBlockMode(it)
                }
                if (gamingState.value.isActive) {
                    performanceMonitor.updateInterval(profile.monitoringIntervalMs)
                    gamingModeManager.applyNewVpnRulesIfActive()
                }
            }
        }
    }

    fun updateProfile(profile: GamingProfileEntity) {
        viewModelScope.launch {
            repository.updateProfile(profile)
            if (settings.value.activeProfileId == profile.id && gamingState.value.isActive) {
                performanceMonitor.updateInterval(profile.monitoringIntervalMs)
                gamingModeManager.applyNewVpnRulesIfActive()
            }
            _uiEvents.emit(UiEvent.ShowMessage("${profile.name} updated."))
        }
    }

    fun selectActiveGame(packageName: String?) {
        viewModelScope.launch {
            preferences.setSelectedGamePackage(packageName)
            gamingModeManager.applyNewVpnRulesIfActive()
        }
    }

    fun launchRegisteredGame(packageName: String) {
        viewModelScope.launch {
            refreshPermissions()
            if (settings.value.vpnEnabledOnBoost && !_permissions.value.hasVpnPermission) {
                preferences.setSelectedGamePackage(packageName)
                val prepareIntent = vpnManager.prepareVpnIntent()
                if (prepareIntent != null) {
                    _uiEvents.emit(UiEvent.RequestVpnConsent(prepareIntent))
                    return@launch
                }
            }
            val launched = gameDetectionManager.launchGameAndBoost(packageName)
            if (!launched) {
                _uiEvents.emit(UiEvent.ShowMessage("Unable to launch package: $packageName"))
            }
        }
    }

    // Background Optimizer Actions
    fun refreshBackgroundApps() {
        viewModelScope.launch {
            _isInspectingBackground.value = true
            _selfMemoryMb.value = backgroundOptimizer.getSelfMemoryMb()
            _runningApps.value = backgroundOptimizer.inspectBackgroundApps(
                gamingState.value.activeGamePackage ?: settings.value.selectedGamePackage
            )
            _isInspectingBackground.value = false
        }
    }

    fun closeSingleBackgroundApp(app: RunningAppInfo) {
        viewModelScope.launch {
            val ok = backgroundOptimizer.closeEligibleBackgroundApp(app.packageName)
            refreshBackgroundApps()
            performanceMonitor.collectOnce()
            _uiEvents.emit(
                UiEvent.ShowMessage(
                    if (ok) "Requested background cleanup for ${app.appName}."
                    else "Cannot close protected or system process."
                )
            )
        }
    }

    fun optimizeSafeBackgroundAll() {
        viewModelScope.launch {
            val res = backgroundOptimizer.optimizeSafeBackground(
                eligibleApps = _runningApps.value,
                activeGamePackage = gamingState.value.activeGamePackage ?: settings.value.selectedGamePackage
            )
            _lastOptimizationResult.value = res
            refreshBackgroundApps()
            performanceMonitor.collectOnce()
            _uiEvents.emit(UiEvent.ShowMessage(res.message))
        }
    }

    fun openAppSystemSettings(packageName: String) {
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.LaunchIntent(backgroundOptimizer.buildAppSettingsIntent(packageName)))
        }
    }

    // Settings Actions
    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { preferences.setDarkThemeEnabled(enabled) }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch {
            preferences.setLanguageCode(code)
            _uiEvents.emit(UiEvent.ShowMessage("Language set to ${languageLabel(code)}"))
        }
    }

    fun setAutoGamingMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoGamingModeEnabled(enabled)
            if (enabled) {
                gameDetectionManager.startUsageStatsWatcherIfPermitted()
            } else {
                gameDetectionManager.stopUsageStatsWatcher()
            }
        }
    }

    fun setAutoRestoreOnExit(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoRestoreOnExit(enabled) }
    }

    fun setVpnEnabledOnBoost(enabled: Boolean) {
        viewModelScope.launch { preferences.setVpnEnabledOnBoost(enabled) }
    }

    fun setDndEnabledOnBoost(enabled: Boolean) {
        viewModelScope.launch { preferences.setDndEnabledOnBoost(enabled) }
    }

    fun setPersistentNotification(enabled: Boolean) {
        viewModelScope.launch { preferences.setPersistentNotificationEnabled(enabled) }
    }

    fun clearSessions() {
        viewModelScope.launch {
            repository.clearSessionHistory()
            _uiEvents.emit(UiEvent.ShowMessage("Session history cleared."))
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (!gamingState.value.isActive) {
            performanceMonitor.stopMonitoring()
        }
    }

    companion object {
        fun languageLabel(code: String): String = when (code) {
            "id" -> "Bahasa Indonesia"
            "es" -> "Español"
            else -> "English"
        }
    }
}
