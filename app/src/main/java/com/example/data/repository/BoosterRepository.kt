package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import com.example.data.db.AppDatabase
import com.example.data.db.AppRuleEntity
import com.example.data.db.BoosterDao
import com.example.data.db.GameSessionEntity
import com.example.data.db.GamingProfileEntity
import com.example.data.model.AppCategory
import com.example.data.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class BoosterRepository(
    private val context: Context,
    private val dao: BoosterDao
) {
    private val iconCache = LruCache<String, Bitmap>(120)
    private val _rawInstalledApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())

    val installedAppsFlow: Flow<List<InstalledAppInfo>> = combine(
        _rawInstalledApps,
        dao.observeAllAppRules()
    ) { installed, rules ->
        val rulesByPkg = rules.associateBy { it.packageName }
        installed.map { app ->
            val rule = rulesByPkg[app.packageName]
            if (rule != null) {
                app.copy(
                    isBlocked = rule.isBlocked,
                    isException = rule.isException,
                    isRegisteredGame = rule.isRegisteredGame
                )
            } else {
                app
            }
        }
    }

    val profilesFlow: Flow<List<GamingProfileEntity>> = dao.observeAllProfiles()
    val registeredGamesFlow: Flow<List<AppRuleEntity>> = dao.observeRegisteredGames()
    val recentSessionsFlow: Flow<List<GameSessionEntity>> = dao.observeRecentSessions()
    val appRulesFlow: Flow<List<AppRuleEntity>> = dao.observeAllAppRules()

    private val _isScanningApps = MutableStateFlow(false)
    val isScanningApps: StateFlow<Boolean> = _isScanningApps.asStateFlow()

    suspend fun ensureDefaultProfiles() = withContext(Dispatchers.IO) {
        val existing = dao.getAllProfilesOnce()
        if (existing.isEmpty()) {
            dao.insertProfiles(AppDatabase.defaultProfiles)
        }
    }

    suspend fun refreshInstalledApps() = withContext(Dispatchers.IO) {
        _isScanningApps.value = true
        try {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }

            val selfPkg = context.packageName
            val existingRules = dao.getAllAppRulesOnce().associateBy { it.packageName }
            val seen = HashSet<String>()
            val discovered = ArrayList<InstalledAppInfo>(resolveInfos.size)

            for (ri in resolveInfos) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == selfPkg || !seen.add(pkg)) continue
                val appInfo = ri.activityInfo.applicationInfo
                val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: pkg
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val category = classifyApp(pkg, label, appInfo)
                val rule = existingRules[pkg]
                val icon = loadCompactIcon(pm, appInfo)

                discovered.add(
                    InstalledAppInfo(
                        packageName = pkg,
                        appName = label,
                        category = category,
                        isSystemApp = isSystem,
                        isBlocked = rule?.isBlocked ?: false,
                        isException = rule?.isException ?: false,
                        isRegisteredGame = rule?.isRegisteredGame ?: (category == AppCategory.GAMES),
                        iconBitmap = icon
                    )
                )
            }

            // Seed detected games into rules table if not yet stored
            val newGameRules = discovered.filter {
                it.category == AppCategory.GAMES && !existingRules.containsKey(it.packageName)
            }.map {
                AppRuleEntity(
                    packageName = it.packageName,
                    appName = it.appName,
                    categoryName = it.category.name,
                    isBlocked = false,
                    isException = false,
                    isRegisteredGame = true
                )
            }
            if (newGameRules.isNotEmpty()) {
                dao.upsertAppRules(newGameRules)
            }

            _rawInstalledApps.value = discovered.sortedBy { it.appName.lowercase() }
        } finally {
            _isScanningApps.value = false
        }
    }

    suspend fun saveAppRules(rules: List<AppRuleEntity>) = withContext(Dispatchers.IO) {
        dao.upsertAppRules(rules)
    }

    suspend fun setAppBlocked(app: InstalledAppInfo, blocked: Boolean) = withContext(Dispatchers.IO) {
        val current = dao.getAppRule(app.packageName)
        dao.upsertAppRule(
            AppRuleEntity(
                packageName = app.packageName,
                appName = app.appName,
                categoryName = app.category.name,
                isBlocked = blocked,
                isException = if (blocked) false else (current?.isException ?: app.isException),
                isRegisteredGame = current?.isRegisteredGame ?: app.isRegisteredGame,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun setAppException(app: InstalledAppInfo, exception: Boolean) = withContext(Dispatchers.IO) {
        val current = dao.getAppRule(app.packageName)
        dao.upsertAppRule(
            AppRuleEntity(
                packageName = app.packageName,
                appName = app.appName,
                categoryName = app.category.name,
                isBlocked = if (exception) false else (current?.isBlocked ?: app.isBlocked),
                isException = exception,
                isRegisteredGame = current?.isRegisteredGame ?: app.isRegisteredGame,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun setRegisteredGame(app: InstalledAppInfo, registered: Boolean) = withContext(Dispatchers.IO) {
        val current = dao.getAppRule(app.packageName)
        dao.upsertAppRule(
            AppRuleEntity(
                packageName = app.packageName,
                appName = app.appName,
                categoryName = app.category.name,
                isBlocked = if (registered) false else (current?.isBlocked ?: app.isBlocked),
                isException = current?.isException ?: app.isException,
                isRegisteredGame = registered,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun bulkUpdateBlocked(apps: List<InstalledAppInfo>, blocked: Boolean) = withContext(Dispatchers.IO) {
        val currentRules = dao.getAllAppRulesOnce().associateBy { it.packageName }
        val updated = apps.map { app ->
            val existing = currentRules[app.packageName]
            val keepUnblocked = app.isRegisteredGame || (existing?.isRegisteredGame == true) ||
                (existing?.isException == true)
            AppRuleEntity(
                packageName = app.packageName,
                appName = app.appName,
                categoryName = app.category.name,
                isBlocked = if (blocked && keepUnblocked) false else blocked,
                isException = existing?.isException ?: app.isException,
                isRegisteredGame = existing?.isRegisteredGame ?: app.isRegisteredGame,
                updatedAtMs = System.currentTimeMillis()
            )
        }
        dao.upsertAppRules(updated)
    }

    suspend fun getAllRulesOnce(): List<AppRuleEntity> = withContext(Dispatchers.IO) {
        dao.getAllAppRulesOnce()
    }

    suspend fun getRegisteredGamesOnce(): List<AppRuleEntity> = withContext(Dispatchers.IO) {
        dao.getRegisteredGamesOnce()
    }

    suspend fun getProfileById(id: Long): GamingProfileEntity? = withContext(Dispatchers.IO) {
        dao.getProfileById(id)
    }

    suspend fun updateProfile(profile: GamingProfileEntity) = withContext(Dispatchers.IO) {
        dao.updateProfile(profile)
    }

    suspend fun recordSession(session: GameSessionEntity) = withContext(Dispatchers.IO) {
        dao.insertSession(session)
    }

    suspend fun clearSessionHistory() = withContext(Dispatchers.IO) {
        dao.clearSessions()
    }

    fun getCurrentInstalledAppsSnapshot(): List<InstalledAppInfo> = _rawInstalledApps.value

    fun trimIconCache() {
        iconCache.trimToSize(30)
    }

    private fun loadCompactIcon(pm: PackageManager, appInfo: ApplicationInfo): Bitmap? {
        iconCache.get(appInfo.packageName)?.let { return it }
        return try {
            val drawable: Drawable = pm.getApplicationIcon(appInfo)
            val size = 84 // Compact 84x84 bitmap for low RAM footprint on 4GB devices
            val bitmap = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                Bitmap.createScaledBitmap(drawable.bitmap, size, size, true)
            } else {
                val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, size, size)
                drawable.draw(canvas)
                bmp
            }
            iconCache.put(appInfo.packageName, bitmap)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun classifyApp(
            packageName: String,
            appName: String,
            appInfo: ApplicationInfo? = null
        ): AppCategory {
            val pkg = packageName.lowercase()
            val name = appName.lowercase()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
                when (appInfo.category) {
                    ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                    ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL_MEDIA
                    ApplicationInfo.CATEGORY_VIDEO,
                    ApplicationInfo.CATEGORY_AUDIO -> return AppCategory.ENTERTAINMENT
                }
            }

            if (appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
                return AppCategory.GAMES
            }

            val gameHints = listOf(
                "pubg", "tencent.ig", "krafton", "mobile.legends", "com.mobile.legends",
                "freefire", "dts.freefire", "garena", "roblox", "minecraft", "codm",
                "callofduty", "activision", "genshin", "honkai", "supercell", "clash",
                "brawlstars", "ea.gp", "gameloft", "asphalt", "fortnite", "epicgames",
                "mihoyo", "hoyoverse", "riotgames", "wildrift", "valorant", "netease",
                "chess", "subway", "candycrush", "game"
            )
            if (gameHints.any { pkg.contains(it) || name.contains(it) }) {
                return AppCategory.GAMES
            }

            val messagingHints = listOf(
                "whatsapp", "telegram", "messenger", "orca", "signal", "viber",
                "line.android", "discord", "skype", "wechat", "kakao", "mms", "messaging",
                "slack", "teams", "zoom"
            )
            if (messagingHints.any { pkg.contains(it) }) {
                return AppCategory.MESSAGING
            }

            val socialHints = listOf(
                "instagram", "facebook", "katana", "twitter", "x.android", "tiktok",
                "musically", "zhiliaoapp", "snapchat", "reddit", "pinterest", "linkedin",
                "threads", "tumblr"
            )
            if (socialHints.any { pkg.contains(it) }) {
                return AppCategory.SOCIAL_MEDIA
            }

            val browserHints = listOf(
                "chrome", "firefox", "fenix", "opera", "brave", "duckduckgo",
                "microsoft.emmx", "browser", "ucbrowser", "vivaldi", "kiwi", "phoenix"
            )
            if (browserHints.any { pkg.contains(it) || name.contains("browser") }) {
                return AppCategory.BROWSER
            }

            val entertainmentHints = listOf(
                "youtube", "netflix", "spotify", "twitch", "disney", "primevideo",
                "hulu", "soundcloud", "vlc", "mxtech", "music", "video", "joox", "resso"
            )
            if (entertainmentHints.any { pkg.contains(it) }) {
                return AppCategory.ENTERTAINMENT
            }

            return AppCategory.OTHER
        }
    }
}
