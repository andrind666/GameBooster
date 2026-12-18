package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppRuleEntity
import com.example.data.model.AppCategory
import com.example.data.model.InstalledAppInfo
import com.example.data.model.VpnBlockMode
import com.example.data.prefs.BoosterPreferences
import com.example.data.repository.BoosterRepository
import com.example.manager.AppBlockingManager
import com.example.manager.PerformanceMonitor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BoosterCoreTests {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `blacklist mode blocks only selected apps and excludes active game and exceptions`() {
        val manager = AppBlockingManager(context)
        val apps = listOf(
            InstalledAppInfo("com.whatsapp", "WhatsApp", AppCategory.MESSAGING, false, isBlocked = true, isException = false, isRegisteredGame = false),
            InstalledAppInfo("com.instagram.android", "Instagram", AppCategory.SOCIAL_MEDIA, false, isBlocked = true, isException = true, isRegisteredGame = false),
            InstalledAppInfo("com.dts.freefireth", "Free Fire", AppCategory.GAMES, false, isBlocked = true, isException = false, isRegisteredGame = true),
            InstalledAppInfo("com.android.systemui", "System UI", AppCategory.OTHER, true, isBlocked = true, isException = false, isRegisteredGame = false),
            InstalledAppInfo("com.spotify.music", "Spotify", AppCategory.ENTERTAINMENT, false, isBlocked = false, isException = false, isRegisteredGame = false)
        )

        val blocked = manager.computeBlockedPackages(
            mode = VpnBlockMode.BLACKLIST,
            installedApps = apps,
            rules = emptyList(),
            activeGamePackage = "com.dts.freefireth",
            selfPackageName = context.packageName
        )

        assertEquals(listOf("com.whatsapp"), blocked)
    }

    @Test
    fun `whitelist mode blocks non-system user apps while preserving game exceptions and system apps`() {
        val manager = AppBlockingManager(context)
        val apps = listOf(
            InstalledAppInfo("com.whatsapp", "WhatsApp", AppCategory.MESSAGING, false, isBlocked = false, isException = true, isRegisteredGame = false),
            InstalledAppInfo("com.facebook.katana", "Facebook", AppCategory.SOCIAL_MEDIA, false, isBlocked = false, isException = false, isRegisteredGame = false),
            InstalledAppInfo("com.android.chrome", "Chrome", AppCategory.BROWSER, false, isBlocked = false, isException = false, isRegisteredGame = false),
            InstalledAppInfo("com.mobile.legends", "Mobile Legends", AppCategory.GAMES, false, isBlocked = false, isException = false, isRegisteredGame = true),
            InstalledAppInfo("com.android.settings", "Settings", AppCategory.OTHER, true, isBlocked = false, isException = false, isRegisteredGame = false)
        )

        val blocked = manager.computeBlockedPackages(
            mode = VpnBlockMode.WHITELIST,
            installedApps = apps,
            rules = emptyList(),
            activeGamePackage = "com.mobile.legends",
            selfPackageName = context.packageName
        )

        assertEquals(listOf("com.android.chrome", "com.facebook.katana"), blocked)
    }

    @Test
    fun `app categorization maps common gaming, social, messaging, browser, and entertainment apps`() {
        assertEquals(AppCategory.GAMES, BoosterRepository.classifyApp("com.tencent.ig", "PUBG MOBILE"))
        assertEquals(AppCategory.MESSAGING, BoosterRepository.classifyApp("com.whatsapp", "WhatsApp"))
        assertEquals(AppCategory.SOCIAL_MEDIA, BoosterRepository.classifyApp("com.instagram.android", "Instagram"))
        assertEquals(AppCategory.BROWSER, BoosterRepository.classifyApp("com.android.chrome", "Chrome"))
        assertEquals(AppCategory.ENTERTAINMENT, BoosterRepository.classifyApp("com.google.android.youtube", "YouTube"))
    }

    @Test
    fun `performance monitor collects valid non-negative ram and battery metrics`() {
        val monitor = PerformanceMonitor(context)
        val snap = monitor.collectOnce()
        assertTrue(snap.totalRamMb >= 0L)
        assertTrue(snap.usedRamMb >= 0L)
        assertTrue(snap.batteryPercent in 0..100)
    }

    @Test
    fun `preferences save and clear active session recovery marker`() = runTest {
        val prefs = BoosterPreferences(context)
        prefs.saveActiveSessionMarker(
            savedDndFilter = 1,
            sessionStartMs = 123456L,
            gamePackage = "com.mobile.legends"
        )
        val active = prefs.getRecoveryState()
        assertTrue(active.wasBoostActive)
        assertEquals(1, active.savedDndFilter)
        assertEquals("com.mobile.legends", active.activeGamePackage)

        prefs.clearActiveSessionMarker()
        val cleared = prefs.getRecoveryState()
        assertFalse(cleared.wasBoostActive)
        assertEquals(-1, cleared.savedDndFilter)
    }
}
