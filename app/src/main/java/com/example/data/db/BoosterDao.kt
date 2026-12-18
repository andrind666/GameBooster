package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BoosterDao {
    // App Rules
    @Query("SELECT * FROM app_rules ORDER BY appName ASC")
    fun observeAllAppRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules")
    suspend fun getAllAppRulesOnce(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getAppRule(packageName: String): AppRuleEntity?

    @Query("SELECT * FROM app_rules WHERE isRegisteredGame = 1 ORDER BY appName ASC")
    fun observeRegisteredGames(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules WHERE isRegisteredGame = 1")
    suspend fun getRegisteredGamesOnce(): List<AppRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppRule(rule: AppRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppRules(rules: List<AppRuleEntity>)

    // Gaming Profiles
    @Query("SELECT * FROM gaming_profiles ORDER BY id ASC")
    fun observeAllProfiles(): Flow<List<GamingProfileEntity>>

    @Query("SELECT * FROM gaming_profiles ORDER BY id ASC")
    suspend fun getAllProfilesOnce(): List<GamingProfileEntity>

    @Query("SELECT * FROM gaming_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: Long): GamingProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfiles(profiles: List<GamingProfileEntity>)

    @Update
    suspend fun updateProfile(profile: GamingProfileEntity)

    // Game Sessions
    @Query("SELECT * FROM game_sessions ORDER BY startTimeMs DESC LIMIT 30")
    fun observeRecentSessions(): Flow<List<GameSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: GameSessionEntity): Long

    @Query("DELETE FROM game_sessions")
    suspend fun clearSessions()
}
