// Package declaration: nested drill-down screen for inspecting one recorded GPS track.
package com.example.fieldnav.ui.screens

// Compose layouts, scrolling, Material 3 dialogs/buttons, and local state (`remember`).
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
// Constants, formatters, track model, reusable metric tiles, and nested back header.
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.core.utils.Formatters
import com.example.fieldnav.domain.models.RecordedTrack
import com.example.fieldnav.ui.atoms.MetricTile
import com.example.fieldnav.ui.molecules.TrackPathThumbnail
import com.example.fieldnav.ui.organisms.NestedTopBar
import com.example.fieldnav.ui.theme.FieldNavColors

/**
 * Nested drill-down screen inside the Tracks tab showing full track telemetry,
 * GeoJSON path thumbnail, Cockpit map overlay toggle, and safe deletion confirmation.
 */
@Composable
fun TrackDetailScreen(
    track: RecordedTrack?,
    isDisplayedOnMap: Boolean,
    onBack: () -> Unit,
    onViewOnCockpitMap: (RecordedTrack) -> Unit,
    onDeleteTrack: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
    ) {
        NestedTopBar(
            title = track?.name ?: "Track Detail",
            subtitle = track?.fieldName,
            onBack = onBack
        )

        if (track == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Track not found", style = MaterialTheme.typography.titleMedium, color = colors.inkMuted)
            }
            return
        }

        val durationSec = ((track.endedAtMillis - track.startedAtMillis) / 1000.0).coerceAtLeast(1.0)
        val avgSpeedMps = track.distanceMeters / durationSec

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.cardSurface,
                border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TrackPathThumbnail(
                        points = track.points,
                        modifier = Modifier.size(92.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = Formatters.meters(track.distanceMeters, 1),
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.trackAccent
                        )
                        Text(
                            text = "Recorded ${Formatters.shortDateTime(track.endedAtMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                        Text(
                            text = "${track.points.size} GeoJSON LineString vertices",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkPrimary
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "DURATION",
                    value = Formatters.durationMmSs(track.startedAtMillis, track.endedAtMillis),
                    icon = Icons.Rounded.Schedule,
                    accent = colors.secondaryAccent,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "AVG SPEED",
                    value = Formatters.speedKmh(avgSpeedMps),
                    icon = Icons.Rounded.Speed,
                    accent = colors.primaryAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            MetricTile(
                label = "START GPS",
                value = track.points.firstOrNull()?.let { Formatters.coordinates(it) } ?: "N/A",
                icon = Icons.Rounded.Route,
                accent = colors.trackAccent,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onViewOnCockpitMap(track) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("view_track_${track.id}")
            ) {
                Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isDisplayedOnMap) "Active on Cockpit Map" else "Overlay on Cockpit Map")
            }

            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerAccent),
                border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.dangerAccent.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("delete_track_${track.id}")
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Delete Track")
            }

            Spacer(modifier = Modifier.height(AppConstants.Ui.BottomBarClearance))
        }
    }

    if (showDeleteConfirm && track != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete '${track.name}'?") },
            text = { Text("This permanently deletes the recorded GPS track from your local Room database.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteTrack(track.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.dangerAccent)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
