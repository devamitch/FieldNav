// Package declaration: larger cockpit HUD sections ("Organisms") combining Atoms and Molecules.
package com.example.fieldnav.ui.organisms

// Compose AnimatedVisibility smoothly slides open/closed the bottom cockpit telemetry drawer.
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
// Material Symbols icons for tractor controls (A/B flags, Play/Pause, Record, GPS, Reset, Theme).
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
// Constants, formatters, domain models, reusable Atoms/Molecules, and theme colors.
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.core.utils.Formatters
import com.example.fieldnav.domain.models.CockpitThemeMode
import com.example.fieldnav.domain.models.CrossTrackTelemetry
import com.example.fieldnav.domain.models.GpsSourceMode
import com.example.fieldnav.domain.models.GpsStatus
import com.example.fieldnav.domain.models.ImplementConfig
import com.example.fieldnav.domain.models.PlacementMode
import com.example.fieldnav.domain.models.RecordingStatus
import com.example.fieldnav.domain.models.TractorLocationState
import com.example.fieldnav.ui.atoms.AnimatedStatusDot
import com.example.fieldnav.ui.atoms.BouncingPillButton
import com.example.fieldnav.ui.atoms.GlassSurface
import com.example.fieldnav.ui.atoms.MetricTile
import com.example.fieldnav.ui.molecules.LedLightbarGauge
import com.example.fieldnav.ui.theme.FieldNavColors
import com.example.fieldnav.ui.theme.JetBrainsMonoFamily

/**
 * Clean, lightweight top cockpit HUD card with field selector, live GPS/speed badge,
 * and integrated Cross-Track steering bar.
 */
@Composable
fun CockpitTopCapsule(
    fieldName: String,
    tractor: TractorLocationState,
    crossTrack: CrossTrackTelemetry?,
    recordingStatus: RecordingStatus,
    livePointsCount: Int,
    basemapFallbackActive: Boolean,
    onSelectFieldClick: () -> Unit,
    onOpenGuideClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    val (statusLabel, statusColor, isLive) = when (tractor.status) {
        GpsStatus.SIMULATING -> Triple("SIM", colors.secondaryAccent, true)
        GpsStatus.SIMULATION_PAUSED -> Triple("PAUSED", colors.inkMuted, false)
        GpsStatus.DEVICE_LOCKED -> Triple("GPS", colors.successAccent, true)
        GpsStatus.DEVICE_SEARCHING -> Triple("SEARCH", colors.amberAccent, true)
        GpsStatus.PERMISSION_REQUIRED -> Triple("PERM", colors.dangerAccent, false)
        GpsStatus.GPS_UNAVAILABLE -> Triple("NO GPS", colors.dangerAccent, false)
    }

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("telemetry_hud_card"),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onSelectFieldClick,
                    shape = RoundedCornerShape(999.dp),
                    color = colors.cardElevated,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("select_field_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = "Field",
                            tint = colors.primaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = fieldName,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Switch field",
                            tint = colors.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        AnimatedStatusDot(color = statusColor, pulsing = isLive)
                        Text(
                            text = "$statusLabel ${Formatters.speedKmh(tractor.speedMps)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (recordingStatus != RecordingStatus.IDLE) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.dangerAccent.copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AnimatedStatusDot(
                                color = colors.dangerAccent,
                                pulsing = recordingStatus == RecordingStatus.RECORDING
                            )
                            Text(
                                text = "$livePointsCount",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                color = colors.dangerAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onOpenGuideClick,
                    modifier = Modifier.testTag("open_field_guide_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HelpOutline,
                        contentDescription = "Field guide",
                        tint = colors.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (basemapFallbackActive) {
                Text(
                    text = "Offline canvas • Field boundaries & guidance active",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted
                )
            }

            if (tractor.sourceMode == GpsSourceMode.DEVICE_GPS &&
                tractor.status == GpsStatus.DEVICE_LOCKED &&
                !tractor.isInsideActiveField
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.amberAccent.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Device GPS is outside this field boundary (showing true location).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            LedLightbarGauge(crossTrack = crossTrack)
        }
    }
}

/**
 * Snappy, lightweight 2-detent cockpit bottom drawer without heavy layout-measurement springs.
 */
@Composable
fun CockpitBottomDrawer(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    pointASet: Boolean,
    pointBSet: Boolean,
    hasGuidance: Boolean,
    placementMode: PlacementMode,
    tractor: TractorLocationState,
    implement: ImplementConfig,
    crossTrack: CrossTrackTelemetry?,
    recordingStatus: RecordingStatus,
    themeMode: CockpitThemeMode,
    onBeginSetA: () -> Unit,
    onBeginSetB: () -> Unit,
    onGenerateGuidance: () -> Unit,
    onToggleSim: () -> Unit,
    onRequestDeviceGps: () -> Unit,
    onToggleRecord: () -> Unit,
    onSaveTrack: () -> Unit,
    onRequestReset: () -> Unit,
    onCycleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    val isSimulating = tractor.sourceMode == GpsSourceMode.SIMULATOR &&
        tractor.status == GpsStatus.SIMULATING
    val isRecording = recordingStatus == RecordingStatus.RECORDING
    val isPausedRec = recordingStatus == RecordingStatus.PAUSED

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cockpit_control_panel"),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleExpanded)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (expanded) "Controls & Telemetry" else "More Controls",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted
                )
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.hairline)
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                    contentDescription = if (expanded) "Collapse controls" else "Expand controls",
                    tint = colors.inkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BouncingPillButton(
                    label = if (pointASet) "A ✓" else "Set A",
                    icon = Icons.Rounded.Flag,
                    active = placementMode == PlacementMode.SET_POINT_A,
                    accentColor = colors.amberAccent,
                    onClick = onBeginSetA,
                    testTag = "set_point_a_button",
                    modifier = Modifier.weight(1f)
                )
                BouncingPillButton(
                    label = if (pointBSet) "B ✓" else "Set B",
                    icon = Icons.Rounded.Flag,
                    active = placementMode == PlacementMode.SET_POINT_B,
                    accentColor = colors.amberAccent,
                    onClick = onBeginSetB,
                    testTag = "set_point_b_button",
                    modifier = Modifier.weight(1f)
                )
                BouncingPillButton(
                    label = "Guide",
                    icon = Icons.Rounded.Straighten,
                    active = hasGuidance,
                    accentColor = colors.secondaryAccent,
                    onClick = onGenerateGuidance,
                    testTag = "generate_guidance_button",
                    modifier = Modifier.weight(1.05f)
                )
                BouncingPillButton(
                    label = if (isSimulating) "Pause" else "Drive",
                    icon = if (isSimulating) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    active = isSimulating,
                    accentColor = colors.primaryAccent,
                    onClick = onToggleSim,
                    testTag = "simulate_tractor_button",
                    modifier = Modifier.weight(1f)
                )
                BouncingPillButton(
                    label = if (isRecording) "Rec ●" else if (isPausedRec) "Res" else "Rec",
                    icon = if (isRecording) Icons.Rounded.Pause else Icons.Rounded.FiberManualRecord,
                    active = isRecording || isPausedRec,
                    accentColor = colors.dangerAccent,
                    onClick = onToggleRecord,
                    testTag = "record_track_button",
                    modifier = Modifier.weight(0.95f)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(AppConstants.Motion.fastTween()) + fadeIn(AppConstants.Motion.fastTween()),
                exit = shrinkVertically(AppConstants.Motion.fastTween()) + fadeOut(AppConstants.Motion.fastTween())
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BouncingPillButton(
                            label = "Device GPS",
                            icon = Icons.Rounded.GpsFixed,
                            active = tractor.sourceMode == GpsSourceMode.DEVICE_GPS,
                            accentColor = colors.secondaryAccent,
                            onClick = onRequestDeviceGps,
                            testTag = "device_gps_button",
                            modifier = Modifier.weight(1.1f)
                        )
                        BouncingPillButton(
                            label = "Save Track",
                            icon = Icons.Rounded.Save,
                            accentColor = colors.primaryAccent,
                            onClick = onSaveTrack,
                            testTag = "save_track_button",
                            modifier = Modifier.weight(1.05f)
                        )
                        BouncingPillButton(
                            label = "Reset",
                            icon = Icons.Rounded.Refresh,
                            accentColor = colors.dangerAccent,
                            onClick = onRequestReset,
                            testTag = "reset_navigation_button",
                            modifier = Modifier.weight(0.85f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "ACCURACY",
                            value = Formatters.accuracyMeters(tractor.accuracyMeters),
                            icon = Icons.Rounded.GpsFixed,
                            accent = colors.secondaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "SWATH STEP",
                            value = Formatters.meters(implement.effectiveSpacingMeters),
                            icon = Icons.Rounded.Straighten,
                            accent = colors.primaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "COORDINATES",
                            value = Formatters.coordinates(tractor.position),
                            icon = Icons.Rounded.Speed,
                            accent = colors.amberAccent,
                            modifier = Modifier.weight(1.35f)
                        )
                        Surface(
                            onClick = onCycleTheme,
                            shape = RoundedCornerShape(12.dp),
                            color = colors.cardElevated,
                            border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_theme_cycle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = "Switch theme", tint = colors.routeAccent, modifier = Modifier.size(16.dp))
                                Column {
                                    Text("THEME", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
                                    Text(themeMode.displayName, style = MaterialTheme.typography.labelMedium, color = colors.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    if (crossTrack != null) {
                        Text(
                            text = "Heading: ${Formatters.headingDegrees(crossTrack.currentHeadingDegrees)} • Target: ${Formatters.headingDegrees(crossTrack.desiredHeadingDegrees)} • Swath #${crossTrack.activeSwathIndex}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = colors.inkSecondary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Crisp nested top navigation header.
 */
@Composable
fun NestedTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val colors = FieldNavColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.canvas
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("nested_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.primaryAccent
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
