// Package declaration: nested machine setup screen inside `ui.screens`.
package com.example.fieldnav.ui.screens

// Compose scrollables, chips, Material 3 numeric text fields, and `LaunchedEffect` sync.
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
// App constants, domain vehicle models, swath diagram widget, stepper inputs, and top bar.
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.domain.models.ImplementConfig
import com.example.fieldnav.domain.models.TractorConfig
import com.example.fieldnav.ui.atoms.SectionHeader
import com.example.fieldnav.ui.molecules.ImplementSwathDiagram
import com.example.fieldnav.ui.molecules.StepperFieldRow
import com.example.fieldnav.ui.organisms.NestedTopBar
import com.example.fieldnav.ui.theme.FieldNavColors
import java.util.Locale
import kotlin.math.roundToInt

/** Quick-fill farm implement template (e.g., 3m sprayer or 8m wide boom). */
private data class ImplementPreset(
    val label: String,
    val name: String,
    val widthMeters: Double,
    val overlapCm: Int
)

private val PRESETS = listOf(
    ImplementPreset("3m Sprayer", "Boom Sprayer 3m", 3.0, 10),
    ImplementPreset("4m Harrow", "FieldMaster Harrow 4m", 4.0, 10),
    ImplementPreset("6m Seeder", "Precision Seeder 6m", 6.0, 15),
    ImplementPreset("8m Boom", "Wide Boom 8m", 8.0, 20)
)

/**
 * Nested screen inside the Workspace tab for configuring tractor dimensions,
 * implement working width, overlap, and live effective swath spacing.
 */
@Composable
fun VehiclesScreen(
    tractorConfig: TractorConfig,
    implementConfig: ImplementConfig,
    onBack: () -> Unit,
    onSaveConfig: (TractorConfig, ImplementConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    var tractorName by remember { mutableStateOf(tractorConfig.name) }
    var tractorWidth by remember { mutableStateOf(tractorConfig.widthMeters.toString()) }
    var tractorLength by remember { mutableStateOf(tractorConfig.lengthMeters.toString()) }
    var turningRadius by remember { mutableStateOf(tractorConfig.minTurningRadiusMeters.toString()) }

    var implementName by remember { mutableStateOf(implementConfig.name) }
    var workingWidth by remember { mutableStateOf(implementConfig.workingWidthMeters.toString()) }
    var overlapCm by remember { mutableStateOf((implementConfig.overlapMeters * 100.0).roundToInt().toString()) }
    var offsetMeters by remember { mutableStateOf(implementConfig.offsetMeters.toString()) }

    LaunchedEffect(tractorConfig, implementConfig) {
        tractorName = tractorConfig.name
        tractorWidth = tractorConfig.widthMeters.toString()
        tractorLength = tractorConfig.lengthMeters.toString()
        turningRadius = tractorConfig.minTurningRadiusMeters.toString()
        implementName = implementConfig.name
        workingWidth = implementConfig.workingWidthMeters.toString()
        overlapCm = (implementConfig.overlapMeters * 100.0).roundToInt().toString()
        offsetMeters = implementConfig.offsetMeters.toString()
    }

    val widthVal = workingWidth.toDoubleOrNull()?.coerceIn(0.5, 36.0) ?: 4.0
    val overlapMetersVal = ((overlapCm.toDoubleOrNull() ?: 10.0) / 100.0).coerceIn(0.0, widthVal - 0.5)
    val effectiveSpacing = (widthVal - overlapMetersVal).coerceAtLeast(0.5)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
    ) {
        NestedTopBar(
            title = "Tractor & Implement",
            subtitle = "Swath Spacing & Cab Geometry",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Set implement working width and pass overlap. Parallel guidance lines space automatically by (Width − Overlap).",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted
            )

            ImplementSwathDiagram(
                workingWidthMeters = widthVal,
                overlapMeters = overlapMetersVal,
                effectiveSpacingMeters = effectiveSpacing
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader("Quick Implement Presets")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PRESETS.forEach { preset ->
                        AssistChip(
                            onClick = {
                                implementName = preset.name
                                workingWidth = String.format(Locale.US, "%.1f", preset.widthMeters)
                                overlapCm = preset.overlapCm.toString()
                            },
                            label = { Text(preset.label) }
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
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Build, contentDescription = null, tint = colors.primaryAccent)
                        Text("Implement Swath Setup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    }
                    OutlinedTextField(
                        value = implementName,
                        onValueChange = { implementName = it },
                        label = { Text("Implement Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    StepperFieldRow(
                        value = workingWidth,
                        onValueChange = { workingWidth = it },
                        label = "Working Width (m)",
                        onDecrement = {
                            val next = (widthVal - 0.5).coerceAtLeast(1.0)
                            workingWidth = String.format(Locale.US, "%.1f", next)
                        },
                        onIncrement = {
                            val next = (widthVal + 0.5).coerceAtMost(24.0)
                            workingWidth = String.format(Locale.US, "%.1f", next)
                        },
                        keyboardType = KeyboardType.Decimal,
                        testTag = "implement_width_input"
                    )

                    val curCm = overlapCm.toIntOrNull() ?: 10
                    StepperFieldRow(
                        value = overlapCm,
                        onValueChange = { overlapCm = it },
                        label = "Overlap (cm)",
                        onDecrement = { overlapCm = (curCm - 5).coerceAtLeast(0).toString() },
                        onIncrement = { overlapCm = (curCm + 5).coerceAtMost(100).toString() },
                        keyboardType = KeyboardType.Number,
                        testTag = "implement_overlap_input"
                    )

                    OutlinedTextField(
                        value = offsetMeters,
                        onValueChange = { offsetMeters = it },
                        label = { Text("Lateral Hitch Offset (m, +right / -left)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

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
                        Icon(Icons.Rounded.Agriculture, contentDescription = null, tint = colors.primaryAccent)
                        Text("Tractor Geometry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    }
                    OutlinedTextField(
                        value = tractorName,
                        onValueChange = { tractorName = it },
                        label = { Text("Tractor Model") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = tractorWidth,
                            onValueChange = { tractorWidth = it },
                            label = { Text("Width (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tractorLength,
                            onValueChange = { tractorLength = it },
                            label = { Text("Length (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = turningRadius,
                        onValueChange = { turningRadius = it },
                        label = { Text("Min Turning Radius (m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Button(
                onClick = {
                    val updatedTractor = TractorConfig(
                        name = tractorName.ifBlank { "Tractor" },
                        widthMeters = tractorWidth.toDoubleOrNull()?.coerceIn(0.8, 8.0) ?: 2.2,
                        lengthMeters = tractorLength.toDoubleOrNull()?.coerceIn(1.5, 12.0) ?: 4.1,
                        minTurningRadiusMeters = turningRadius.toDoubleOrNull()?.coerceIn(1.5, 20.0) ?: 4.5
                    )
                    val updatedImplement = ImplementConfig(
                        name = implementName.ifBlank { "Implement" },
                        workingWidthMeters = widthVal,
                        overlapMeters = overlapMetersVal,
                        offsetMeters = offsetMeters.toDoubleOrNull()?.coerceIn(-10.0, 10.0) ?: 0.0
                    )
                    onSaveConfig(updatedTractor, updatedImplement)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_vehicle_config_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save & Update Guidance Lines")
            }

            Spacer(modifier = Modifier.height(AppConstants.Ui.BottomBarClearance))
        }
    }
}
