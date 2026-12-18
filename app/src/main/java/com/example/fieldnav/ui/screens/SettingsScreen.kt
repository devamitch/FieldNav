// Package declaration: Settings, Themes, Basemaps, and Live Telemetry screen.
package com.example.fieldnav.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.data.repository.AppSettings
import com.example.fieldnav.domain.models.BackendProfile
import com.example.fieldnav.domain.models.CockpitThemeMode
import com.example.fieldnav.domain.models.MapStyleMode
import com.example.fieldnav.sync.WebSocketStatus
import com.example.fieldnav.sync.WebSocketSyncState
import com.example.fieldnav.ui.atoms.SectionHeader
import com.example.fieldnav.ui.organisms.NestedTopBar
import com.example.fieldnav.ui.theme.CarPlayDarkPalette
import com.example.fieldnav.ui.theme.CockpitPalette
import com.example.fieldnav.ui.theme.FieldNavColors
import com.example.fieldnav.ui.theme.IosDaylightPalette
import com.example.fieldnav.ui.theme.JetBrainsMonoFamily
import com.example.fieldnav.ui.theme.TitaniumSagePalette

/**
 * Nested screen inside Workspace tab for switching between the 3 iOS cockpit themes,
 * MapLibre online/offline styles, FastAPI REST endpoints, and live OkHttp WebSocket streaming.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    basemapFallbackActive: Boolean,
    onBack: () -> Unit,
    onUpdateThemeMode: (CockpitThemeMode) -> Unit,
    onUpdateMapStyleMode: (MapStyleMode) -> Unit,
    onUpdateTileUrl: (String) -> Unit,
    onUpdateBackendConfig: (BackendProfile, String) -> Unit,
    webSocketSyncState: WebSocketSyncState = WebSocketSyncState(),
    onConnectWebSocket: (String) -> Unit = {},
    onDisconnectWebSocket: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    var tileUrlInput by remember { mutableStateOf(settings.osmTileUrlTemplate) }
    var selectedProfile by remember { mutableStateOf(settings.backendConfig.profile) }
    var backendUrlInput by remember { mutableStateOf(settings.backendConfig.customBaseUrl) }

    LaunchedEffect(settings) {
        tileUrlInput = settings.osmTileUrlTemplate
        selectedProfile = settings.backendConfig.profile
        backendUrlInput = settings.backendConfig.customBaseUrl
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
    ) {
        NestedTopBar(
            title = "Settings & Themes",
            subtitle = "Appearance, Basemap & API Readiness",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Live 3-Theme iOS Palette Picker
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.cardSurface,
                border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = colors.primaryAccent)
                        Text("Cockpit Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    }
                    Text(
                        text = "Try all 3 iOS-inspired tractor themes. MapLibre styling and glass HUD surfaces update live.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CockpitThemeMode.entries.forEach { mode ->
                            val previewPalette = when (mode) {
                                CockpitThemeMode.IOS_DAYLIGHT -> IosDaylightPalette
                                CockpitThemeMode.CARPLAY_DARK -> CarPlayDarkPalette
                                CockpitThemeMode.TITANIUM_SAGE -> TitaniumSagePalette
                            }
                            ThemePreviewCard(
                                mode = mode,
                                previewPalette = previewPalette,
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateThemeMode(mode) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. MapLibre Style & Tile Source
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.cardSurface,
                border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Map, contentDescription = null, tint = colors.secondaryAccent)
                        Text("MapLibre Style & Tile Source", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.mapStyleMode == MapStyleMode.OSM_ONLINE,
                            onClick = { onUpdateMapStyleMode(MapStyleMode.OSM_ONLINE) },
                            label = { Text("Online OSM Tiles") },
                            modifier = Modifier.testTag("style_osm_online_chip")
                        )
                        FilterChip(
                            selected = settings.mapStyleMode == MapStyleMode.OFFLINE_FALLBACK,
                            onClick = { onUpdateMapStyleMode(MapStyleMode.OFFLINE_FALLBACK) },
                            label = { Text("Offline Fallback") },
                            modifier = Modifier.testTag("style_offline_chip")
                        )
                    }

                    OutlinedTextField(
                        value = tileUrlInput,
                        onValueChange = { tileUrlInput = it },
                        label = { Text("Raster Tile URL Template") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateTileUrl(tileUrlInput) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Apply Tile Source")
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.cardElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = colors.inkMuted)
                            Text(
                                text = if (basemapFallbackActive) {
                                    "Offline fallback active: GeoJSON field boundaries, AB lines, and tracks remain visible without basemap tiles."
                                } else {
                                    "Online OSM mode loads raster tiles from tile.openstreetmap.org (auto-falls back if offline)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                    }
                }
            }

            // 3. Future FastAPI Backend Readiness
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.cardSurface,
                border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CloudQueue, contentDescription = null, tint = colors.trackAccent)
                        Text("Future Python FastAPI Backend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    }
                    Text(
                        text = "This first release runs 100% offline via AssetFieldRepository + Room. Repository interfaces allow future ApiFieldRepository & ApiTrackRepository drop-ins.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )

                    SectionHeader("Target Endpoint Profile")
                    BackendProfile.entries.forEach { profile ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedProfile = profile
                                    backendUrlInput = profile.defaultBaseUrl
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = selectedProfile == profile,
                                onClick = {
                                    selectedProfile = profile
                                    backendUrlInput = profile.defaultBaseUrl
                                }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column {
                                Text(profile.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                                Text(
                                    text = profile.defaultBaseUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = colors.inkMuted
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = backendUrlInput,
                        onValueChange = { backendUrlInput = it },
                        label = { Text("Configured Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateBackendConfig(selectedProfile, backendUrlInput) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Save Backend Profile")
                    }

                    Text(
                        text = "Dev checklist: bind FastAPI to 0.0.0.0:8000, use 10.0.2.2 on Android Emulator or LAN IP on physical phone over same Wi-Fi. Debug builds allow HTTP; release enforces HTTPS.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                }
            }

            // 4. Live OkHttp WebSocket Telemetry + REST/gRPC Sync Contract
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.cardSurface,
                border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = colors.primaryAccent)
                        Text("WebSocket Telemetry & gRPC/REST", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    }
                    Text(
                        text = "Status: ${webSocketSyncState.status.label} • Packets sent: ${webSocketSyncState.packetsSent}",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = JetBrainsMonoFamily,
                        color = if (webSocketSyncState.status == WebSocketStatus.CONNECTED) colors.primaryAccent else colors.inkPrimary
                    )
                    Text(
                        text = webSocketSyncState.lastMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onConnectWebSocket(backendUrlInput) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ws_connect_button")
                        ) {
                            Text("Connect WS")
                        }
                        FilledTonalButton(
                            onClick = onDisconnectWebSocket,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ws_disconnect_button")
                        ) {
                            Text("Disconnect")
                        }
                    }
                    Text(
                        text = "Cloud Sync Contracts: OkHttp WebSocket (/ws/telemetry) + Retrofit REST (/api/v1/tracks/sync) + gRPC Protobuf (docs/proto/fieldnav_sync.proto).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(AppConstants.Ui.BottomBarClearance))
        }
    }
}

@Composable
private fun ThemePreviewCard(
    mode: CockpitThemeMode,
    previewPalette: CockpitPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColors = FieldNavColors.current

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = previewPalette.canvas,
        border = BorderStroke(
            if (selected) 2.dp else AppConstants.Ui.HairlineWidth,
            if (selected) activeColors.primaryAccent else previewPalette.hairline
        ),
        modifier = modifier.testTag("theme_card_${mode.name}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(previewPalette.primaryAccent)
                    )
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(previewPalette.secondaryAccent)
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected theme",
                        tint = activeColors.primaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = previewPalette.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(previewPalette.primaryAccent)
                    )
                }
            }

            Text(
                text = mode.displayName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = previewPalette.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
