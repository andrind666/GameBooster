package com.example.manager

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils
import com.example.data.prefs.BoosterPreferences
import com.example.data.repository.BoosterRepository
import com.example.service.GameAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GameDetectionManager(
    private val context: Context,
    private val preferences: BoosterPreferences,
    private val repository: BoosterRepository,
    private val gamingModeManager: GamingModeManager,
    private val backgroundOptimizer: BackgroundOptimizer
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null

    private val _lastDetectedPackage = MutableStateFlow<String?>(null)
    val lastDetectedPackage: StateFlow<String?> = _lastDetectedPackage.asStateFlow()

    fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(context, GameAccessibilityService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun hasUsageStatsAccess(): Boolean = backgroundOptimizer.hasUsageStatsPermission()

    fun startUsageStatsWatcherIfPermitted() {
        if (pollingJob?.isActive == true) return
        if (!hasUsageStatsAccess()) return
        pollingJob = scope.launch {
            while (isActive) {
                val settings = preferences.getSettingsOnce()
                if (settings.autoGamingModeEnabled) {
                    val fgPkg = queryForegroundPackageFromUsageStats()
                    if (!fgPkg.isNullOrBlank()) {
                        onForegroundPackageDetected(fgPkg)
                    }
                }
                delay(2500L)
            }
        }
    }

    fun stopUsageStatsWatcher() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun onAccessibilityWindowChanged(packageName: String) {
        scope.launch {
            onForegroundPackageDetected(packageName)
        }
    }

    suspend fun onForegroundPackageDetected(packageName: String) {
        if (packageName == context.packageName || IGNORED_SYSTEM_UI_PACKAGES.contains(packageName)) {
            return
        }
        _lastDetectedPackage.value = packageName

        val settings = preferences.getSettingsOnce()
        if (!settings.autoGamingModeEnabled) return

        val registeredGames = repository.getRegisteredGamesOnce().map { it.packageName }.toSet()
        val currentState = gamingModeManager.gamingState.value

        if (packageName in registeredGames) {
            if (!currentState.isActive || currentState.activeGamePackage != packageName) {
                gamingModeManager.activateGamingMode(
                    gamePackageOverride = packageName,
                    autoDetected = true
                )
            }
        } else if (currentState.isActive && currentState.autoDetected && settings.autoRestoreOnExit) {
            // Only auto-restore when user clearly switches to another real non-system app or launcher
            if (!AppBlockingManager.isSystemCriticalPackage(packageName)) {
                gamingModeManager.deactivateGamingMode()
            }
        }
    }

    fun launchGameAndBoost(packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        scope.launch {
            gamingModeManager.activateGamingMode(
                gamePackageOverride = packageName,
                autoDetected = false
            )
            context.startActivity(launchIntent)
        }
        return true
    }

    private fun queryForegroundPackageFromUsageStats(): String? {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return null
            val end = System.currentTimeMillis()
            val begin = end - 10_000L
            val events = usm.queryEvents(begin, end) ?: return null
            val event = UsageEvents.Event()
            var lastPkg: String? = null
            var lastTs = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                @Suppress("DEPRECATION")
                val isForegroundEvent =
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                        event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                if (isForegroundEvent && event.timeStamp >= lastTs) {
                    lastTs = event.timeStamp
                    lastPkg = event.packageName
                }
            }
            lastPkg
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private val IGNORED_SYSTEM_UI_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.android.inputmethod.latin"
        )
    }
}
