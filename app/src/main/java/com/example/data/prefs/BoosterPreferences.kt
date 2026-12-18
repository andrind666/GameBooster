package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.VpnBlockMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.boosterDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "booster_preferences"
)

data class UserSettings(
    val activeProfileId: Long = 1L,
    val selectedGamePackage: String? = null,
    val vpnBlockMode: VpnBlockMode = VpnBlockMode.BLACKLIST,
    val darkThemeEnabled: Boolean = true,
    val languageCode: String = "en",
    val autoGamingModeEnabled: Boolean = false,
    val autoRestoreOnExit: Boolean = true,
    val vpnEnabledOnBoost: Boolean = true,
    val dndEnabledOnBoost: Boolean = true,
    val persistentNotificationEnabled: Boolean = true
)

data class RecoveryState(
    val wasBoostActive: Boolean = false,
    val savedDndFilter: Int = -1,
    val activeSessionStartMs: Long = 0L,
    val activeGamePackage: String? = null,
    val activeProfileId: Long = 1L
)

class BoosterPreferences(private val context: Context) {

    private object Keys {
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val SELECTED_GAME_PKG = stringPreferencesKey("selected_game_pkg")
        val VPN_BLOCK_MODE = stringPreferencesKey("vpn_block_mode")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val AUTO_GAMING_MODE = booleanPreferencesKey("auto_gaming_mode")
        val AUTO_RESTORE_ON_EXIT = booleanPreferencesKey("auto_restore_on_exit")
        val VPN_ENABLED_ON_BOOST = booleanPreferencesKey("vpn_enabled_on_boost")
        val DND_ENABLED_ON_BOOST = booleanPreferencesKey("dnd_enabled_on_boost")
        val PERSISTENT_NOTIFICATION = booleanPreferencesKey("persistent_notification")

        // Auto-restore state across service/process restarts
        val WAS_BOOST_ACTIVE = booleanPreferencesKey("was_boost_active")
        val SAVED_DND_FILTER = intPreferencesKey("saved_dnd_filter")
        val ACTIVE_SESSION_START_MS = longPreferencesKey("active_session_start_ms")
        val ACTIVE_GAME_PKG_SESSION = stringPreferencesKey("active_game_pkg_session")
    }

    val settingsFlow: Flow<UserSettings> = context.boosterDataStore.data.map { prefs ->
        val modeName = prefs[Keys.VPN_BLOCK_MODE] ?: VpnBlockMode.BLACKLIST.name
        val mode = runCatching { VpnBlockMode.valueOf(modeName) }.getOrDefault(VpnBlockMode.BLACKLIST)
        UserSettings(
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID] ?: 1L,
            selectedGamePackage = prefs[Keys.SELECTED_GAME_PKG],
            vpnBlockMode = mode,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            autoGamingModeEnabled = prefs[Keys.AUTO_GAMING_MODE] ?: false,
            autoRestoreOnExit = prefs[Keys.AUTO_RESTORE_ON_EXIT] ?: true,
            vpnEnabledOnBoost = prefs[Keys.VPN_ENABLED_ON_BOOST] ?: true,
            dndEnabledOnBoost = prefs[Keys.DND_ENABLED_ON_BOOST] ?: true,
            persistentNotificationEnabled = prefs[Keys.PERSISTENT_NOTIFICATION] ?: true
        )
    }

    suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

    suspend fun setActiveProfileId(profileId: Long) {
        context.boosterDataStore.edit { it[Keys.ACTIVE_PROFILE_ID] = profileId }
    }

    suspend fun setSelectedGamePackage(packageName: String?) {
        context.boosterDataStore.edit {
            if (packageName.isNullOrBlank()) {
                it.remove(Keys.SELECTED_GAME_PKG)
            } else {
                it[Keys.SELECTED_GAME_PKG] = packageName
            }
        }
    }

    suspend fun setVpnBlockMode(mode: VpnBlockMode) {
        context.boosterDataStore.edit { it[Keys.VPN_BLOCK_MODE] = mode.name }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.boosterDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setLanguageCode(code: String) {
        context.boosterDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setAutoGamingModeEnabled(enabled: Boolean) {
        context.boosterDataStore.edit { it[Keys.AUTO_GAMING_MODE] = enabled }
    }

    suspend fun setAutoRestoreOnExit(enabled: Boolean) {
        context.boosterDataStore.edit { it[Keys.AUTO_RESTORE_ON_EXIT] = enabled }
    }

    suspend fun setVpnEnabledOnBoost(enabled: Boolean) {
        context.boosterDataStore.edit { it[Keys.VPN_ENABLED_ON_BOOST] = enabled }
    }

    suspend fun setDndEnabledOnBoost(enabled: Boolean) {
        context.boosterDataStore.edit { it[Keys.DND_ENABLED_ON_BOOST] = enabled }
    }

    suspend fun setPersistentNotificationEnabled(enabled: Boolean) {
        context.boosterDataStore.edit { it[Keys.PERSISTENT_NOTIFICATION] = enabled }
    }

    suspend fun saveActiveSessionMarker(
        savedDndFilter: Int,
        sessionStartMs: Long,
        gamePackage: String?
    ) {
        context.boosterDataStore.edit {
            it[Keys.WAS_BOOST_ACTIVE] = true
            it[Keys.SAVED_DND_FILTER] = savedDndFilter
            it[Keys.ACTIVE_SESSION_START_MS] = sessionStartMs
            if (gamePackage != null) {
                it[Keys.ACTIVE_GAME_PKG_SESSION] = gamePackage
            } else {
                it.remove(Keys.ACTIVE_GAME_PKG_SESSION)
            }
        }
    }

    suspend fun clearActiveSessionMarker() {
        context.boosterDataStore.edit {
            it[Keys.WAS_BOOST_ACTIVE] = false
            it[Keys.SAVED_DND_FILTER] = -1
            it[Keys.ACTIVE_SESSION_START_MS] = 0L
            it.remove(Keys.ACTIVE_GAME_PKG_SESSION)
        }
    }

    suspend fun getRecoveryState(): RecoveryState {
        val prefs = context.boosterDataStore.data.first()
        return RecoveryState(
            wasBoostActive = prefs[Keys.WAS_BOOST_ACTIVE] ?: false,
            savedDndFilter = prefs[Keys.SAVED_DND_FILTER] ?: -1,
            activeSessionStartMs = prefs[Keys.ACTIVE_SESSION_START_MS] ?: 0L,
            activeGamePackage = prefs[Keys.ACTIVE_GAME_PKG_SESSION],
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID] ?: 1L
        )
    }
}
