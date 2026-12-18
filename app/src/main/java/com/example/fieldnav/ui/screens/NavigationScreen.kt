// Package declaration: places the main Tractor Cockpit screen inside `ui.screens`.
package com.example.fieldnav.ui.screens

// Android Manifest permission constants + Compose runtime permission dialog launcher.
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
// Lightweight fade animation for contextual banners without heavy layout thrashing.
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.core.utils.Formatters
import com.example.fieldnav.domain.models.MapStyleMode
import com.example.fieldnav.domain.models.PlacementMode
import com.example.fieldnav.mapping.MapLibreMapView
import com.example.fieldnav.mapping.MapRenderData
import com.example.fieldnav.ui.FieldNavViewModel
import com.example.fieldnav.ui.NavigationUiState
import com.example.fieldnav.ui.atoms.BouncingIconCircle
import com.example.fieldnav.ui.atoms.GlassSurface
import com.example.fieldnav.ui.molecules.FieldPolygonThumbnail
import com.example.fieldnav.ui.organisms.CockpitBottomDrawer
import com.example.fieldnav.ui.organisms.CockpitTopCapsule
import com.example.fieldnav.ui.theme.FieldNavColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavigationScreen(
    uiState: NavigationUiState,
    viewModel: FieldNavViewModel,
    onOpenGuide: () -> Unit,
    bottomBarInsetPadding: Boolean = true,
    isCockpitVisible: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    var drawerExpanded by remember { mutableStateOf(false) }
    var showFieldPicker by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var trackNameInput by remember { mutableStateOf("") }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
    }

    val effectiveStyleMode = if (uiState.basemapFallbackActive) {
        MapStyleMode.OFFLINE_FALLBACK
    } else {
        uiState.appSettings.mapStyleMode
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Full-bleed MapLibre canvas (OpenGL vector/raster map with cached GeoJSON layers)
        MapLibreMapView(
            renderData = MapRenderData(
                field = uiState.activeField,
                nearbyFields = uiState.nearbyFields,
                guidancePlan = uiState.guidancePlan,
                activeSwathIndex = uiState.crossTrack?.activeSwathIndex,
                pointA = uiState.pointA,
                pointB = uiState.pointB,
                tractorPosition = uiState.tractorLocation.position,
                tractorBearingDegrees = uiState.tractorLocation.bearingDegrees,
                liveTrackPoints = uiState.liveTrackPoints,
                savedTrackPoints = uiState.selectedSavedTrack?.points.orEmpty(),
                routeGraph = uiState.routeGraph,
                routeResult = uiState.routeResult,
                showRouteOverlay = uiState.showRouteOverlayOnMap,
                waypointMission = uiState.waypointMission,
                showHeadlandTurns = uiState.showHeadlandTurns
            ),
            styleMode = effectiveStyleMode,
            themeMode = uiState.appSettings.themeMode,
            tileUrlTemplate = uiState.appSettings.osmTileUrlTemplate,
            cameraTarget = uiState.cameraTarget,
            cameraZoom = uiState.cameraZoom,
            cameraMoveNonce = uiState.cameraMoveNonce,
            onMapClick = { tapped -> viewModel.onMapTapped(tapped) },
            onBasemapLoadFailed = { viewModel.onBasemapLoadFailed() },
            isVisible = isCockpitVisible,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Floating Top HUD + Contextual Banners (only composed while Cockpit tab is visible)
        if (isCockpitVisible) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CockpitTopCapsule(
                fieldName = uiState.activeField?.name ?: "Select Field",
                tractor = uiState.tractorLocation,
                crossTrack = uiState.crossTrack,
                recordingStatus = uiState.recordingStatus,
                livePointsCount = uiState.liveTrackPoints.size,
                basemapFallbackActive = uiState.basemapFallbackActive,
                onSelectFieldClick = { showFieldPicker = true },
                onOpenGuideClick = onOpenGuide
            )

            AnimatedVisibility(
                visible = uiState.placementMode != PlacementMode.NONE,
                enter = fadeIn(AppConstants.Motion.fastTween()),
                exit = fadeOut(AppConstants.Motion.fastTween())
            ) {
                GlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    borderColor = colors.amberAccent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val ptLabel = if (uiState.placementMode == PlacementMode.SET_POINT_A) "Point A" else "Point B"
                        Text(
                            text = "Tap map to set $ptLabel",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { viewModel.dropPointAtTractor() },
                            modifier = Modifier.testTag("drop_ab_at_tractor_button")
                        ) {
                            Text("Drop at Tractor")
                        }
                        IconButton(onClick = { viewModel.cancelPlacementMode() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel placement", tint = colors.inkMuted)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.statusBanner != null && uiState.placementMode == PlacementMode.NONE,
                enter = fadeIn(AppConstants.Motion.fastTween()),
                exit = fadeOut(AppConstants.Motion.fastTween())
            ) {
                GlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = uiState.statusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.dismissBanner() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = colors.inkMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // 3. Right Floating Glass Map Tools
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BouncingIconCircle(
                icon = Icons.Rounded.CropFree,
                contentDescription = "Center on field",
                tint = colors.primaryAccent,
                onClick = { viewModel.recenterOnField() },
                testTag = "recenter_field_button"
            )
            BouncingIconCircle(
                icon = Icons.Rounded.MyLocation,
                contentDescription = "Follow tractor",
                tint = colors.secondaryAccent,
                onClick = { viewModel.recenterOnTractor() },
                testTag = "recenter_tractor_button"
            )
            BouncingIconCircle(
                icon = Icons.Rounded.Palette,
                contentDescription = "Cycle cockpit theme",
                tint = colors.routeAccent,
                onClick = { viewModel.cycleThemeMode() },
                testTag = "cycle_theme_fab"
            )
        }

        // 4. Expandable Apple-Maps Style Bottom Sheet above Floating Tab Bar
        val bottomClearance = if (bottomBarInsetPadding) AppConstants.Ui.BottomBarClearance else 12.dp
        CockpitBottomDrawer(
            expanded = drawerExpanded,
            onToggleExpanded = { drawerExpanded = !drawerExpanded },
            pointASet = uiState.pointA != null,
            pointBSet = uiState.pointB != null,
            hasGuidance = uiState.guidancePlan != null,
            placementMode = uiState.placementMode,
            tractor = uiState.tractorLocation,
            implement = uiState.implementConfig,
            crossTrack = uiState.crossTrack,
            recordingStatus = uiState.recordingStatus,
            themeMode = uiState.appSettings.themeMode,
            onBeginSetA = {
                drawerExpanded = false
                viewModel.beginSetPointA()
            },
            onBeginSetB = {
                drawerExpanded = false
                viewModel.beginSetPointB()
            },
            onGenerateGuidance = { viewModel.generateGuidance() },
            onToggleSim = { viewModel.toggleSimulation() },
            onRequestDeviceGps = {
                if (viewModel.hasDeviceLocationPermission()) {
                    viewModel.activateDeviceGps()
                } else {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            },
            onToggleRecord = {
                if (uiState.recordingStatus == com.example.fieldnav.domain.models.RecordingStatus.RECORDING) {
                    viewModel.pauseRecording()
                } else {
                    viewModel.startOrResumeRecording()
                }
            },
            onSaveTrack = {
                trackNameInput = "Pass ${uiState.savedTracks.size + 1}"
                showSaveDialog = true
            },
            onRequestReset = { showResetConfirm = true },
            onCycleTheme = { viewModel.cycleThemeMode() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 12.dp, end = 12.dp, bottom = bottomClearance)
        )
        }
    }

    if (showFieldPicker) {
        ModalBottomSheet(
            onDismissRequest = { showFieldPicker = false },
            containerColor = colors.cardSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Field", style = MaterialTheme.typography.titleLarge, color = colors.inkPrimary)
                uiState.availableFields.forEach { field ->
                    val isSelected = field.id == uiState.activeField?.id
                    Surface(
                        onClick = {
                            viewModel.selectField(field.id)
                            showFieldPicker = false
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) colors.tabActivePill else colors.cardElevated.copy(alpha = 0.6f),
                        border = BorderStroke(
                            AppConstants.Ui.HairlineWidth,
                            if (isSelected) colors.primaryAccent else colors.hairline
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FieldPolygonThumbnail(outerRing = field.outerRing)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(field.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                                Text("${field.region} • ${field.cropType}", style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
                                Text(Formatters.areaHectaresAndAcres(field.areaHectares), style = MaterialTheme.typography.labelMedium, color = colors.primaryAccent)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Recorded Track") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${uiState.liveTrackPoints.size} GPS points • ${Formatters.meters(uiState.liveTrackDistanceMeters, 1)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = trackNameInput,
                        onValueChange = { trackNameInput = it },
                        label = { Text("Track Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCurrentTrack(trackNameInput)
                        showSaveDialog = false
                    },
                    modifier = Modifier.testTag("confirm_save_track_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Navigation?") },
            text = { Text("Clears current A/B points, parallel lines, and unsaved trail. Saved tracks remain safe.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetNavigation()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.dangerAccent)
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
