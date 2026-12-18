// Package declaration: smallest reusable UI building blocks ("Atoms" in Atomic Design).
package com.example.fieldnav.ui.atoms

// Compose layout primitives (Row, Column, Box, Spacer), shapes, and Material 3 buttons/surfaces.
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
// `testTag` assigns stable IDs for automated UI verification tests.
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
// Shared spacing, touch-target, and typography helpers.
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.ui.theme.FieldNavColors
import com.example.fieldnav.ui.theme.JetBrainsMonoFamily

/**
 * Lightweight card container with hairline border and minimal elevation
 * so overlays over MapLibre never force expensive GPU offscreen saveLayers.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AppConstants.Ui.CardRadius),
    elevation: Dp = 2.dp,
    containerColor: Color = FieldNavColors.current.glassSurface,
    borderColor: Color = FieldNavColors.current.hairline,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(AppConstants.Ui.HairlineWidth, borderColor),
        shadowElevation = elevation,
        content = content
    )
}

/**
 * Lightweight tonal pill button with native Material ripple, >= 48.dp height,
 * and zero animation coroutine overhead.
 */
@Composable
fun BouncingPillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
    active: Boolean = false,
    accentColor: Color = FieldNavColors.current.primaryAccent
) {
    val colors = FieldNavColors.current
    val bgColor = if (active) accentColor else colors.cardElevated
    val fgColor = if (active) Color.White else colors.inkPrimary

    TextButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.textButtonColors(
            containerColor = bgColor,
            contentColor = fgColor
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = AppConstants.Ui.MinTouchTarget)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Circular floating map action button preserving >= 48.dp touch target with low shadow overhead.
 */
@Composable
fun BouncingIconCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = FieldNavColors.current.inkPrimary,
    testTag: String = ""
) {
    val colors = FieldNavColors.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = colors.glassSurface,
        border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
        shadowElevation = 2.dp,
        modifier = modifier
            .size(AppConstants.Ui.MinTouchTarget)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Static crisp status dot (no continuous 60fps infinite ticker) for active/paused states.
 */
@Composable
fun AnimatedStatusDot(
    color: Color,
    pulsing: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(12.dp)
    ) {
        if (pulsing) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.22f))
            )
        }
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Clean section label.
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = FieldNavColors.current.inkMuted,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

/**
 * Compact telemetry readout chip with tabular numbers.
 */
@Composable
fun MetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Color = FieldNavColors.current.primaryAccent
) {
    val colors = FieldNavColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = colors.cardElevated
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMonoFamily,
                    color = colors.inkPrimary,
                    maxLines = 1
                )
            }
        }
    }
}
