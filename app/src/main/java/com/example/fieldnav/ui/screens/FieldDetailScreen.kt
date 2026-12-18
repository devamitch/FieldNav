// Package declaration: nested field inspection screen inside the Fields tab.
package com.example.fieldnav.ui.screens

// Compose layout & Material 3 components for building the field summary cards.
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.SquareFoot
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.core.utils.Formatters
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.ui.atoms.MetricTile
import com.example.fieldnav.ui.atoms.SectionHeader
import com.example.fieldnav.ui.molecules.FieldPolygonThumbnail
import com.example.fieldnav.ui.organisms.NestedTopBar
import com.example.fieldnav.ui.theme.FieldNavColors
import com.example.fieldnav.ui.theme.JetBrainsMonoFamily

/**
 * Nested drill-down screen inside the Fields tab showing polygon geometry,
 * retained GeoJSON properties, live ISO 11783-10 ISOBUS-GEO XML export, and Cockpit launch.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FieldDetailScreen(
    field: FieldBoundary?,
    isActive: Boolean,
    onBack: () -> Unit,
    onLoadInCockpit: (String) -> Unit,
    isobusXmlPreview: String = "",
    onTestIsobusRoundTrip: (() -> String)? = null,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    var showIsoXml by remember { mutableStateOf(false) }
    var isobusStatus by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
    ) {
        NestedTopBar(
            title = field?.name ?: "Field Detail",
            subtitle = field?.region,
            onBack = onBack
        )

        if (field == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Field not found", style = MaterialTheme.typography.titleMedium, color = colors.inkMuted)
            }
            return
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Summary Card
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
                    FieldPolygonThumbnail(
                        outerRing = field.outerRing,
                        modifier = Modifier.size(92.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = Formatters.areaHectaresAndAcres(field.areaHectares),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryAccent
                        )
                        Text(
                            text = "Crop: ${field.cropType}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "${(field.outerRing.size - 1).coerceAtLeast(3)} boundary corners",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "CENTER GPS",
                    value = Formatters.coordinates(field.centroid),
                    icon = Icons.Rounded.LocationOn,
                    accent = colors.secondaryAccent,
                    modifier = Modifier.weight(1.3f)
                )
                MetricTile(
                    label = "CROP",
                    value = field.cropType,
                    icon = Icons.Rounded.Agriculture,
                    accent = colors.primaryAccent,
                    modifier = Modifier.weight(0.9f)
                )
            }

            MetricTile(
                label = "ASSET FILE",
                value = field.assetFileName.ifBlank { "bundled-geojson" },
                icon = Icons.Rounded.SquareFoot,
                accent = colors.amberAccent,
                modifier = Modifier.fillMaxWidth()
            )

            if (field.properties.isNotEmpty()) {
                SectionHeader("GeoJSON Properties")
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        field.properties.forEach { (k, v) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.cardElevated
                            ) {
                                Text(
                                    text = "$k: $v",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = colors.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(18.dp))
                        Text("How GeoJSON Works Here", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                    }
                    Text(
                        text = "GeoJSON stores [longitude, latitude] coordinates in a closed Polygon ring. Our parser validates the ring and converts it into flat local metres before computing parallel guidance lines.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                }
            }

            if (isobusXmlPreview.isNotBlank()) {
                SectionHeader("ISOBUS-GEO (ISO 11783-10)")
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, tint = colors.routeAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = "TASKDATA.XML Tractor Exchange",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary
                            )
                        }
                        Text(
                            text = "Real tractor cab terminals read <PFD> (Partfield), <PLN> (Polygon), and <GPN> (AB Line width in mm). Verify round-trip export & import below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { showIsoXml = !showIsoXml },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("toggle_isoxml_preview_button")
                            ) {
                                Text(if (showIsoXml) "Hide XML" else "Inspect XML")
                            }
                            if (onTestIsobusRoundTrip != null) {
                                FilledTonalButton(
                                    onClick = { isobusStatus = onTestIsobusRoundTrip.invoke() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("verify_isoxml_button")
                                ) {
                                    Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Verify Round-Trip")
                                }
                            }
                        }
                        if (isobusStatus != null) {
                            Text(
                                text = isobusStatus.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primaryAccent
                            )
                        }
                        if (showIsoXml) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.cardElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = isobusXmlPreview,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = colors.inkPrimary,
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onLoadInCockpit(field.id) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("load_field_${field.id}")
            ) {
                Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isActive) "Open Active Field in Cockpit" else "Load Field into Cockpit")
            }

            Spacer(modifier = Modifier.height(AppConstants.Ui.BottomBarClearance))
        }
    }
}
