// Package declaration: mid-level reusable UI widgets ("Molecules") inside `ui.molecules`.
package com.example.fieldnav.ui.molecules

// Jetpack Compose Canvas draws custom tractor thumbnails, lightbars, and implement swath diagrams.
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
// Material Symbols rounded icons (AutoMirrored flips arrows automatically on right-to-left languages).
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
// App constants, formatters, domain models, geospatial projection, and theme tokens.
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.core.utils.Formatters
import com.example.fieldnav.domain.models.CrossTrackSide
import com.example.fieldnav.domain.models.CrossTrackTelemetry
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.geo.CoordinateConverter
import com.example.fieldnav.ui.theme.FieldNavColors
import com.example.fieldnav.ui.theme.JetBrainsMonoFamily
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Lightweight, theme-integrated 11-segment LED Lightbar gauge for Cross-Track Error.
 * Zero per-LED color animation allocations so GPS updates stay instantaneous and cool.
 */
@Composable
fun LedLightbarGauge(
    crossTrack: CrossTrackTelemetry?,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.lightbarBg,
        modifier = modifier
            .fillMaxWidth()
            .testTag("cross_track_indicator")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (crossTrack == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Guidance Standby",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkMuted
                    )
                    Text(
                        text = "Set A & B → Guide",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primaryAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                val (cueText, cueColor) = when (crossTrack.side) {
                    CrossTrackSide.ON_LINE -> "ON LINE" to colors.successAccent
                    CrossTrackSide.STEER_LEFT -> "STEER LEFT" to if (crossTrack.distanceMeters > 1.5) colors.dangerAccent else colors.amberAccent
                    CrossTrackSide.STEER_RIGHT -> "STEER RIGHT" to if (crossTrack.distanceMeters > 1.5) colors.dangerAccent else colors.amberAccent
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        when (crossTrack.side) {
                            CrossTrackSide.ON_LINE -> Icon(Icons.Rounded.CheckCircle, "On line", tint = cueColor, modifier = Modifier.size(16.dp))
                            CrossTrackSide.STEER_LEFT -> Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Steer left", tint = cueColor, modifier = Modifier.size(16.dp))
                            CrossTrackSide.STEER_RIGHT -> Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Steer right", tint = cueColor, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = cueText,
                            style = MaterialTheme.typography.labelMedium,
                            color = cueColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = Formatters.meters(crossTrack.distanceMeters),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Text(
                        text = "#${crossTrack.activeSwathIndex} • ${Formatters.headingDegrees(crossTrack.currentHeadingDegrees)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkMuted,
                        fontFamily = JetBrainsMonoFamily
                    )
                }

                val totalHalf = 5
                val activeIndex = (crossTrack.signedOffsetMeters / AppConstants.Geo.LIGHTBAR_STEP_METERS)
                    .roundToInt()
                    .coerceIn(-totalHalf, totalHalf)
                val steerOffsetSteps = -activeIndex

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (slot in -totalHalf..totalHalf) {
                        val isCenter = slot == 0
                        val isLit = when {
                            crossTrack.side == CrossTrackSide.ON_LINE && abs(slot) <= 1 -> true
                            steerOffsetSteps < 0 && slot in steerOffsetSteps..-1 -> true
                            steerOffsetSteps > 0 && slot in 1..steerOffsetSteps -> true
                            else -> false
                        }
                        val ledColor = when {
                            !isLit -> colors.lightbarIdleLed
                            isCenter || abs(slot) == 1 -> colors.successAccent
                            abs(slot) <= 3 -> colors.amberAccent
                            else -> colors.dangerAccent
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (isCenter) 9.dp else 6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(ledColor)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Miniature Canvas preview of a GeoJSON Polygon field boundary.
 */
@Composable
fun FieldPolygonThumbnail(
    outerRing: List<GeoPoint>,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    Surface(
        modifier = modifier.size(60.dp),
        shape = RoundedCornerShape(14.dp),
        color = colors.primaryAccent.copy(alpha = 0.08f)
    ) {
        Canvas(modifier = Modifier.padding(8.dp)) {
            if (outerRing.size < 3) return@Canvas
            val origin = outerRing.first()
            val pts = outerRing.map { CoordinateConverter.toMetric(it, origin) }
            val minE = pts.minOf { it.eastMeters }
            val maxE = pts.maxOf { it.eastMeters }
            val minN = pts.minOf { it.northMeters }
            val maxN = pts.maxOf { it.northMeters }
            val span = maxOf(maxE - minE, maxN - minN, 1.0)
            val pad = 3f
            val availW = size.width - pad * 2
            val availH = size.height - pad * 2
            val scale = minOf(availW, availH) / span.toFloat()
            val offsetX = pad + (availW - ((maxE - minE).toFloat() * scale)) / 2f
            val offsetY = pad + (availH - ((maxN - minN).toFloat() * scale)) / 2f

            val path = Path()
            pts.forEachIndexed { idx, p ->
                val x = offsetX + (p.eastMeters - minE).toFloat() * scale
                val y = size.height - (offsetY + (p.northMeters - minN).toFloat() * scale)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = colors.primaryAccent.copy(alpha = 0.22f))
            drawPath(path, color = colors.primaryAccent, style = Stroke(width = 3f, join = StrokeJoin.Round))
        }
    }
}

/**
 * Miniature Canvas preview of a recorded GPS LineString track.
 */
@Composable
fun TrackPathThumbnail(
    points: List<GeoPoint>,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    Surface(
        modifier = modifier.size(60.dp),
        shape = RoundedCornerShape(14.dp),
        color = colors.trackAccent.copy(alpha = 0.08f)
    ) {
        Canvas(modifier = Modifier.padding(8.dp)) {
            if (points.size < 2) return@Canvas
            val origin = points.first()
            val pts = points.map { CoordinateConverter.toMetric(it, origin) }
            val minE = pts.minOf { it.eastMeters }
            val maxE = pts.maxOf { it.eastMeters }
            val minN = pts.minOf { it.northMeters }
            val maxN = pts.maxOf { it.northMeters }
            val span = maxOf(maxE - minE, maxN - minN, 1.0)
            val pad = 4f
            val availW = size.width - pad * 2
            val availH = size.height - pad * 2
            val scale = minOf(availW, availH) / span.toFloat()
            val offsetX = pad + (availW - ((maxE - minE).toFloat() * scale)) / 2f
            val offsetY = pad + (availH - ((maxN - minN).toFloat() * scale)) / 2f

            fun mapPt(idx: Int): Offset {
                val p = pts[idx]
                return Offset(
                    offsetX + (p.eastMeters - minE).toFloat() * scale,
                    size.height - (offsetY + (p.northMeters - minN).toFloat() * scale)
                )
            }

            val path = Path()
            pts.indices.forEach { idx ->
                val o = mapPt(idx)
                if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
            }
            drawPath(path, color = colors.trackAccent, style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(color = colors.successAccent, radius = 3.5f, center = mapPt(0))
            drawCircle(color = colors.amberAccent, radius = 3.5f, center = mapPt(pts.lastIndex))
        }
    }
}

/**
 * Live schematic diagram showing Implement Working Width, Overlap, and Effective Swath Spacing.
 */
@Composable
fun ImplementSwathDiagram(
    workingWidthMeters: Double,
    overlapMeters: Double,
    effectiveSpacingMeters: Double,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE SWATH & OVERLAP",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted
                )
                Text(
                    text = "Effective: ${Formatters.meters(effectiveSpacingMeters)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primaryAccent,
                    fontFamily = JetBrainsMonoFamily
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
            ) {
                val barW = size.width * 0.52f
                val overlapFrac = (overlapMeters / workingWidthMeters.coerceAtLeast(0.5)).toFloat().coerceIn(0f, 0.45f)
                val overlapPx = barW * overlapFrac
                val pass1Left = (size.width - (barW * 2 - overlapPx)) / 2f
                val pass2Left = pass1Left + barW - overlapPx

                drawRoundRect(
                    color = colors.secondaryAccent.copy(alpha = 0.16f),
                    topLeft = Offset(pass1Left, 14f),
                    size = Size(barW, 24f),
                    cornerRadius = CornerRadius(7f, 7f)
                )
                drawRoundRect(
                    color = colors.secondaryAccent,
                    topLeft = Offset(pass1Left, 14f),
                    size = Size(barW, 24f),
                    cornerRadius = CornerRadius(7f, 7f),
                    style = Stroke(width = 2.2f)
                )

                drawRoundRect(
                    color = colors.primaryAccent.copy(alpha = 0.16f),
                    topLeft = Offset(pass2Left, 46f),
                    size = Size(barW, 24f),
                    cornerRadius = CornerRadius(7f, 7f)
                )
                drawRoundRect(
                    color = colors.primaryAccent,
                    topLeft = Offset(pass2Left, 46f),
                    size = Size(barW, 24f),
                    cornerRadius = CornerRadius(7f, 7f),
                    style = Stroke(width = 2.2f)
                )

                if (overlapPx > 2f) {
                    drawRect(
                        color = colors.amberAccent.copy(alpha = 0.28f),
                        topLeft = Offset(pass2Left, 10f),
                        size = Size(overlapPx, 64f)
                    )
                }

                val c1 = pass1Left + barW / 2f
                val c2 = pass2Left + barW / 2f
                drawLine(
                    color = colors.secondaryAccent,
                    start = Offset(c1, 4f),
                    end = Offset(c1, 80f),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                )
                drawLine(
                    color = colors.primaryAccent,
                    start = Offset(c2, 4f),
                    end = Offset(c2, 80f),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Width ${Formatters.meters(workingWidthMeters)}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryAccent)
                Text(String.format(Locale.US, "Overlap %.0f cm", overlapMeters * 100.0), style = MaterialTheme.typography.labelSmall, color = colors.amberAccent)
                Text("Step ${Formatters.meters(effectiveSpacingMeters)}", style = MaterialTheme.typography.labelSmall, color = colors.primaryAccent)
            }
        }
    }
}

/**
 * Tactile stepper + numeric input row with >= 48.dp increment/decrement targets.
 */
@Composable
fun StepperFieldRow(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    keyboardType: KeyboardType = KeyboardType.Decimal,
    testTag: String = ""
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalIconButton(onClick = onDecrement) {
            Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label")
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
        )
        FilledTonalIconButton(onClick = onIncrement) {
            Icon(Icons.Rounded.Add, contentDescription = "Increase $label")
        }
    }
}

/**
 * Minimal iOS-style grouped row with soft tinted icon badge, clean typography, and native ripple.
 */
@Composable
fun IosGroupedRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBgColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    showDivider: Boolean = true,
    testTag: String = ""
) {
    val colors = FieldNavColors.current

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 13.dp)
                .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = iconBgColor.copy(alpha = 0.14f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconBgColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.cardElevated
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open $title",
                tint = colors.inkMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = AppConstants.Ui.HairlineWidth,
                color = colors.hairline.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 62.dp)
            )
        }
    }
}
