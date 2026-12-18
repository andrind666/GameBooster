package com.example.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.core.content.ContextCompat
import com.example.data.model.VpnBlockMode
import com.example.data.model.VpnStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

class VPNManager(private val context: Context) {

    val vpnStatus: StateFlow<VpnStatus> = sharedStatus.asStateFlow()

    fun prepareVpnIntent(): Intent? = VpnService.prepare(context)

    fun hasVpnPermission(): Boolean = VpnService.prepare(context) == null

    fun startLocalVpn(
        blockedPackages: List<String>,
        mode: VpnBlockMode,
        allowedGamePackage: String?
    ): Boolean {
        if (!hasVpnPermission()) {
            sharedStatus.update {
                it.copy(
                    isConnected = false,
                    lastError = "VPN permission required before starting local firewall."
                )
            }
            return false
        }

        if (blockedPackages.isEmpty()) {
            sharedStatus.update {
                it.copy(
                    isConnected = false,
                    activeMode = mode,
                    blockedPackagesCount = 0,
                    allowedGamePackage = allowedGamePackage,
                    lastError = null
                )
            }
            return false
        }

        val intent = Intent(context, LocalVpnService::class.java).apply {
            action = LocalVpnService.ACTION_START
            putStringArrayListExtra(
                LocalVpnService.EXTRA_BLOCKED_PACKAGES,
                ArrayList(blockedPackages)
            )
            putExtra(LocalVpnService.EXTRA_BLOCK_MODE, mode.name)
            putExtra(LocalVpnService.EXTRA_ALLOWED_GAME, allowedGamePackage)
        }
        ContextCompat.startForegroundService(context, intent)
        return true
    }

    fun stopLocalVpn() {
        val intent = Intent(context, LocalVpnService::class.java).apply {
            action = LocalVpnService.ACTION_STOP
        }
        try {
            context.startService(intent)
        } catch (_: Exception) {
            context.stopService(Intent(context, LocalVpnService::class.java))
        }
        markDisconnected()
    }

    companion object {
        private val sharedStatus = MutableStateFlow(VpnStatus())
        private val packetCounter = AtomicLong(0L)

        fun updateState(
            isConnected: Boolean,
            mode: VpnBlockMode,
            blockedCount: Int,
            allowedGamePackage: String?,
            error: String?
        ) {
            sharedStatus.update {
                it.copy(
                    isConnected = isConnected,
                    activeMode = mode,
                    blockedPackagesCount = blockedCount,
                    blockedPacketsCount = packetCounter.get(),
                    allowedGamePackage = allowedGamePackage,
                    lastError = error
                )
            }
        }

        fun resetPacketCounter() {
            packetCounter.set(0L)
            sharedStatus.update { it.copy(blockedPacketsCount = 0L) }
        }

        fun incrementBlockedPackets() {
            val total = packetCounter.incrementAndGet()
            if (total <= 25L || total % 5L == 0L) {
                sharedStatus.update { it.copy(blockedPacketsCount = total) }
            }
        }

        fun markDisconnected() {
            sharedStatus.update {
                it.copy(
                    isConnected = false,
                    blockedPackagesCount = 0
                )
            }
        }
    }
}
