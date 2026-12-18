package com.example.manager

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import com.example.data.model.DeviceMetrics
import com.example.data.model.NetworkStatusType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

class PerformanceMonitor(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var prevCpuTotal: Long = -1L
    private var prevCpuIdle: Long = -1L
    private val ramHistoryBuffer = ArrayDeque<Float>(24)

    // Track session RAM/Battery stats for GameSessionEntity
    private var sessionRamSamples = 0L
    private var sessionRamSum = 0L
    private var sessionPeakRam = 0L
    private var sessionStartBattery = 0

    private val _metrics = MutableStateFlow(DeviceMetrics())
    val metrics: StateFlow<DeviceMetrics> = _metrics.asStateFlow()

    @Volatile
    private var currentIntervalMs: Long = 2000L

    fun startMonitoring(intervalMs: Long = 2000L) {
        currentIntervalMs = intervalMs.coerceIn(1000L, 10000L)
        if (monitorJob?.isActive == true) return
        monitorJob = scope.launch {
            while (isActive) {
                val sample = collectSnapshot()
                _metrics.value = sample
                delay(currentIntervalMs)
            }
        }
    }

    fun updateInterval(intervalMs: Long) {
        currentIntervalMs = intervalMs.coerceIn(1000L, 10000L)
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
    }

    fun resetSessionStats() {
        val snap = collectSnapshot()
        _metrics.value = snap
        sessionRamSamples = 1L
        sessionRamSum = snap.usedRamMb
        sessionPeakRam = snap.usedRamMb
        sessionStartBattery = snap.batteryPercent
    }

    fun getSessionStatsSummary(): Triple<Long, Long, Int> {
        val avg = if (sessionRamSamples > 0L) sessionRamSum / sessionRamSamples else _metrics.value.usedRamMb
        val peak = maxOf(sessionPeakRam, _metrics.value.usedRamMb)
        return Triple(avg, peak, sessionStartBattery)
    }

    fun collectOnce(): DeviceMetrics {
        val snap = collectSnapshot()
        _metrics.value = snap
        return snap
    }

    private fun collectSnapshot(): DeviceMetrics {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(0L)
        val availMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val ramPercent = if (totalMb > 0L) ((usedMb * 100.0) / totalMb).roundToInt().coerceIn(0, 100) else 0

        if (ramHistoryBuffer.size >= 24) {
            ramHistoryBuffer.removeFirst()
        }
        ramHistoryBuffer.addLast(ramPercent / 100f)

        sessionRamSamples++
        sessionRamSum += usedMb
        if (usedMb > sessionPeakRam) sessionPeakRam = usedMb

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val tempC: Float? = if (rawTemp > 0 && rawTemp < 1200) rawTemp / 10f else null

        return DeviceMetrics(
            totalRamMb = totalMb,
            availableRamMb = availMb,
            usedRamMb = usedMb,
            ramUsagePercent = ramPercent,
            isLowMemory = memInfo.lowMemory,
            cpuUsagePercent = readCpuUsageSafely(),
            cpuMaxFreqMhz = readCpuFrequencySafely(),
            temperatureCelsius = tempC,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            networkStatus = readNetworkStatus(),
            ramHistory = ramHistoryBuffer.toList(),
            lastUpdatedMs = System.currentTimeMillis()
        )
    }

    private fun readNetworkStatus(): NetworkStatusType {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkStatusType.OFFLINE
        val network = cm.activeNetwork ?: return NetworkStatusType.OFFLINE
        val caps = cm.getNetworkCapabilities(network) ?: return NetworkStatusType.OFFLINE
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return NetworkStatusType.OFFLINE
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkStatusType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkStatusType.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkStatusType.ETHERNET
            else -> NetworkStatusType.OTHER
        }
    }

    private fun readCpuUsageSafely(): Int? {
        return try {
            val file = File("/proc/stat")
            if (!file.canRead()) return null
            val firstLine = file.bufferedReader().use { it.readLine() } ?: return null
            if (!firstLine.startsWith("cpu ")) return null
            val tokens = firstLine.trim().split(Regex("\\s+")).drop(1)
            if (tokens.size < 4) return null
            val values = tokens.mapNotNull { it.toLongOrNull() }
            if (values.size < 4) return null
            val idle = values[3] + (values.getOrNull(4) ?: 0L)
            val total = values.sum()

            val result = if (prevCpuTotal > 0 && total > prevCpuTotal) {
                val deltaTotal = total - prevCpuTotal
                val deltaIdle = (idle - prevCpuIdle).coerceAtLeast(0L)
                (((deltaTotal - deltaIdle) * 100.0) / deltaTotal).roundToInt().coerceIn(0, 100)
            } else {
                null
            }
            prevCpuTotal = total
            prevCpuIdle = idle
            result
        } catch (_: Exception) {
            null
        }
    }

    private fun readCpuFrequencySafely(): Int? {
        return try {
            val freqFile = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")
            if (!freqFile.canRead()) return null
            val khz = freqFile.readText().trim().toLongOrNull() ?: return null
            (khz / 1000L).toInt().takeIf { it > 0 }
        } catch (_: Exception) {
            null
        }
    }
}
