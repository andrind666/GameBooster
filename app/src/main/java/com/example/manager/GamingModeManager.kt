package com.example.manager

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.model.GamingModeState
import com.example.data.model.VpnBlockMode
import com.example.data.prefs.BoosterPreferences
import com.example.data.repository.BoosterRepository
import com.example.service.GameSessionService
import com.example.vpn.VPNManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GamingModeManager(
    private val context: Context,
    private val preferences: BoosterPreferences,
    private val repository: BoosterRepository,
    private val appBlockingManager: AppBlockingManager,
    private val vpnManager: VPNManager,
    private val performanceMonitor: PerformanceMonitor,
    private val autoRestoreManager: AutoRestoreManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var lastBlockedCount: Int = 0

    private val _gamingState = MutableStateFlow(GamingModeState())
    val gamingState: StateFlow<GamingModeState> = _gamingState.asStateFlow()

    fun hasDndPermission(): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    suspend fun activateGamingMode(
        gamePackageOverride: String? = null,
        autoDetected: Boolean = false
    ): GamingModeState {
        val settings = preferences.getSettingsOnce()
        val profile = repository.getProfileById(settings.activeProfileId)
        val profileName = profile?.name ?: "BALANCED MODE"
        val effectiveGamePkg = gamePackageOverride ?: settings.selectedGamePackage ?: profile?.preferredGamePackage
        val installedApps = repository.getCurrentInstalledAppsSnapshot()
        val rules = repository.getAllRulesOnce()

        val gameName = effectiveGamePkg?.let { pkg ->
            installedApps.firstOrNull { it.packageName == pkg }?.appName
                ?: rules.firstOrNull { it.packageName == pkg }?.appName
                ?: pkg
        }

        // 1. Capture & Apply Do Not Disturb if configured and granted
        var savedDndFilter = -1
        var dndApplied = false
        val shouldApplyDnd = settings.dndEnabledOnBoost && (profile?.enableDnd ?: true)
        if (shouldApplyDnd && hasDndPermission()) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm != null) {
                savedDndFilter = nm.currentInterruptionFilter
                val targetFilter = if (profile?.allowPriorityCallsInDnd != false) {
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY
                } else {
                    NotificationManager.INTERRUPTION_FILTER_NONE
                }
                try {
                    nm.setInterruptionFilter(targetFilter)
                    dndApplied = true
                } catch (_: SecurityException) {
                }
            }
        }

        // 2. Resolve and apply local VPN network blocking rules
        val blockMode = profile?.blockMode?.let {
            runCatching { VpnBlockMode.valueOf(it) }.getOrNull()
        } ?: settings.vpnBlockMode

        val blockedPackages = if (settings.vpnEnabledOnBoost && (profile?.enableVpnBlocking ?: true)) {
            appBlockingManager.computeBlockedPackages(
                mode = blockMode,
                installedApps = installedApps,
                rules = rules,
                activeGamePackage = effectiveGamePkg
            )
        } else {
            emptyList()
        }
        lastBlockedCount = blockedPackages.size

        val vpnStarted = if (blockedPackages.isNotEmpty() && vpnManager.hasVpnPermission()) {
            vpnManager.startLocalVpn(
                blockedPackages = blockedPackages,
                mode = blockMode,
                allowedGamePackage = effectiveGamePkg
            )
        } else {
            false
        }

        // 3. Start performance monitoring at profile frequency
        val intervalMs = profile?.monitoringIntervalMs ?: 2000L
        performanceMonitor.resetSessionStats()
        performanceMonitor.startMonitoring(intervalMs)

        val startTime = System.currentTimeMillis()
        preferences.saveActiveSessionMarker(
            savedDndFilter = savedDndFilter,
            sessionStartMs = startTime,
            gamePackage = effectiveGamePkg
        )

        // 4. Start Foreground Session Service if persistent notification is enabled
        if (settings.persistentNotificationEnabled) {
            val serviceIntent = Intent(context, GameSessionService::class.java).apply {
                action = GameSessionService.ACTION_START
                putExtra(GameSessionService.EXTRA_GAME_NAME, gameName ?: "General Gaming")
                putExtra(GameSessionService.EXTRA_PROFILE_NAME, profileName)
            }
            try {
                ContextCompat.startForegroundService(context, serviceIntent)
            } catch (_: Exception) {
            }
        }

        val statusSummary = buildString {
            append(if (autoDetected) "Auto-Boost Active" else "Gaming Mode Active")
            if (vpnStarted) append(" • Firewall (${blockedPackages.size} blocked)")
            if (dndApplied) append(" • DND On")
        }

        val newState = GamingModeState(
            isActive = true,
            activeGamePackage = effectiveGamePkg,
            activeGameName = gameName,
            activeProfileId = settings.activeProfileId,
            activeProfileName = profileName,
            sessionStartTimeMs = startTime,
            sessionDurationSeconds = 0L,
            dndApplied = dndApplied,
            autoDetected = autoDetected,
            statusMessage = statusSummary
        )
        _gamingState.value = newState
        startSessionTicker(startTime)
        return newState
    }

    suspend fun deactivateGamingMode() {
        val current = _gamingState.value
        timerJob?.cancel()
        timerJob = null

        autoRestoreManager.restoreAfterGaming(
            activeGamePackage = current.activeGamePackage,
            activeGameName = current.activeGameName,
            profileName = current.activeProfileName,
            blockedAppsCount = lastBlockedCount,
            sessionStartTimeMs = current.sessionStartTimeMs
        )

        // Revert monitoring back to normal foreground UI frequency
        performanceMonitor.updateInterval(3000L)

        _gamingState.value = GamingModeState(
            isActive = false,
            activeProfileId = current.activeProfileId,
            activeProfileName = current.activeProfileName,
            statusMessage = "Restored • Normal network & DND active"
        )
    }

    suspend fun applyNewVpnRulesIfActive() {
        val current = _gamingState.value
        if (!current.isActive) return
        val settings = preferences.getSettingsOnce()
        val profile = repository.getProfileById(settings.activeProfileId)
        val blockMode = profile?.blockMode?.let {
            runCatching { VpnBlockMode.valueOf(it) }.getOrNull()
        } ?: settings.vpnBlockMode

        val blocked = if (settings.vpnEnabledOnBoost && (profile?.enableVpnBlocking ?: true)) {
            appBlockingManager.computeBlockedPackages(
                mode = blockMode,
                installedApps = repository.getCurrentInstalledAppsSnapshot(),
                rules = repository.getAllRulesOnce(),
                activeGamePackage = current.activeGamePackage
            )
        } else {
            emptyList()
        }
        lastBlockedCount = blocked.size
        if (blocked.isEmpty()) {
            vpnManager.stopLocalVpn()
        } else if (vpnManager.hasVpnPermission()) {
            vpnManager.startLocalVpn(blocked, blockMode, current.activeGamePackage)
        }
    }

    private fun startSessionTicker(startTimeMs: Long) {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                val elapsed = ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(0L)
                _gamingState.update { it.copy(sessionDurationSeconds = elapsed) }
                delay(1000L)
            }
        }
    }
}
