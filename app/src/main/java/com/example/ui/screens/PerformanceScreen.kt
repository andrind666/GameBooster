package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.GameSessionEntity
import com.example.data.model.DeviceMetrics
import com.example.data.model.GamingModeState
import com.example.data.model.PermissionReadiness
import com.example.data.model.RunningAppInfo
import com.example.manager.OptimizationResult
import com.example.ui.components.GamingSectionHeader
import com.example.ui.components.RamHistorySparkline
import com.example.ui.components.TelemetryStatCard
import com.example.ui.components.formatDurationSeconds
import com.example.ui.theme.BoostAmber
import com.example.ui.theme.BoostEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PerformanceScreen(
    metrics: DeviceMetrics,
    gamingState: GamingModeState,
    runningApps: List<RunningAppInfo>,
    recentSessions: List<GameSessionEntity>,
    selfMemoryMb: Int,
    lastOptimization: OptimizationResult?,
    permissions: PermissionReadiness,
    isInspecting: Boolean,
    onRefreshBackground: () -> Unit,
    onOptimizeSafeAll: () -> Unit,
    onCloseSingleApp: (RunningAppInfo) -> Unit,
    onOpenAppSettings: (String) -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onClearSessions: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GamingSectionHeader(
                    title = "Performance Monitor",
                    subtitle = if (gamingState.isActive) {
                        "Active session • ${formatDurationSeconds(gamingState.sessionDurationSeconds)}"
                    } else {
                        "Real-time Android memory, battery & network telemetry"
                    }
                )
            }

            // Live RAM Gauge & Sparkline Card
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "System Memory (RAM)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${metrics.usedRamMb} MB used • ${metrics.availableRamMb} MB free (${metrics.totalRamMb} MB total)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${metrics.ramUsagePercent}%",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (metrics.ramUsagePercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = if (metrics.isLowMemory) BoostAmber else NeonCyan,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )

                        RamHistorySparkline(
                            history = metrics.ramHistory,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                        )
                    }
                }
            }

            // CPU, Temp, Battery, Session & Network Grid
            item {
                val cpuText = metrics.cpuUsagePercent?.let { "$it%" }
                    ?: metrics.cpuMaxFreqMhz?.let { "$it MHz" }
                    ?: "N/A"
                val tempText = metrics.temperatureCelsius?.let { String.format("%.1f°C", it) } ?: "N/A"

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TelemetryStatCard(
                            label = "CPU Telemetry",
                            value = cpuText,
                            detail = metrics.cpuMaxFreqMhz?.let { "Clock: $it MHz" } ?: "OS-restricted",
                            icon = Icons.Filled.Speed,
                            accentColor = BoostEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatCard(
                            label = "Temperature",
                            value = tempText,
                            detail = if (metrics.temperatureCelsius != null) "Battery thermal" else "Unavailable",
                            icon = Icons.Filled.Thermostat,
                            accentColor = BoostAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TelemetryStatCard(
                            label = "Battery & Session",
                            value = "${metrics.batteryPercent}%",
                            detail = if (gamingState.isActive) {
                                "Session ${formatDurationSeconds(gamingState.sessionDurationSeconds)}"
                            } else if (metrics.isCharging) "Charging" else "On battery",
                            icon = if (gamingState.isActive) Icons.Filled.Timer else Icons.Filled.BatteryStd,
                            accentColor = NeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatCard(
                            label = "Connectivity",
                            value = metrics.networkStatus.label,
                            detail = "App RAM: ${selfMemoryMb} MB",
                            icon = Icons.Filled.Wifi,
                            accentColor = ElectricBlue,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Safe Background Optimizer Section
            item {
                GamingSectionHeader(
                    title = "Safe Background Optimizer",
                    subtitle = "App memory footprint: ${selfMemoryMb} MB • No system processes touched",
                    trailing = {
                        IconButton(
                            onClick = onRefreshBackground,
                            modifier = Modifier.testTag("refresh_bg_apps_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh running and recent apps"
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.optimizer_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (lastOptimization != null) {
                            Text(
                                text = lastOptimization.message,
                                style = MaterialTheme.typography.labelMedium,
                                color = BoostEmerald
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOptimizeSafeAll,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("safe_optimize_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CleaningServices,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Clean Eligible BG")
                            }
                            if (!permissions.hasUsageStatsPermission) {
                                OutlinedButton(
                                    onClick = onOpenUsageAccessSettings,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Usage Access")
                                }
                            }
                        }
                    }
                }
            }

            if (runningApps.isEmpty() && !isInspecting) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.small,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Memory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (permissions.hasUsageStatsPermission) {
                                    "No recent heavy background apps detected."
                                } else {
                                    "Grant Usage Access to inspect recently active background apps on Android 9+."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(runningApps, key = { it.packageName }) { proc ->
                    Card(
                        shape = MaterialTheme.shapes.small,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = proc.appName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildString {
                                    append(proc.importanceLabel)
                                    proc.lastUsedMinutesAgo?.let { append(" • ${it}m ago") }
                                    proc.memoryPssMb?.let { append(" • ${it} MB") }
                                }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onOpenAppSettings(proc.packageName) }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = "Open ${proc.appName} system settings",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (proc.canCloseBackground) {
                                IconButton(
                                    onClick = { onCloseSingleApp(proc) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close background process for ${proc.appName}",
                                        tint = BoostAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Gaming Sessions (Auto-Restore Logs)
            item {
                GamingSectionHeader(
                    title = "Session History",
                    subtitle = "Saved automatically when Gaming Mode stops",
                    trailing = {
                        if (recentSessions.isNotEmpty()) {
                            TextButton(onClick = onClearSessions) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Clear")
                            }
                        }
                    }
                )
            }

            if (recentSessions.isEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.small,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Completed gaming sessions and auto-restore summaries appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(recentSessions, key = { it.id }) { session ->
                    val dateStr = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                        .format(Date(session.startTimeMs))
                    Card(
                        shape = MaterialTheme.shapes.small,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = session.gameName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatDurationSeconds(session.durationSeconds),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "$dateStr • ${session.profileName} • Avg RAM ${session.avgRamUsedMb} MB • Blocked ${session.blockedAppsCount} apps (${session.blockedPacketsCount} pkts)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
