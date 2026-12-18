package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.ProfileModeType
import com.example.data.model.VpnBlockMode

@Database(
    entities = [
        AppRuleEntity::class,
        GamingProfileEntity::class,
        GameSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun boosterDao(): BoosterDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ultimate_game_booster.db"
                ).build().also { INSTANCE = it }
            }
        }

        val defaultProfiles: List<GamingProfileEntity> = listOf(
            GamingProfileEntity(
                id = 1L,
                name = "BALANCED MODE",
                modeType = ProfileModeType.BALANCED.name,
                blockMode = VpnBlockMode.BLACKLIST.name,
                enableVpnBlocking = true,
                enableDnd = true,
                allowPriorityCallsInDnd = true,
                monitoringIntervalMs = 3000L,
                autoDetectEnabled = true,
                description = "Blocks selected distracting apps while keeping priority calls and moderate 3s telemetry."
            ),
            GamingProfileEntity(
                id = 2L,
                name = "PERFORMANCE MODE",
                modeType = ProfileModeType.PERFORMANCE.name,
                blockMode = VpnBlockMode.BLACKLIST.name,
                enableVpnBlocking = true,
                enableDnd = true,
                allowPriorityCallsInDnd = true,
                monitoringIntervalMs = 2000L,
                autoDetectEnabled = true,
                description = "Applies full app blocklist, activates DND, and tracks RAM/battery every 2s."
            ),
            GamingProfileEntity(
                id = 3L,
                name = "EXTREME MODE",
                modeType = ProfileModeType.EXTREME.name,
                blockMode = VpnBlockMode.WHITELIST.name,
                enableVpnBlocking = true,
                enableDnd = true,
                allowPriorityCallsInDnd = false,
                monitoringIntervalMs = 1000L,
                autoDetectEnabled = true,
                description = "Whitelist firewall allows only your active game & exceptions with total DND silence and 1s telemetry."
            )
        )
    }
}
