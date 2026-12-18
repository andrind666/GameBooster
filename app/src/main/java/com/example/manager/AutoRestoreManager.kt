package com.example.manager

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import com.example.data.db.GameSessionEntity
import com.example.data.prefs.BoosterPreferences
import com.example.data.repository.BoosterRepository
import com.example.service.GameSessionService
import com.example.vpn.VPNManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AutoRestoreManager(
    private val context: Context,
    private val preferences: BoosterPreferences,
    private val repository: BoosterRepository,
    private val vpnManager: VPNManager,
    private val performanceMonitor: PerformanceMonitor
) {

    suspend fun restoreAfterGaming(
        activeGamePackage: String?,
        activeGameName: String?,
        profileName: String,
        blockedAppsCount: Int,
        sessionStartTimeMs: Long
    ) = withContext(Dispatchers.IO) {
        val packetsBlocked = vpnManager.vpnStatus.value.blockedPacketsCount

        // 1. Stop local VPN filtering -> normal internet restored for all apps
        vpnManager.stopLocalVpn()

        // 2. Restore previous DND state if we changed it and permission is granted
        val recovery = preferences.getRecoveryState()
        restoreDndIfNeeded(recovery.savedDndFilter)

        // 3. Stop session monitor foreground service
        stopSessionService()

        // 4. Save gaming session statistics if a real session occurred
        val now = System.currentTimeMillis()
        val effectiveStart = if (sessionStartTimeMs > 0L) sessionStartTimeMs else recovery.activeSessionStartMs
        if (effectiveStart > 0L && now >= effectiveStart) {
            val durationSec = ((now - effectiveStart) / 1000L).coerceAtLeast(1L)
            val (avgRam, peakRam, startBatt) = performanceMonitor.getSessionStatsSummary()
            val endSnap = performanceMonitor.collectOnce()
            repository.recordSession(
                GameSessionEntity(
                    gamePackageName = activeGamePackage ?: recovery.activeGamePackage,
                    gameName = activeGameName ?: activeGamePackage ?: "General Gaming",
                    profileName = profileName,
                    startTimeMs = effectiveStart,
                    endTimeMs = now,
                    durationSeconds = durationSec,
                    avgRamUsedMb = avgRam,
                    peakRamUsedMb = peakRam,
                    startBatteryPercent = startBatt,
                    endBatteryPercent = endSnap.batteryPercent,
                    blockedAppsCount = blockedAppsCount,
                    blockedPacketsCount = packetsBlocked
                )
            )
        }

        // 5. Clear persisted recovery marker
        preferences.clearActiveSessionMarker()
    }

    /**
     * Runs on Application startup so even if the app/service was killed mid-session,
     * lingering VPN or DND state is safely restored.
     */
    suspend fun restoreIfInterrupted() = withContext(Dispatchers.IO) {
        val recovery = preferences.getRecoveryState()
        if (!recovery.wasBoostActive) return@withContext

        if (!vpnManager.vpnStatus.value.isConnected) {
            vpnManager.stopLocalVpn()
            restoreDndIfNeeded(recovery.savedDndFilter)
            stopSessionService()

            if (recovery.activeSessionStartMs > 0L) {
                val now = System.currentTimeMillis()
                val durationSec = ((now - recovery.activeSessionStartMs) / 1000L).coerceAtLeast(1L)
                val snap = performanceMonitor.collectOnce()
                val profile = repository.getProfileById(recovery.activeProfileId)
                repository.recordSession(
                    GameSessionEntity(
                        gamePackageName = recovery.activeGamePackage,
                        gameName = recovery.activeGamePackage ?: "Recovered Session",
                        profileName = profile?.name ?: "BALANCED MODE",
                        startTimeMs = recovery.activeSessionStartMs,
                        endTimeMs = now,
                        durationSeconds = durationSec,
                        avgRamUsedMb = snap.usedRamMb,
                        peakRamUsedMb = snap.usedRamMb,
                        startBatteryPercent = snap.batteryPercent,
                        endBatteryPercent = snap.batteryPercent,
                        blockedAppsCount = 0,
                        blockedPacketsCount = 0L
                    )
                )
            }
            preferences.clearActiveSessionMarker()
        }
    }

    private fun restoreDndIfNeeded(savedFilter: Int) {
        if (savedFilter < 0) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.isNotificationPolicyAccessGranted) {
            try {
                nm.setInterruptionFilter(savedFilter)
            } catch (_: SecurityException) {
            }
        }
    }

    private fun stopSessionService() {
        try {
            context.stopService(Intent(context, GameSessionService::class.java))
        } catch (_: Exception) {
        }
    }
}
