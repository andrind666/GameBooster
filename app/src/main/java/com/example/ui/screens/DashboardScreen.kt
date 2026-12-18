package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.AppRuleEntity
import com.example.data.db.GamingProfileEntity
import com.example.data.model.DeviceMetrics
import com.example.data.model.GamingModeState
import com.example.data.model.NetworkStatusType
import com.example.data.model.PermissionReadiness
import com.example.data.model.VpnStatus
import com.example.data.prefs.UserSettings
import com.example.ui.components.GamingSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryStatCard
import com.example.ui.components.formatDurationSeconds
import com.example.ui.theme.BoostAmber
import com.example.ui.theme.BoostCrimson
import com.example.ui.theme.BoostEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan

@Composable
fun DashboardScreen(
    metrics: DeviceMetrics,
    vpnStatus: VpnStatus,
    gamingState: GamingModeState,
    settings: UserSettings,
    profiles: List<GamingProfileEntity>,
    registeredGames: List<AppRuleEntity>,
    permissions: PermissionReadiness,
    blockedRulesCount: Int,
    onBoostClick: () -> Unit,
    onToggleVpnOnly: () -> Unit,
    onSelectGame: (String?) -> Unit,
    onSelectProfile: (Long) -> Unit,
    onRequestDndSettings: () -> Unit,
    onNavigateToApps: () -> Unit,
    onNavigateToProfiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeProfile = profiles.firstOrNull { it.id == settings.activeProfileId }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Header Banner
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name).uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .clickable(onClick = onNavigateToProfiles)
                            .testTag("dashboard_profile_badge")
                    ) {
                        Text(
                            text = activeProfile?.name ?: "BALANCED",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // 2. Hero BOOST NOW Reactor Card
            item {
                BoostReactorCard(
                    gamingState = gamingState,
                    vpnStatus = vpnStatus,
                    permissions = permissions,
                    onBoostClick = onBoostClick
                )
            }

            // 3. DND Permission Banner if enabled & missing
            if (settings.dndEnabledOnBoost && !permissions.hasDndPermission) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = BoostAmber.copy(alpha = 0.12f)
                        ),
                        border = BorderStroke(1.dp, BoostAmber.copy(alpha = 0.45f)),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = "DND Access",
                                tint = BoostAmber,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Do Not Disturb Access Needed",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Grant Notification Policy Access so Boost can silence distractions.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onRequestDndSettings,
                                modifier = Modifier.testTag("grant_dnd_button")
                            ) {
                                Text("Grant")
                            }
                        }
                    }
                }
            }

            // 4. Hybrid Internet Blocker Quick Card
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (vpnStatus.isConnected) BoostEmerald.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outline
                    )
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (vpnStatus.isConnected) Icons.Filled.Security else Icons.Outlined.Shield,
                                    contentDescription = "Local VPN Firewall",
                                    tint = if (vpnStatus.isConnected) BoostEmerald else MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Hybrid Internet Blocker",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (vpnStatus.isConnected) {
                                            "${vpnStatus.activeMode.displayName} • ${vpnStatus.blockedPackagesCount} blocked • ${vpnStatus.blockedPacketsCount} packets stopped"
                                        } else {
                                            "${settings.vpnBlockMode.displayName} • $blockedRulesCount app(s) marked"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (!vpnStatus.lastError.isNullOrBlank()) {
                            Text(
                                text = vpnStatus.lastError,
                                style = MaterialTheme.typography.bodySmall,
                                color = BoostCrimson
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onToggleVpnOnly,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vpn_toggle_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (vpnStatus.isConnected) BoostCrimson else MaterialTheme.colorScheme.primary,
                                    contentColor = if (vpnStatus.isConnected) Color.White else MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = if (vpnStatus.isConnected) Icons.Filled.Stop else Icons.Filled.Shield,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (vpnStatus.isConnected) "Stop Firewall" else "Start Firewall")
                            }
                            OutlinedButton(
                                onClick = onNavigateToApps,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("configure_apps_button")
                            ) {
                                Text("Select Apps")
                            }
                        }
                    }
                }
            }

            // 5. Target Game & Quick Profile Switcher
            item {
                GamingSectionHeader(
                    title = "Active Game & Profile",
                    subtitle = "Selected game always stays connected",
                    trailing = {
                        TextButton(onClick = onNavigateToProfiles) {
                            Text("Manage")
                        }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (registeredGames.isEmpty()) {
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "No games registered yet. Mark games in Apps or Profiles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onNavigateToApps) {
                                Text("Browse")
                            }
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = settings.selectedGamePackage == null,
                                onClick = { onSelectGame(null) },
                                label = { Text("All / General") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.SportsEsports,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                        items(registeredGames, key = { it.packageName }) { game ->
                            val selected = settings.selectedGamePackage == game.packageName
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectGame(game.packageName) },
                                label = {
                                    Text(
                                        text = game.appName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    profiles.forEach { profile ->
                        val isSelected = profile.id == settings.activeProfileId
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectProfile(profile.id) },
                            label = {
                                Text(
                                    text = profile.name.replace(" MODE", ""),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_profile_${profile.id}")
                        )
                    }
                }
            }

            // 6. Device Performance Grid
            item {
                GamingSectionHeader(
                    title = "Device Performance",
                    subtitle = "Live hardware & OS telemetry (N/A if restricted by Android)"
                )
                Spacer(modifier = Modifier.height(10.dp))

                val cpuText = metrics.cpuUsagePercent?.let { "$it%" }
                    ?: metrics.cpuMaxFreqMhz?.let { "$it MHz" }
                    ?: "N/A"
                val cpuDetail = when {
                    metrics.cpuUsagePercent != null && metrics.cpuMaxFreqMhz != null -> "${metrics.cpuMaxFreqMhz} MHz"
                    metrics.cpuUsagePercent != null -> "Real-time load"
                    metrics.cpuMaxFreqMhz != null -> "CPU0 clock"
                    else -> "Restricted on OS"
                }
                val tempText = metrics.temperatureCelsius?.let { String.format("%.1f°C", it) } ?: "N/A"
                val networkIcon = if (metrics.networkStatus == NetworkStatusType.OFFLINE) {
                    Icons.Filled.WifiOff
                } else {
                    Icons.Filled.Wifi
                }

                val cards = listOf(
                    Triple(
                        "Available RAM",
                        "${metrics.availableRamMb} MB",
                        "of ${metrics.totalRamMb} MB total"
                    ) to (Icons.Filled.Memory to NeonCyan),
                    Triple(
                        "Used RAM",
                        "${metrics.usedRamMb} MB",
                        "${metrics.ramUsagePercent}% allocated"
                    ) to (Icons.Filled.Storage to ElectricBlue),
                    Triple(
                        "CPU Load",
                        cpuText,
                        cpuDetail
                    ) to (Icons.Filled.Speed to BoostEmerald),
                    Triple(
                        "Temperature",
                        tempText,
                        if (metrics.temperatureCelsius != null) "Battery thermal sensor" else "Sensor unavailable"
                    ) to (Icons.Filled.Thermostat to BoostAmber),
                    Triple(
                        "Battery",
                        "${metrics.batteryPercent}%",
                        if (metrics.isCharging) "Charging" else "Discharging"
                    ) to ((if (metrics.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd) to BoostEmerald),
                    Triple(
                        "Network",
                        metrics.networkStatus.label,
                        if (vpnStatus.isConnected) "Local VPN filtering" else "Direct connection"
                    ) to (networkIcon to NeonCyan)
                )

                val cols = if (isWide) 3 else 2
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    cards.chunked(cols).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { (textTriple, stylePair) ->
                                TelemetryStatCard(
                                    label = textTriple.first,
                                    value = textTriple.second,
                                    detail = textTriple.third,
                                    icon = stylePair.first,
                                    accentColor = stylePair.second,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowItems.size < cols) {
                                repeat(cols - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.vpn_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun BoostReactorCard(
    gamingState: GamingModeState,
    vpnStatus: VpnStatus,
    permissions: PermissionReadiness,
    onBoostClick: () -> Unit
) {
    val isActive = gamingState.isActive
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val buttonScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
        label = "boost_scale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "boost_pulse")
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 1100 else 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_radius"
    )

    val ringColor by animateColorAsState(
        targetValue = if (isActive) BoostEmerald else NeonCyan,
        animationSpec = tween(300),
        label = "ring_color"
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, ringColor.copy(alpha = if (isActive) 0.65f else 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ringColor.copy(alpha = if (isActive) 0.16f else 0.08f),
                            Color.Transparent
                        ),
                        radius = 520f
                    )
                )
                .padding(vertical = 22.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isActive) stringResource(R.string.boosting_active)
                else stringResource(R.string.boosting_standby),
                style = MaterialTheme.typography.labelLarge,
                color = ringColor
            )
            if (isActive) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${gamingState.activeGameName ?: "Gaming Mode"} • ${formatDurationSeconds(gamingState.sessionDurationSeconds)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Central Animated BOOST NOW Button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(196.dp)
                    .scale(buttonScale)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onBoostClick
                    )
                    .testTag("boost_now_button")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseRadius = size.minDimension / 2f
                    drawCircle(
                        color = ringColor.copy(alpha = 0.15f),
                        radius = baseRadius * pulseRadius,
                        center = center,
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawCircle(
                        color = ringColor.copy(alpha = 0.35f),
                        radius = baseRadius * 0.84f,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        brush = Brush.verticalGradient(
                            colors = if (isActive) {
                                listOf(BoostEmerald.copy(alpha = 0.95f), Color(0xFF00965E))
                            } else {
                                listOf(NeonCyan, ElectricBlue)
                            }
                        ),
                        radius = baseRadius * 0.72f,
                        center = center
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (isActive) Icons.Filled.Stop else Icons.Filled.Bolt,
                        contentDescription = if (isActive) "Stop Boost" else "Boost Now",
                        tint = Color(0xFF040812),
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isActive) stringResource(R.string.stop_boost)
                        else stringResource(R.string.boost_now),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFF040812),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Active status pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                StatusPill(
                    label = if (vpnStatus.isConnected) "Firewall ON" else "Firewall OFF",
                    active = vpnStatus.isConnected,
                    icon = Icons.Filled.Shield
                )
                StatusPill(
                    label = when {
                        gamingState.dndApplied -> "DND Active"
                        !permissions.hasDndPermission -> "DND No Access"
                        else -> "DND Ready"
                    },
                    active = gamingState.dndApplied,
                    warning = !permissions.hasDndPermission,
                    icon = if (gamingState.dndApplied) Icons.Filled.DoNotDisturbOn else Icons.Filled.NotificationsOff
                )
            }
        }
    }
}
