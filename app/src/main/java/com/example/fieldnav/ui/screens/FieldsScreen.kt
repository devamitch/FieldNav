// Package declaration: places the Fields tab list screen inside `ui.screens`.
package com.example.fieldnav.ui.screens

// Compose LazyColumn renders scrollable lists efficiently (like React Native FlatList).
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
// Constants, human-readable formatters, field domain model, and UI atoms/molecules.
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.core.utils.Formatters
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.ui.atoms.SectionHeader
import com.example.fieldnav.ui.molecules.FieldPolygonThumbnail
import com.example.fieldnav.ui.theme.FieldNavColors

/**
 * Tab 2 Root: iOS grouped list of offline GeoJSON farm plots. Tapping any card
 * opens the nested FieldDetailScreen to inspect boundaries or export ISOBUS XML.
 */
@Composable
fun FieldsScreen(
    fields: List<FieldBoundary>,
    activeFieldId: String?,
    warnings: List<String>,
    onOpenFieldDetail: (String) -> Unit,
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
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Fields",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.inkPrimary
                )
                Text(
                    text = "Tap any field to inspect its GeoJSON boundary and load it in the cockpit.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted
                )
            }
        }

        if (warnings.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.dangerAccent.copy(alpha = 0.12f),
                    border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.dangerAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("GeoJSON Warnings", style = MaterialTheme.typography.titleSmall, color = colors.dangerAccent)
                        warnings.forEach { warn ->
                            Text("• $warn", style = MaterialTheme.typography.bodySmall, color = colors.inkPrimary)
                        }
                    }
                }
            }
        }

        item {
            SectionHeader("Bundled Offline Fields (${fields.size})")
        }

        if (fields.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Terrain, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No GeoJSON fields available", style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted)
                    }
                }
            }
        } else {
            items(fields, key = { it.id }) { field ->
                val isActive = field.id == activeFieldId

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(
                        if (isActive) 1.5.dp else AppConstants.Ui.HairlineWidth,
                        if (isActive) colors.primaryAccent else colors.hairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = { onOpenFieldDetail(field.id) })
                        .testTag("field_card_${field.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FieldPolygonThumbnail(outerRing = field.outerRing)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = field.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary
                                )
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Active field",
                                        tint = colors.primaryAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${field.cropType} • ${field.region}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted
                            )
                            Text(
                                text = Formatters.areaHectaresAndAcres(field.areaHectares),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primaryAccent
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Inspect field",
                            tint = colors.inkMuted
                        )
                    }
                }
            }
        }
    }
}
