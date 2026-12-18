package com.example.data.model

import android.graphics.Bitmap

enum class AppCategory(val displayName: String) {
    SOCIAL_MEDIA("Social Media"),
    MESSAGING("Messaging"),
    ENTERTAINMENT("Entertainment"),
    BROWSER("Browser"),
    GAMES("Games"),
    OTHER("Other Applications")
}

enum class VpnBlockMode(val displayName: String, val description: String) {
    BLACKLIST(
        displayName = "Blacklist Mode",
        description = "Block selected apps only; all other apps keep direct internet."
    ),
    WHITELIST(
        displayName = "Whitelist Mode",
        description = "Allow selected game & exceptions only; block all other eligible user apps."
    )
}

enum class ProfileModeType(val title: String, val subtitle: String) {
    BALANCED("BALANCED MODE", "Moderate filtering • 3s telemetry • Optional DND"),
    PERFORMANCE("PERFORMANCE MODE", "Full blocklist • 2s telemetry • Priority DND"),
    EXTREME("EXTREME MODE", "Strict firewall • 1s telemetry • Total DND silence")
}

enum class NetworkStatusType(val label: String) {
    WIFI("Wi-Fi Connected"),
    CELLULAR("Mobile Data"),
    ETHERNET("Ethernet"),
    OFFLINE("Offline"),
    OTHER("Connected")
}

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val isSystemApp: Boolean,
    val isBlocked: Boolean,
    val isException: Boolean,
    val isRegisteredGame: Boolean,
    val iconBitmap: Bitmap? = null
)

data class DeviceMetrics(
    val totalRamMb: Long = 0L,
    val availableRamMb: Long = 0L,
    val usedRamMb: Long = 0L,
    val ramUsagePercent: Int = 0,
    val isLowMemory: Boolean = false,
    val cpuUsagePercent: Int? = null,
    val cpuMaxFreqMhz: Int? = null,
    val temperatureCelsius: Float? = null,
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val networkStatus: NetworkStatusType = NetworkStatusType.OFFLINE,
    val ramHistory: List<Float> = emptyList(),
    val lastUpdatedMs: Long = 0L
)

data class VpnStatus(
    val isConnected: Boolean = false,
    val activeMode: VpnBlockMode = VpnBlockMode.BLACKLIST,
    val blockedPackagesCount: Int = 0,
    val blockedPacketsCount: Long = 0L,
    val allowedGamePackage: String? = null,
    val lastError: String? = null
)

data class GamingModeState(
    val isActive: Boolean = false,
    val activeGamePackage: String? = null,
    val activeGameName: String? = null,
    val activeProfileId: Long = 1L,
    val activeProfileName: String = "BALANCED MODE",
    val sessionStartTimeMs: Long = 0L,
    val sessionDurationSeconds: Long = 0L,
    val dndApplied: Boolean = false,
    val autoDetected: Boolean = false,
    val statusMessage: String = "Standby • Ready to optimize"
)

data class RunningAppInfo(
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val importanceLabel: String,
    val lastUsedMinutesAgo: Long?,
    val memoryPssMb: Int?,
    val canCloseBackground: Boolean,
    val isSystemCritical: Boolean
)

data class PermissionReadiness(
    val hasVpnPermission: Boolean = false,
    val hasDndPermission: Boolean = false,
    val hasUsageStatsPermission: Boolean = false,
    val hasAccessibilityEnabled: Boolean = false,
    val hasNotificationPermission: Boolean = true
)
