// Package declaration: nested pathfinding & waypoint lab screen inside Workspace tab.
package com.example.fieldnav.ui.screens

// Compose UI primitives, Material 3 controls, and MapLibre preview imports.
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AltRoute
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.core.utils.Formatters
import com.example.fieldnav.domain.models.MapStyleMode
import com.example.fieldnav.mapping.MapLibreMapView
import com.example.fieldnav.mapping.MapRenderData
import com.example.fieldnav.navigation.AStar
import com.example.fieldnav.navigation.Dijkstra
import com.example.fieldnav.navigation.RouteAlgorithm
import com.example.fieldnav.ui.FieldNavViewModel
import com.example.fieldnav.ui.NavigationUiState
import com.example.fieldnav.ui.atoms.SectionHeader
import com.example.fieldnav.ui.organisms.NestedTopBar
import com.example.fieldnav.ui.theme.FieldNavColors
import com.example.fieldnav.ui.theme.JetBrainsMonoFamily
import java.util.Locale

/**
 * Nested screen inside Workspace tab for comparing Dijkstra vs. A* graph routing
 * and inspecting Boustrophedon headland-turn Waypoint Missions.
 */
@Composable
fun RouteLabScreen(
    uiState: NavigationUiState,
    viewModel: FieldNavViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    val graph = uiState.routeGraph
    val result = uiState.routeResult
    val effectiveStyle = if (uiState.basemapFallbackActive) MapStyleMode.OFFLINE_FALLBACK else uiState.appSettings.mapStyleMode

    val comparison = remember(graph, uiState.routeStartNodeId, uiState.routeEndNodeId) {
        if (graph == null) null
        else {
            val d = Dijkstra.findShortestPath(graph, uiState.routeStartNodeId, uiState.routeEndNodeId)
            val a = AStar.findShortestPath(graph, uiState.routeStartNodeId, uiState.routeEndNodeId)
            d to a
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
    ) {
        NestedTopBar(
            title = "Route Lab",
            subtitle = "Dijkstra vs. A* Pathfinding",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Compare classic weighted graph pathfinding along farm headlands and access tracks.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )

            if (uiState.activeField != null && graph != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    Box(modifier = Modifier.clip(RoundedCornerShape(18.dp))) {
                        MapLibreMapView(
                            renderData = MapRenderData(
                                field = uiState.activeField,
                                guidancePlan = uiState.guidancePlan,
                                activeSwathIndex = uiState.crossTrack?.activeSwathIndex,
                                pointA = uiState.pointA,
                                pointB = uiState.pointB,
                                tractorPosition = uiState.tractorLocation.position,
                                tractorBearingDegrees = uiState.tractorLocation.bearingDegrees,
                                liveTrackPoints = emptyList(),
                                savedTrackPoints = emptyList(),
                                routeGraph = graph,
                                routeResult = result,
                                showRouteOverlay = true,
                                waypointMission = uiState.waypointMission,
                                showHeadlandTurns = uiState.showHeadlandTurns
                            ),
                            styleMode = effectiveStyle,
                            themeMode = uiState.appSettings.themeMode,
                            tileUrlTemplate = uiState.appSettings.osmTileUrlTemplate,
                            cameraTarget = uiState.activeField.centroid,
                            cameraZoom = AppConstants.Map.ROUTE_LAB_ZOOM,
                            cameraMoveNonce = uiState.cameraMoveNonce,
                            onMapClick = {},
                            onBasemapLoadFailed = { viewModel.onBasemapLoadFailed() }
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.cardSurface,
                border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader("Select Active Algorithm")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.routeAlgorithm == RouteAlgorithm.DIJKSTRA,
                            onClick = { viewModel.selectRouteAlgorithm(RouteAlgorithm.DIJKSTRA) },
                            label = { Text("Dijkstra") },
                            modifier = Modifier.testTag("algo_dijkstra_chip")
                        )
                        FilterChip(
                            selected = uiState.routeAlgorithm == RouteAlgorithm.A_STAR,
                            onClick = { viewModel.selectRouteAlgorithm(RouteAlgorithm.A_STAR) },
                            label = { Text("A* (A-Star)") },
                            modifier = Modifier.testTag("algo_astar_chip")
                        )
                    }

                    if (graph != null) {
                        SectionHeader("Start Waypoint")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            graph.nodes.forEach { node ->
                                FilterChip(
                                    selected = node.id == uiState.routeStartNodeId,
                                    onClick = { viewModel.selectRouteStart(node.id) },
                                    label = { Text(node.label) }
                                )
                            }
                        }

                        SectionHeader("Destination Waypoint")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            graph.nodes.forEach { node ->
                                FilterChip(
                                    selected = node.id == uiState.routeEndNodeId,
                                    onClick = { viewModel.selectRouteEnd(node.id) },
                                    label = { Text(node.label) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Show Graph Overlay on Cockpit Map",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkPrimary
                        )
                        Switch(
                            checked = uiState.showRouteOverlayOnMap,
                            onCheckedChange = { viewModel.setRouteOverlayVisible(it) }
                        )
                    }

                    Button(
                        onClick = { viewModel.runRouteCalculation() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("calculate_route_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Calculate ${if (uiState.routeAlgorithm == RouteAlgorithm.A_STAR) "A*" else "Dijkstra"} Route")
                    }
                }
            }

            if (comparison != null) {
                val (dRes, aRes) = comparison
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = colors.primaryAccent)
                            Text("Side-by-Side Comparison", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.secondaryAccent.copy(alpha = 0.12f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Dijkstra", style = MaterialTheme.typography.titleSmall, color = colors.secondaryAccent)
                                    Text(
                                        text = "Cost: ${String.format(Locale.US, "%.1f", dRes.totalCost)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = colors.inkSecondary
                                    )
                                    Text(
                                        text = "Explored: ${dRes.nodesExplored} nodes",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.routeAccent.copy(alpha = 0.12f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("A* (Heuristic)", style = MaterialTheme.typography.titleSmall, color = colors.routeAccent)
                                    Text(
                                        text = "Cost: ${String.format(Locale.US, "%.1f", aRes.totalCost)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = colors.inkSecondary
                                    )
                                    Text(
                                        text = "Explored: ${aRes.nodesExplored} nodes",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (result != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("route_result_card"),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.25.dp, colors.routeAccent)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AltRoute, contentDescription = null, tint = colors.routeAccent)
                            Text(
                                text = "${result.algorithmName} Active Path",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                        }
                        if (!result.found) {
                            Text("No connected route found between selected nodes.", color = colors.dangerAccent)
                        } else {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Cost: %.1f • Distance: %.1f m • Explored: %d",
                                    result.totalCost,
                                    result.totalDistanceMeters,
                                    result.nodesExplored
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                color = colors.inkSecondary
                            )
                            Text(
                                text = result.pathNodes.joinToString(" → ") { it.label },
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.routeAccent
                            )
                        }
                    }
                }
            }

            if (uiState.waypointMission != null) {
                val mission = uiState.waypointMission
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.TurnRight, contentDescription = null, tint = colors.amberAccent)
                            Text("Headland Turn Waypoints", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                        }
                        Text(
                            text = "Boustrophedon row ordering + Bezier U-turns sized by tractor turning radius (${Formatters.meters(uiState.tractorConfig.minTurningRadiusMeters, 1)}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                        Text(
                            text = "${mission.passCount} passes • ${mission.waypoints.size} waypoints • Work ${Formatters.meters(mission.totalWorkMeters, 0)} • Turns ${Formatters.meters(mission.totalHeadlandTurnMeters, 0)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = colors.inkPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Show Curved Headland Turns on Map",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkPrimary
                            )
                            Switch(
                                checked = uiState.showHeadlandTurns,
                                onCheckedChange = { viewModel.setHeadlandTurnsVisible(it) },
                                modifier = Modifier.testTag("headland_turns_switch")
                            )
                        }
                    }
                }
            }

            if (graph != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Farm Graph Connections & Costs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                        graph.edges.forEach { edge ->
                            val fromLabel = graph.nodeMap[edge.fromId]?.label ?: edge.fromId
                            val toLabel = graph.nodeMap[edge.toId]?.label ?: edge.toId
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "• %s ↔ %s • %.0f m × %.2fx = %.1f (%s)",
                                    fromLabel,
                                    toLabel,
                                    edge.distanceMeters,
                                    edge.costMultiplier,
                                    edge.weight,
                                    edge.surfaceLabel
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = colors.inkSecondary
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.cardSurface,
                border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.primaryAccent)
                        Text("Plain-English Explanation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    }
                    Text(
                        text = "• Nodes: Key field junctions (Gate, Pump, Culvert, Depot) converted from GPS coordinates.\n" +
                            "• Weights: Distance multiplied by ground difficulty (firm roads cost 1.0x; soft muddy spots cost 2.1x).\n" +
                            "• Dijkstra vs. A*: Both find the exact cheapest route, but A* uses straight-line distance toward the goal so it checks fewer dead-end nodes.\n" +
                            "• Not for crop rows: Parallel AB swaths cover the whole field at implement spacing using geometry, never Dijkstra or A*.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(AppConstants.Ui.BottomBarClearance))
        }
    }
}
