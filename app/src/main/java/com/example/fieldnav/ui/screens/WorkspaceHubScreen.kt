// Package declaration: places the Workspace menu hub (Tab 4) inside `ui.screens`.
package com.example.fieldnav.ui.screens

// Compose LazyColumn & Material 3 surfaces/icons for an iOS-Settings-style menu layout.
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.AltRoute
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
// Constants, formatters, ViewModel state, reusable grouped rows, and theme colors.
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.core.utils.Formatters
import com.example.fieldnav.ui.NavigationUiState
import com.example.fieldnav.ui.atoms.MetricTile
import com.example.fieldnav.ui.atoms.SectionHeader
import com.example.fieldnav.ui.molecules.IosGroupedRow
import com.example.fieldnav.ui.theme.FieldNavColors

/**
 * Tab 4 Root: Clean iOS Settings/Health-inspired Workspace hub that organizes
 * Vehicles, Route Lab, Themes/Settings, and the Plain-English Field Guide into
 * uncluttered grouped lists.
 */
@Composable
fun WorkspaceHubScreen(
    uiState: NavigationUiState,
    onOpenVehicles: () -> Unit,
    onOpenRouteLab: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFieldGuide: () -> Unit,
    onCycleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = AppConstants.Ui.BottomBarClearance + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Workspace",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.inkPrimary
                )
                Text(
                    text = "Configure your tractor, inspect pathfinding algorithms, and switch cockpit themes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted
                )
            }
        }

        // Quick Cab Summary Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.cardSurface,
                border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            label = "ACTIVE FIELD",
                            value = uiState.activeField?.name ?: "None",
                            icon = Icons.Rounded.Layers,
                            accent = colors.primaryAccent,
                            modifier = Modifier.weight(1.2f)
                        )
                        MetricTile(
                            label = "SWATH STEP",
                            value = Formatters.meters(uiState.implementConfig.effectiveSpacingMeters),
                            icon = Icons.Rounded.Straighten,
                            accent = colors.secondaryAccent,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            label = "SAVED TRACKS",
                            value = "${uiState.savedTracks.size} drives",
                            icon = Icons.Rounded.Route,
                            accent = colors.trackAccent,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "THEME",
                            value = uiState.appSettings.themeMode.displayName,
                            icon = Icons.Rounded.Palette,
                            accent = colors.routeAccent,
                            modifier = Modifier.weight(1.1f)
                        )
                    }
                }
            }
        }

        // Group 1: Precision Machinery & Algorithms
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader("Machinery & Pathfinding")
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        IosGroupedRow(
                            title = "Tractor & Implement",
                            subtitle = "${uiState.tractorConfig.name} • ${uiState.implementConfig.name}",
                            icon = Icons.Rounded.Agriculture,
                            iconBgColor = colors.primaryAccent,
                            badgeText = Formatters.meters(uiState.implementConfig.effectiveSpacingMeters),
                            onClick = onOpenVehicles,
                            showDivider = true,
                            testTag = "workspace_vehicles_row"
                        )
                        IosGroupedRow(
                            title = "Route Lab (Dijkstra vs. A*)",
                            subtitle = "Compare shortest headland & access-track routing",
                            icon = Icons.Rounded.AltRoute,
                            iconBgColor = colors.routeAccent,
                            badgeText = if (uiState.routeAlgorithm.name == "A_STAR") "A*" else "Dijkstra",
                            onClick = onOpenRouteLab,
                            showDivider = false,
                            testTag = "workspace_routelab_row"
                        )
                    }
                }
            }
        }

        // Group 2: Appearance, Maps, Backend & Help
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader("Appearance, Maps & Help")
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        IosGroupedRow(
                            title = "Quick Switch Theme",
                            subtitle = "Tap to cycle Daylight, CarPlay Dark, or Titanium Sage",
                            icon = Icons.Rounded.Palette,
                            iconBgColor = colors.trackAccent,
                            badgeText = uiState.appSettings.themeMode.displayName,
                            onClick = onCycleTheme,
                            showDivider = true,
                            testTag = "workspace_quick_theme_row"
                        )
                        IosGroupedRow(
                            title = "Settings & Offline Maps",
                            subtitle = "Themes, MapLibre tiles & WebSocket cloud sync",
                            icon = Icons.Rounded.Tune,
                            iconBgColor = colors.secondaryAccent,
                            badgeText = if (uiState.basemapFallbackActive) "Offline" else "Online",
                            onClick = onOpenSettings,
                            showDivider = true,
                            testTag = "workspace_settings_row"
                        )
                        IosGroupedRow(
                            title = "Plain-English Field Guide",
                            subtitle = "Color legend & step-by-step explanation of every screen",
                            icon = Icons.Rounded.HelpOutline,
                            iconBgColor = colors.amberAccent,
                            badgeText = "Guide",
                            onClick = onOpenFieldGuide,
                            showDivider = false,
                            testTag = "workspace_guide_row"
                        )
                    }
                }
            }
        }
    }
}
