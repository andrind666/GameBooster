package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.AppRuleEntity
import com.example.data.db.GamingProfileEntity
import com.example.data.model.InstalledAppInfo
import com.example.data.model.PermissionReadiness
import com.example.data.model.VpnBlockMode
import com.example.data.prefs.UserSettings
import com.example.ui.components.GamingSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BoostEmerald

@Composable
fun GameProfileScreen(
    profiles: List<GamingProfileEntity>,
    installedApps: List<InstalledAppInfo>,
    registeredGames: List<AppRuleEntity>,
    settings: UserSettings,
    permissions: PermissionReadiness,
    lastDetectedPackage: String?,
    onSelectProfile: (Long) -> Unit,
    onUpdateProfile: (GamingProfileEntity) -> Unit,
    onToggleRegisteredGame: (InstalledAppInfo, Boolean) -> Unit,
    onLaunchGame: (String) -> Unit,
    onToggleAutoGamingMode: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedProfileId by remember { mutableStateOf<Long?>(null) }
    var showAddGameDialog by remember { mutableStateOf(false) }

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
                    title = "Gaming Profiles",
                    subtitle = "Configure firewall, DND, and telemetry presets"
                )
            }

            items(profiles, key = { it.id }) { profile ->
                val isSelected = profile.id == settings.activeProfileId
                val isExpanded = expandedProfileId == profile.id
                ProfileCard(
                    profile = profile,
                    isSelected = isSelected,
                    isExpanded = isExpanded,
                    registeredGames = registeredGames,
                    onSelect = { onSelectProfile(profile.id) },
                    onToggleExpand = {
                        expandedProfileId = if (isExpanded) null else profile.id
                    },
                    onUpdate = onUpdateProfile
                )
            }

            item {
                Text(
                    text = stringResource(R.string.profile_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            }

            // Automatic Game Detection Section
            item {
                GamingSectionHeader(
                    title = "Automatic Game Detection",
                    subtitle = "Supported foreground detection without hidden APIs"
                )
                Spacer(modifier = Modifier.height(10.dp))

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
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Activate on Game Launch",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Requires either Accessibility Service or Usage Access enabled by you.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.autoGamingModeEnabled,
                                onCheckedChange = onToggleAutoGamingMode,
                                modifier = Modifier.testTag("auto_game_detect_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill(
                                label = if (permissions.hasAccessibilityEnabled) "Accessibility ON" else "Accessibility OFF",
                                active = permissions.hasAccessibilityEnabled,
                                warning = !permissions.hasAccessibilityEnabled,
                                icon = Icons.Filled.Sensors,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(
                                label = if (permissions.hasUsageStatsPermission) "Usage Access ON" else "Usage Access OFF",
                                active = permissions.hasUsageStatsPermission,
                                warning = !permissions.hasUsageStatsPermission,
                                icon = Icons.Filled.Tune,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!lastDetectedPackage.isNullOrBlank()) {
                            Text(
                                text = "Last detected foreground package: $lastDetectedPackage",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenAccessibilitySettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_accessibility_settings_btn")
                            ) {
                                Text("Accessibility", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenUsageAccessSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_usage_settings_btn")
                            ) {
                                Text("Usage Access", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Registered Games Section
            item {
                GamingSectionHeader(
                    title = "Registered Games",
                    subtitle = "${registeredGames.size} game(s) configured",
                    trailing = {
                        Button(
                            onClick = { showAddGameDialog = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_game_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add game",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Game")
                        }
                    }
                )
            }

            if (registeredGames.isEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SportsEsports,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No games registered yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap Add Game to pick installed games for instant Launch & Boost.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(registeredGames, key = { it.packageName }) { game ->
                    val installedMatch = installedApps.firstOrNull { it.packageName == game.packageName }
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                        border = BorderStroke(1.dp, BoostEmerald.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SportsEsports,
                                contentDescription = game.appName,
                                tint = BoostEmerald,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = game.appName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = game.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = { onLaunchGame(game.packageName) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("launch_game_${game.packageName}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Launch and Boost ${game.appName}",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Boost")
                            }
                            IconButton(
                                onClick = {
                                    if (installedMatch != null) {
                                        onToggleRegisteredGame(installedMatch, false)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Remove ${game.appName} from games",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddGameDialog) {
        AddGamePickerDialog(
            installedApps = installedApps,
            onToggleGame = { app ->
                onToggleRegisteredGame(app, !app.isRegisteredGame)
            },
            onDismiss = { showAddGameDialog = false }
        )
    }
}

@Composable
private fun ProfileCard(
    profile: GamingProfileEntity,
    isSelected: Boolean,
    isExpanded: Boolean,
    registeredGames: List<AppRuleEntity>,
    onSelect: () -> Unit,
    onToggleExpand: () -> Unit,
    onUpdate: (GamingProfileEntity) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface
                        )
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Active Profile",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = profile.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse profile settings" else "Expand profile settings"
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isSelected) {
                    Button(
                        onClick = onSelect,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("activate_profile_${profile.id}")
                    ) {
                        Text("Activate Profile")
                    }
                } else {
                    OutlinedButton(
                        onClick = onToggleExpand,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(if (isExpanded) "Hide Rules" else "Configure Rules")
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable Local VPN Firewall", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = profile.enableVpnBlocking,
                            onCheckedChange = {
                                onUpdate(profile.copy(enableVpnBlocking = it))
                            }
                        )
                    }

                    Text("Firewall Mode", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VpnBlockMode.entries.forEach { mode ->
                            FilterChip(
                                selected = profile.blockMode == mode.name,
                                onClick = { onUpdate(profile.copy(blockMode = mode.name)) },
                                label = { Text(mode.displayName) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable Do Not Disturb", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = profile.enableDnd,
                            onCheckedChange = { onUpdate(profile.copy(enableDnd = it)) }
                        )
                    }

                    if (profile.enableDnd) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Allow Priority Calls", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = profile.allowPriorityCallsInDnd,
                                onCheckedChange = {
                                    onUpdate(profile.copy(allowPriorityCallsInDnd = it))
                                }
                            )
                        }
                    }

                    Text("Telemetry Frequency", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1000L to "1s", 2000L to "2s", 3000L to "3s", 5000L to "5s").forEach { (ms, label) ->
                            FilterChip(
                                selected = profile.monitoringIntervalMs == ms,
                                onClick = { onUpdate(profile.copy(monitoringIntervalMs = ms)) },
                                label = { Text(label) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    if (registeredGames.isNotEmpty()) {
                        Text("Preferred Game", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = profile.preferredGamePackage == null,
                                onClick = { onUpdate(profile.copy(preferredGamePackage = null)) },
                                label = { Text("Any") },
                                modifier = Modifier.height(48.dp)
                            )
                            registeredGames.take(3).forEach { g ->
                                FilterChip(
                                    selected = profile.preferredGamePackage == g.packageName,
                                    onClick = { onUpdate(profile.copy(preferredGamePackage = g.packageName)) },
                                    label = {
                                        Text(g.appName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddGamePickerDialog(
    installedApps: List<InstalledAppInfo>,
    onToggleGame: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(installedApps, filter) {
        val q = filter.trim().lowercase()
        installedApps.filter {
            q.isEmpty() || it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register Games") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text("Search installed apps...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = app.isRegisteredGame,
                                onCheckedChange = { onToggleGame(app) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
