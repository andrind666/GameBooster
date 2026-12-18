package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppCategory
import com.example.data.model.InstalledAppInfo
import com.example.data.model.VpnBlockMode
import com.example.ui.components.GamingSectionHeader
import com.example.ui.theme.BoostAmber
import com.example.ui.theme.BoostCrimson
import com.example.ui.theme.BoostEmerald

@Composable
fun AppManagerScreen(
    apps: List<InstalledAppInfo>,
    allAppsCount: Int,
    searchQuery: String,
    selectedCategory: AppCategory?,
    vpnBlockMode: VpnBlockMode,
    isScanning: Boolean,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (AppCategory?) -> Unit,
    onModeChange: (VpnBlockMode) -> Unit,
    onToggleBlocked: (InstalledAppInfo, Boolean) -> Unit,
    onToggleException: (InstalledAppInfo, Boolean) -> Unit,
    onSelectAllEligible: () -> Unit,
    onDeselectAll: () -> Unit,
    onSavePreferences: () -> Unit,
    onRefreshApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            GamingSectionHeader(
                title = "Application Manager",
                subtitle = "$allAppsCount installed apps discovered",
                trailing = {
                    IconButton(
                        onClick = onRefreshApps,
                        modifier = Modifier.testTag("refresh_apps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Rescan installed applications"
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Blacklist / Whitelist Mode Switcher
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                VpnBlockMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = vpnBlockMode == mode,
                        onClick = { onModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = VpnBlockMode.entries.size
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("vpn_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.displayName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = vpnBlockMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Search Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search apps or package name...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search applications"
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Category Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onCategorySelect(null) },
                        label = { Text("All") },
                        modifier = Modifier.height(48.dp)
                    )
                }
                items(AppCategory.entries) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            onCategorySelect(if (selectedCategory == category) null else category)
                        },
                        label = { Text(category.displayName) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Bulk Action Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSelectAllEligible,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("select_all_apps_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text(
                        text = "Select Eligible",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onDeselectAll,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("deselect_all_apps_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text(
                        text = "Deselect All",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onSavePreferences,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("save_apps_button"),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = "Save preferences",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isScanning && apps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Scanning installed applications...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (apps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No applications match your filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(apps, key = { it.packageName }) { app ->
                        AppRuleRow(
                            app = app,
                            vpnBlockMode = vpnBlockMode,
                            onToggleBlocked = { onToggleBlocked(app, it) },
                            onToggleException = { onToggleException(app, it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRuleRow(
    app: InstalledAppInfo,
    vpnBlockMode: VpnBlockMode,
    onToggleBlocked: (Boolean) -> Unit,
    onToggleException: (Boolean) -> Unit
) {
    val effectiveBlocked = when (vpnBlockMode) {
        VpnBlockMode.BLACKLIST -> app.isBlocked && !app.isException && !app.isRegisteredGame
        VpnBlockMode.WHITELIST -> !app.isSystemApp && !app.isException && !app.isRegisteredGame
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(
            1.dp,
            when {
                app.isRegisteredGame -> BoostEmerald.copy(alpha = 0.45f)
                effectiveBlocked -> BoostCrimson.copy(alpha = 0.4f)
                app.isException -> BoostAmber.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val bitmap = remember(app.packageName, app.iconBitmap) {
                app.iconBitmap?.asImageBitmap()
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "${app.appName} icon",
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Android,
                        contentDescription = "${app.appName} icon",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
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
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = app.category.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (app.isRegisteredGame) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = BoostEmerald.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Game (Allowed)",
                                style = MaterialTheme.typography.labelSmall,
                                color = BoostEmerald,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (app.isException) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = BoostAmber.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Exception",
                                style = MaterialTheme.typography.labelSmall,
                                color = BoostAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Exception toggle (48dp touch target)
            IconButton(
                onClick = { onToggleException(!app.isException) },
                enabled = !app.isRegisteredGame,
                modifier = Modifier.testTag("exception_btn_${app.packageName}")
            ) {
                Icon(
                    imageVector = if (app.isException) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = if (app.isException) "Remove exception" else "Mark as exception",
                    tint = if (app.isException) BoostAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Internet block switch
            if (vpnBlockMode == VpnBlockMode.BLACKLIST) {
                Switch(
                    checked = app.isBlocked && !app.isException && !app.isRegisteredGame,
                    onCheckedChange = onToggleBlocked,
                    enabled = !app.isRegisteredGame && !app.isException,
                    modifier = Modifier.testTag("block_switch_${app.packageName}")
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = if (effectiveBlocked) "Blocked in Whitelist Mode" else "Allowed in Whitelist Mode",
                    tint = if (effectiveBlocked) BoostCrimson else BoostEmerald,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .size(22.dp)
                )
            }
        }
    }
}
