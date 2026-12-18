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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.PermissionReadiness
import com.example.data.model.VpnBlockMode
import com.example.data.prefs.UserSettings
import com.example.ui.components.GamingSectionHeader

@Composable
fun SettingsScreen(
    settings: UserSettings,
    permissions: PermissionReadiness,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetAutoGamingMode: (Boolean) -> Unit,
    onSetAutoRestoreOnExit: (Boolean) -> Unit,
    onSetVpnOnBoost: (Boolean) -> Unit,
    onSetVpnMode: (VpnBlockMode) -> Unit,
    onSetDndOnBoost: (Boolean) -> Unit,
    onSetPersistentNotification: (Boolean) -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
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
                    title = "Settings",
                    subtitle = "Firewall, notifications, appearance & battery guidance"
                )
            }

            // Appearance & Language
            item {
                SettingsGroupCard(
                    title = "Appearance & Language",
                    icon = Icons.Filled.DarkMode
                ) {
                    SettingsSwitchRow(
                        title = "Dark Gaming Theme",
                        subtitle = "Deep navy and neon blue interface for low-glare sessions",
                        checked = settings.darkThemeEnabled,
                        onCheckedChange = onSetDarkTheme,
                        testTag = "setting_dark_theme"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = "Language",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text("Language", style = MaterialTheme.typography.titleSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("en" to "English", "id" to "Indonesia", "es" to "Español").forEach { (code, label) ->
                            FilterChip(
                                selected = settings.languageCode == code,
                                onClick = { onSetLanguage(code) },
                                label = { Text(label) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("lang_chip_$code")
                            )
                        }
                    }
                }
            }

            // Automatic Gaming Mode & Auto Restore
            item {
                SettingsGroupCard(
                    title = "Automatic Gaming Mode & Restore",
                    icon = Icons.Filled.SportsEsports
                ) {
                    SettingsSwitchRow(
                        title = "Auto-Detect Registered Games",
                        subtitle = "Activates gaming mode automatically when Accessibility or Usage Access detects a registered game",
                        checked = settings.autoGamingModeEnabled,
                        onCheckedChange = onSetAutoGamingMode,
                        testTag = "setting_auto_gaming"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    SettingsSwitchRow(
                        title = "Auto-Restore on Game Exit",
                        subtitle = "Stops local VPN, restores previous DND state, and saves session stats when leaving an auto-detected game",
                        checked = settings.autoRestoreOnExit,
                        onCheckedChange = onSetAutoRestoreOnExit,
                        testTag = "setting_auto_restore"
                    )
                }
            }

            // VPN Settings
            item {
                SettingsGroupCard(
                    title = "Local VPN Firewall Settings",
                    icon = Icons.Filled.Security
                ) {
                    SettingsSwitchRow(
                        title = "Enable Local Firewall on Boost",
                        subtitle = if (permissions.hasVpnPermission) {
                            "VPN permission granted • On-device filtering only"
                        } else {
                            "Android will ask for VPN consent when you start Boost"
                        },
                        checked = settings.vpnEnabledOnBoost,
                        onCheckedChange = onSetVpnOnBoost,
                        testTag = "setting_vpn_on_boost"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Text("Default Blocking Strategy", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VpnBlockMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.vpnBlockMode == mode,
                                onClick = { onSetVpnMode(mode) },
                                label = { Text(mode.displayName) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.vpn_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Notification & DND Settings
            item {
                SettingsGroupCard(
                    title = "Notifications & Do Not Disturb",
                    icon = Icons.Filled.Notifications
                ) {
                    SettingsSwitchRow(
                        title = "Apply Do Not Disturb on Boost",
                        subtitle = if (permissions.hasDndPermission) {
                            "Notification Policy Access granted"
                        } else {
                            "Grant Notification Policy Access to allow DND control"
                        },
                        checked = settings.dndEnabledOnBoost,
                        onCheckedChange = onSetDndOnBoost,
                        testTag = "setting_dnd_on_boost"
                    )
                    if (!permissions.hasDndPermission) {
                        OutlinedButton(
                            onClick = onOpenDndSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Grant Do Not Disturb Access")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    SettingsSwitchRow(
                        title = "Active Session Notification",
                        subtitle = "Shows persistent session timer and Stop Boost quick action",
                        checked = settings.persistentNotificationEnabled,
                        onCheckedChange = onSetPersistentNotification,
                        testTag = "setting_persistent_notif"
                    )
                }
            }

            // Battery Optimization Guidance (Infinix / Android 9 friendly)
            item {
                SettingsGroupCard(
                    title = "Battery Optimization Guidance",
                    icon = Icons.Filled.BatterySaver
                ) {
                    Text(
                        text = "On Android 9 devices (including Infinix XOS / DuraSpeed), aggressive background battery savers may stop the local VPN firewall or session monitor mid-game. For uninterrupted filtering, exclude Ultimate Game Booster from battery optimization.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenBatterySettings,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Battery Settings")
                        }
                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("App Info")
                        }
                    }
                }
            }

            // Privacy & About
            item {
                SettingsGroupCard(
                    title = "Privacy & About Application",
                    icon = Icons.Filled.PrivacyTip
                ) {
                    Text(
                        text = "Privacy Commitment: Ultimate Game Booster operates 100% locally on your device. No external VPN server is used, no browsing traffic is logged or transmitted off-device, and no root access or hidden APIs are used.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = "About",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "${stringResource(R.string.app_name)} v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Minimum Android 8.0 (API 26) • Android 9+ & ARM64 compatible",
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

@Composable
private fun SettingsGroupCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
