package com.example

import android.app.Application
import android.content.Context
import com.example.data.db.AppDatabase
import com.example.data.prefs.BoosterPreferences
import com.example.data.repository.BoosterRepository
import com.example.manager.AppBlockingManager
import com.example.manager.AutoRestoreManager
import com.example.manager.BackgroundOptimizer
import com.example.manager.GameDetectionManager
import com.example.manager.GamingModeManager
import com.example.manager.PerformanceMonitor
import com.example.vpn.VPNManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val preferences: BoosterPreferences = BoosterPreferences(appContext)
    val repository: BoosterRepository = BoosterRepository(appContext, database.boosterDao())
    val vpnManager: VPNManager = VPNManager(appContext)
    val appBlockingManager: AppBlockingManager = AppBlockingManager(appContext)
    val performanceMonitor: PerformanceMonitor = PerformanceMonitor(appContext)
    val backgroundOptimizer: BackgroundOptimizer = BackgroundOptimizer(appContext, repository)
    val autoRestoreManager: AutoRestoreManager = AutoRestoreManager(
        context = appContext,
        preferences = preferences,
        repository = repository,
        vpnManager = vpnManager,
        performanceMonitor = performanceMonitor
    )
    val gamingModeManager: GamingModeManager = GamingModeManager(
        context = appContext,
        preferences = preferences,
        repository = repository,
        appBlockingManager = appBlockingManager,
        vpnManager = vpnManager,
        performanceMonitor = performanceMonitor,
        autoRestoreManager = autoRestoreManager
    )
    val gameDetectionManager: GameDetectionManager = GameDetectionManager(
        context = appContext,
        preferences = preferences,
        repository = repository,
        gamingModeManager = gamingModeManager,
        backgroundOptimizer = backgroundOptimizer
    )
}

class BoosterApplication : Application() {

    lateinit var appContainer: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)

        appScope.launch {
            appContainer.repository.ensureDefaultProfiles()
            appContainer.autoRestoreManager.restoreIfInterrupted()
            appContainer.gameDetectionManager.startUsageStatsWatcherIfPermitted()
        }
    }
}
