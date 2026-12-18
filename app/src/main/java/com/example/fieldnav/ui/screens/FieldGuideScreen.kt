// Package declaration: places the Plain-English Field Guide manual screen inside `ui.screens`.
package com.example.fieldnav.ui.screens

// Compose layouts, scrolling, circles/rounded cards, and Material 3 typography.
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
// Constants, section labels, nested top bar, and current theme palette.
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.ui.atoms.SectionHeader
import com.example.fieldnav.ui.organisms.NestedTopBar
import com.example.fieldnav.ui.theme.FieldNavColors

/**
 * Plain-English interactive Field Guide nested screen so any operator or non-developer
 * can understand every map color, cockpit button, and section in FieldNav Mini.
 */
@Composable
fun FieldGuideScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
    ) {
        NestedTopBar(
            title = "Field Guide",
            subtitle = "Plain-English Cab & Map Manual",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader("What Each Color on the Map Means")

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.cardSurface,
                border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegendRow(colors.primaryAccent, "Green Boundary", "Active field border loaded offline from GeoJSON")
                    LegendRow(colors.inkMuted, "Dashed Slate Plots", "Neighboring big-farm blocks filtered into your viewport")
                    LegendRow(colors.amberAccent, "Amber A–B Line", "Your straight reference line set by Points A & B")
                    LegendRow(colors.secondaryAccent, "Blue Parallel Lines", "Generated tractor work passes across the field")
                    LegendRow(colors.successAccent, "Bright Green Swath", "Closest guidance pass you are actively steering toward")
                    LegendRow(colors.amberAccent, "Orange Live Trail", "GPS path currently being recorded")
                    LegendRow(colors.trackAccent, "Teal Saved Track", "Completed drive loaded from local Room SQLite")
                    LegendRow(colors.routeAccent, "Purple Route", "Shortest headland path calculated in Route Lab")
                }
            }

            SectionHeader("Every Section Explained")

            GuideSectionCard(
                title = "1. Cockpit Tab (Main Tractor Screen)",
                body = "Your full-screen driving cab. The top floating pill shows your active field, GPS/Sim status dot, speed, and the 11-LED steering lightbar. Tap 'Set A' and 'Set B' to place points on the map (or tap 'Drop at Tractor'), tap 'Guide' to draw evenly spaced work passes, and tap 'Drive' or 'Device GPS' to start moving."
            )
            GuideSectionCard(
                title = "2. Expandable Cockpit Drawer",
                body = "Tap the handle above the bottom buttons to slide open extra tools: switch to real Device GPS, Save a recorded track, Reset navigation, inspect GPS accuracy and coordinates, or cycle between the 3 iOS themes."
            )
            GuideSectionCard(
                title = "3. Fields Tab → Field Detail",
                body = "Lists farm fields bundled offline in GeoJSON format. Tap any field card to open its detail page showing crop type, hectares/acres, polygon corners, GeoJSON properties, and ISO 11783-10 ISOBUS TASKDATA.XML export."
            )
            GuideSectionCard(
                title = "4. Tracks Tab → Track Detail",
                body = "Every drive you record with 'Rec ●' and save is stored in Room SQLite on your phone so it stays safe without internet. Tap any track to see duration, average speed, and distance, or overlay it on the Cockpit map."
            )
            GuideSectionCard(
                title = "5. Workspace → Tractor & Implement",
                body = "Set your tractor dimensions, implement width, and pass overlap. The app automatically spaces parallel guidance lines by (Working Width − Overlap), e.g., 4.0 m − 10 cm = 3.90 m."
            )
            GuideSectionCard(
                title = "6. Workspace → Route Lab (Dijkstra vs. A*)",
                body = "Compares two classic shortest-path graph algorithms along farm headlands and access tracks. Both find the lowest-cost route avoiding muddy spots, while A* explores fewer nodes using straight-line distance estimates."
            )
            GuideSectionCard(
                title = "7. Workspace → Settings & Cloud Sync",
                body = "Switch between iOS Daylight, CarPlay Dark, and Titanium Sage themes, toggle Online OpenStreetMap tiles vs. Offline Grid mode, and connect live OkHttp WebSocket & REST telemetry sync."
            )

            Spacer(modifier = Modifier.height(AppConstants.Ui.BottomBarClearance))
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String, description: String) {
    val colors = FieldNavColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )
        }
    }
}

@Composable
private fun GuideSectionCard(title: String, body: String) {
    val colors = FieldNavColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
        }
    }
}
