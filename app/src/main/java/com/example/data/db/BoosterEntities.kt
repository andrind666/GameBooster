package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AppCategory
import com.example.data.model.ProfileModeType
import com.example.data.model.VpnBlockMode

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val categoryName: String = AppCategory.OTHER.name,
    val isBlocked: Boolean = false,
    val isException: Boolean = false,
    val isRegisteredGame: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "gaming_profiles")
data class GamingProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val modeType: String = ProfileModeType.BALANCED.name,
    val blockMode: String = VpnBlockMode.BLACKLIST.name,
    val enableVpnBlocking: Boolean = true,
    val enableDnd: Boolean = true,
    val allowPriorityCallsInDnd: Boolean = true,
    val monitoringIntervalMs: Long = 2000L,
    val autoDetectEnabled: Boolean = true,
    val preferredGamePackage: String? = null,
    val description: String = ""
)

@Entity(tableName = "game_sessions")
data class GameSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gamePackageName: String?,
    val gameName: String,
    val profileName: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationSeconds: Long,
    val avgRamUsedMb: Long,
    val peakRamUsedMb: Long,
    val startBatteryPercent: Int,
    val endBatteryPercent: Int,
    val blockedAppsCount: Int,
    val blockedPacketsCount: Long
)
