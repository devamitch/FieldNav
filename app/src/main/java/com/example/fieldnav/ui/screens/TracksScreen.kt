// Package declaration: places the Tracks tab list screen inside `ui.screens`.
package com.example.fieldnav.ui.screens

// Compose LazyColumn renders only visible rows so long lists of saved drives stay fast.
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
// Constants, distance/duration formatters, domain Track model, and mini canvas thumbnail.
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.core.utils.Formatters
import com.example.fieldnav.domain.models.RecordedTrack
import com.example.fieldnav.ui.atoms.SectionHeader
import com.example.fieldnav.ui.molecules.TrackPathThumbnail
import com.example.fieldnav.ui.theme.FieldNavColors
import com.example.fieldnav.ui.theme.JetBrainsMonoFamily

/**
 * Tab 3 Root: iOS grouped list of Room SQLite-saved GPS drives. Tapping any card
 * opens the nested TrackDetailScreen.
 */
@Composable
fun TracksScreen(
    tracks: List<RecordedTrack>,
    selectedTrackId: Long?,
    onOpenTrackDetail: (Long) -> Unit,
    onClearOverlay: () -> Unit,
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tracks", style = MaterialTheme.typography.displaySmall, color = colors.inkPrimary)
                    Text(
                        text = "Offline GPS drives stored in Room SQLite.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted
                    )
                }
                if (selectedTrackId != null) {
                    OutlinedButton(onClick = onClearOverlay) {
                        Text("Hide Overlay")
                    }
                }
            }
        }

        if (tracks.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Route,
                            contentDescription = "No tracks",
                            tint = colors.trackAccent,
                            modifier = Modifier.size(44.dp)
                        )
                        Text("No Saved Tracks Yet", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
                        Text(
                            text = "Open Cockpit, tap Drive (or GPS), tap Rec ●, drive for a few seconds, then expand the bottom sheet and tap Save Track.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                    }
                }
            }
        } else {
            item {
                SectionHeader("Recorded Drives (${tracks.size})")
            }

            items(tracks, key = { it.id }) { track ->
                val isSelected = track.id == selectedTrackId

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(
                        if (isSelected) 1.5.dp else AppConstants.Ui.HairlineWidth,
                        if (isSelected) colors.trackAccent else colors.hairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = { onOpenTrackDetail(track.id) })
                        .testTag("saved_track_card_${track.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TrackPathThumbnail(points = track.points)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = track.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "${track.fieldName} • ${Formatters.shortDateTime(track.endedAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted
                            )
                            Text(
                                text = "${Formatters.meters(track.distanceMeters, 1)} • ${track.points.size} pts • ${Formatters.durationMmSs(track.startedAtMillis, track.endedAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = colors.trackAccent
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Inspect track",
                            tint = colors.inkMuted
                        )
                    }
                }
            }
        }
    }
}
