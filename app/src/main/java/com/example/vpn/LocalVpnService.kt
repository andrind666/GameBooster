package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.VpnBlockMode
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicBoolean

class LocalVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var drainThread: Thread? = null
    private val running = AtomicBoolean(false)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            stopVpnInternal()
            stopSelf()
            return START_NOT_STICKY
        }

        // Only start when explicitly requested by our app (prevents stale system restart)
        val blockedPackages = intent?.getStringArrayListExtra(EXTRA_BLOCKED_PACKAGES) ?: arrayListOf()
        val modeName = intent?.getStringExtra(EXTRA_BLOCK_MODE) ?: VpnBlockMode.BLACKLIST.name
        val mode = runCatching { VpnBlockMode.valueOf(modeName) }.getOrDefault(VpnBlockMode.BLACKLIST)
        val gamePkg = intent?.getStringExtra(EXTRA_ALLOWED_GAME)

        startForegroundSafely(blockedPackages.size)
        startTunnel(blockedPackages, mode, gamePkg)
        return START_NOT_STICKY
    }

    private fun startForegroundSafely(blockedCount: Int) {
        ensureNotificationChannel()
        val notification = buildNotification(blockedCount)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startTunnel(
        blockedPackages: List<String>,
        mode: VpnBlockMode,
        allowedGamePackage: String?
    ) {
        stopTunnelOnly()

        if (blockedPackages.isEmpty()) {
            // CRITICAL: An empty allowedApplication list in Android VpnService routes ALL device traffic
            // through the VPN. Never establish a blackhole tunnel when 0 apps are targeted.
            VPNManager.updateState(
                isConnected = false,
                mode = mode,
                blockedCount = 0,
                allowedGamePackage = allowedGamePackage,
                error = null
            )
            stopSelf()
            return
        }

        try {
            val builder = Builder()
                .setSession("Ultimate Game Booster Local Firewall")
                .setMtu(1500)
                .addAddress("10.88.0.2", 32)
                .addAddress("fd00:88::2", 128)
                .addRoute("0.0.0.0", 0)
                .addRoute("::", 0)
                .addDnsServer("10.88.0.1")

            var addedCount = 0
            for (pkg in blockedPackages) {
                if (pkg == packageName || pkg == allowedGamePackage) continue
                try {
                    packageManager.getPackageInfo(pkg, 0)
                    builder.addAllowedApplication(pkg)
                    addedCount++
                } catch (_: PackageManager.NameNotFoundException) {
                    // Package uninstalled since last scan
                } catch (_: SecurityException) {
                    // Skip protected package
                }
            }

            if (addedCount == 0) {
                VPNManager.updateState(
                    isConnected = false,
                    mode = mode,
                    blockedCount = 0,
                    allowedGamePackage = allowedGamePackage,
                    error = "No eligible installed packages to filter."
                )
                stopSelf()
                return
            }

            val pfd = builder.establish()
            if (pfd == null) {
                VPNManager.updateState(
                    isConnected = false,
                    mode = mode,
                    blockedCount = 0,
                    allowedGamePackage = allowedGamePackage,
                    error = "VPN permission was revoked or unavailable."
                )
                stopSelf()
                return
            }

            vpnInterface = pfd
            running.set(true)
            VPNManager.resetPacketCounter()
            VPNManager.updateState(
                isConnected = true,
                mode = mode,
                blockedCount = addedCount,
                allowedGamePackage = allowedGamePackage,
                error = null
            )

            drainThread = Thread({
                val buffer = ByteArray(4096)
                try {
                    FileInputStream(pfd.fileDescriptor).use { input ->
                        while (running.get() && !Thread.currentThread().isInterrupted) {
                            val bytesRead = input.read(buffer)
                            if (bytesRead > 0) {
                                // Packet sinkholed locally without forwarding to any external server.
                                VPNManager.incrementBlockedPackets()
                            } else if (bytesRead < 0) {
                                break
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Stream closed on VPN stop or revoke
                }
            }, "LocalVpnSinkholeThread").apply {
                isDaemon = true
                start()
            }
        } catch (e: Exception) {
            VPNManager.updateState(
                isConnected = false,
                mode = mode,
                blockedCount = 0,
                allowedGamePackage = allowedGamePackage,
                error = e.message ?: "Failed to establish local VPN firewall."
            )
            stopSelf()
        }
    }

    private fun stopTunnelOnly() {
        running.set(false)
        drainThread?.interrupt()
        drainThread = null
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
    }

    private fun stopVpnInternal() {
        stopTunnelOnly()
        VPNManager.markDisconnected()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onRevoke() {
        super.onRevoke()
        stopVpnInternal()
        stopSelf()
    }

    override fun onDestroy() {
        stopVpnInternal()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_channel_desc)
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(blockedCount: Int): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, LocalVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.vpn_status_connected))
            .setContentText("Blocking background traffic for $blockedCount selected app(s)")
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.stop_boost), stopIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"
        const val EXTRA_BLOCKED_PACKAGES = "extra_blocked_packages"
        const val EXTRA_BLOCK_MODE = "extra_block_mode"
        const val EXTRA_ALLOWED_GAME = "extra_allowed_game"
        private const val CHANNEL_ID = "local_vpn_firewall"
        private const val NOTIFICATION_ID = 2001
    }
}
