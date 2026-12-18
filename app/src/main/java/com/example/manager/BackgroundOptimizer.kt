package com.example.manager

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.Process
import android.provider.Settings
import com.example.data.model.AppCategory
import com.example.data.model.RunningAppInfo
import com.example.data.repository.BoosterRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class OptimizationResult(
    val cleanedCount: Int,
    val freedEstimatedMb: Long,
    val message: String
)

class BackgroundOptimizer(
    private val context: Context,
    private val repository: BoosterRepository
) {
    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun inspectBackgroundApps(activeGamePackage: String?): List<RunningAppInfo> =
        withContext(Dispatchers.IO) {
            val resultMap = LinkedHashMap<String, RunningAppInfo>()
            val pm = context.packageManager
            val selfPkg = context.packageName
            val now = System.currentTimeMillis()

            // 1. Query recent usage stats if user granted Usage Access (accurate on Android 8/9+)
            if (hasUsageStatsPermission()) {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                val stats = usm?.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    now - TimeUnit.MINUTES.toMillis(30),
                    now
                ).orEmpty()

                for (stat in stats.sortedByDescending { it.lastTimeUsed }) {
                    val pkg = stat.packageName ?: continue
                    if (pkg == selfPkg || pkg == activeGamePackage) continue
                    if (stat.lastTimeUsed <= 0L) continue
                    val minutesAgo = ((now - stat.lastTimeUsed).coerceAtLeast(0L)) / 60_000L
                    if (minutesAgo > 60L) continue

                    try {
                        val appInfo = pm.getApplicationInfo(pkg, 0)
                        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                        val systemCritical = AppBlockingManager.isSystemCriticalPackage(pkg)
                        if (systemCritical) continue

                        val label = pm.getApplicationLabel(appInfo).toString()
                        val category = BoosterRepository.classifyApp(pkg, label, appInfo)
                        resultMap[pkg] = RunningAppInfo(
                            packageName = pkg,
                            appName = label,
                            category = category,
                            importanceLabel = if (minutesAgo <= 2) "Recently Active" else "Background Cached",
                            lastUsedMinutesAgo = minutesAgo,
                            memoryPssMb = null,
                            canCloseBackground = !isSystem,
                            isSystemCritical = false
                        )
                    } catch (_: Exception) {
                    }
                }
            }

            // 2. Also inspect ActivityManager runningAppProcesses (returns own/visible processes on Android 8+)
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val running = am?.runningAppProcesses.orEmpty()
            for (proc in running) {
                val pkgList = proc.pkgList ?: continue
                val pssMb = try {
                    val memInfos = am?.getProcessMemoryInfo(intArrayOf(proc.pid))
                    val kb = memInfos?.firstOrNull()?.totalPss ?: 0
                    if (kb > 0) (kb / 1024).coerceAtLeast(1) else null
                } catch (_: Exception) {
                    null
                }

                for (pkg in pkgList) {
                    if (pkg == activeGamePackage || AppBlockingManager.isSystemCriticalPackage(pkg)) continue
                    val existing = resultMap[pkg]
                    val importanceLabel = when (proc.importance) {
                        ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "Foreground"
                        ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "Visible"
                        ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "Background Service"
                        else -> "Cached Process"
                    }
                    if (existing != null) {
                        resultMap[pkg] = existing.copy(
                            importanceLabel = importanceLabel,
                            memoryPssMb = pssMb ?: existing.memoryPssMb
                        )
                    } else {
                        try {
                            val appInfo = pm.getApplicationInfo(pkg, 0)
                            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                            val label = pm.getApplicationLabel(appInfo).toString()
                            resultMap[pkg] = RunningAppInfo(
                                packageName = pkg,
                                appName = if (pkg == selfPkg) "$label (This App)" else label,
                                category = BoosterRepository.classifyApp(pkg, label, appInfo),
                                importanceLabel = importanceLabel,
                                lastUsedMinutesAgo = 0L,
                                memoryPssMb = pssMb,
                                canCloseBackground = pkg != selfPkg && !isSystem,
                                isSystemCritical = false
                            )
                        } catch (_: Exception) {
                        }
                    }
                }
            }

            resultMap.values.sortedWith(
                compareByDescending<RunningAppInfo> { it.canCloseBackground }
                    .thenBy { it.lastUsedMinutesAgo ?: Long.MAX_VALUE }
            )
        }

    suspend fun closeEligibleBackgroundApp(packageName: String): Boolean =
        withContext(Dispatchers.IO) {
            if (packageName == context.packageName || AppBlockingManager.isSystemCriticalPackage(packageName)) {
                return@withContext false
            }
            return@withContext try {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                am?.killBackgroundProcesses(packageName)
                true
            } catch (_: Exception) {
                false
            }
        }

    suspend fun optimizeSafeBackground(
        eligibleApps: List<RunningAppInfo>,
        activeGamePackage: String?
    ): OptimizationResult = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val beforeInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(beforeInfo)

        var count = 0
        for (app in eligibleApps) {
            if (app.canCloseBackground &&
                app.packageName != context.packageName &&
                app.packageName != activeGamePackage &&
                !app.isSystemCritical
            ) {
                try {
                    am?.killBackgroundProcesses(app.packageName)
                    count++
                } catch (_: Exception) {
                }
            }
        }

        // Reduce our own app's memory footprint cleanly
        repository.trimIconCache()
        System.gc()

        val afterInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(afterInfo)
        val deltaMb = ((afterInfo.availMem - beforeInfo.availMem) / (1024L * 1024L)).coerceAtLeast(0L)

        OptimizationResult(
            cleanedCount = count,
            freedEstimatedMb = deltaMb,
            message = if (count > 0) {
                "Cleared $count eligible background process(es) and trimmed app cache."
            } else {
                "Trimmed internal cache. Use App Settings for manual force-stop on active apps."
            }
        )
    }

    fun getSelfMemoryMb(): Int {
        return try {
            val memInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(memInfo)
            (memInfo.totalPss / 1024).coerceAtLeast(1)
        } catch (_: Exception) {
            val rt = Runtime.getRuntime()
            ((rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)).toInt().coerceAtLeast(1)
        }
    }

    fun buildAppSettingsIntent(packageName: String): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
