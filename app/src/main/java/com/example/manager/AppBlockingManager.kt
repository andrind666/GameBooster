package com.example.manager

import android.content.Context
import com.example.data.db.AppRuleEntity
import com.example.data.model.InstalledAppInfo
import com.example.data.model.VpnBlockMode

class AppBlockingManager(private val context: Context) {

    /**
     * Resolves the exact list of installed package names whose traffic should be routed into
     * the local sinkhole VPN tunnel.
     *
     * Rules:
     * - Self package is NEVER blocked.
     * - Active game package is NEVER blocked.
     * - User-marked exception apps are NEVER blocked.
     * - Core OS & system-critical services are NEVER blocked.
     * - In BLACKLIST mode: only apps marked `isBlocked` (and eligible) are blocked.
     * - In WHITELIST mode: all eligible non-system user apps NOT marked as exception/game are blocked.
     */
    fun computeBlockedPackages(
        mode: VpnBlockMode,
        installedApps: List<InstalledAppInfo>,
        rules: List<AppRuleEntity>,
        activeGamePackage: String?,
        selfPackageName: String = context.packageName
    ): List<String> {
        val rulesMap = rules.associateBy { it.packageName }
        val excluded = HashSet<String>().apply {
            add(selfPackageName)
            if (!activeGamePackage.isNullOrBlank()) add(activeGamePackage)
        }

        val candidates = HashSet<String>()

        when (mode) {
            VpnBlockMode.BLACKLIST -> {
                for (rule in rules) {
                    if (rule.isBlocked && !rule.isException && !rule.isRegisteredGame) {
                        candidates.add(rule.packageName)
                    }
                }
                for (app in installedApps) {
                    if (app.isBlocked && !app.isException && !app.isRegisteredGame) {
                        candidates.add(app.packageName)
                    }
                }
            }

            VpnBlockMode.WHITELIST -> {
                for (app in installedApps) {
                    val rule = rulesMap[app.packageName]
                    val isException = rule?.isException ?: app.isException
                    val isGame = rule?.isRegisteredGame ?: app.isRegisteredGame
                    if (!app.isSystemApp && !isException && !isGame) {
                        candidates.add(app.packageName)
                    }
                }
            }
        }

        val systemPackagesByApp = installedApps.filter { it.isSystemApp }.map { it.packageName }.toSet()

        return candidates.filter { pkg ->
            pkg !in excluded &&
                !isSystemCriticalPackage(pkg) &&
                !(mode == VpnBlockMode.WHITELIST && pkg in systemPackagesByApp)
        }.sorted()
    }

    companion object {
        private val SYSTEM_CRITICAL_PREFIXES = listOf(
            "com.android.systemui",
            "com.android.phone",
            "com.android.server",
            "com.android.providers",
            "com.android.settings",
            "com.android.vending",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.android.bluetooth",
            "com.android.nfc",
            "android"
        )

        fun isSystemCriticalPackage(packageName: String): Boolean {
            if (packageName == "android") return true
            return SYSTEM_CRITICAL_PREFIXES.any { prefix ->
                packageName == prefix || packageName.startsWith("$prefix.")
            }
        }
    }
}
