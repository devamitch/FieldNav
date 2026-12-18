// Package declaration: places the Material 3 theme wrapper inside `ui.theme`.
package com.example.fieldnav.ui.theme

// Compose corner shapes & Material 3 color/shape theme builders.
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
// CompositionLocal passes the active CockpitPalette down the entire UI tree without manual prop drilling.
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.fieldnav.domain.models.CockpitThemeMode

/** Holds the active color palette for all child Composables (defaults to iOS Daylight). */
val LocalCockpitColors = staticCompositionLocalOf { IosDaylightPalette }

/** Convenience accessor so any screen can write `FieldNavColors.current.primaryAccent`. */
object FieldNavColors {
    val current: CockpitPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalCockpitColors.current
}

/** Consistent Apple-inspired rounded corners used by Material 3 buttons, cards, and bottom sheets. */
private val FieldNavShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Root theme wrapper that maps the farmer's chosen [CockpitThemeMode] into both
 * Material 3's standard [MaterialTheme] and our custom [FieldNavColors] tokens.
 */
@Composable
fun FieldNavTheme(
    themeMode: CockpitThemeMode = CockpitThemeMode.IOS_DAYLIGHT,
    content: @Composable () -> Unit
) {
    val palette = when (themeMode) {
        CockpitThemeMode.IOS_DAYLIGHT -> IosDaylightPalette
        CockpitThemeMode.CARPLAY_DARK -> CarPlayDarkPalette
        CockpitThemeMode.TITANIUM_SAGE -> TitaniumSagePalette
    }

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primaryAccent,
            onPrimary = Color.Black,
            primaryContainer = palette.tabActivePill,
            onPrimaryContainer = palette.primaryAccent,
            secondary = palette.secondaryAccent,
            onSecondary = Color.Black,
            secondaryContainer = palette.cardElevated,
            onSecondaryContainer = palette.secondaryAccent,
            tertiary = palette.amberAccent,
            onTertiary = Color.Black,
            tertiaryContainer = palette.cardElevated,
            onTertiaryContainer = palette.amberAccent,
            background = palette.canvas,
            onBackground = palette.inkPrimary,
            surface = palette.cardSurface,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.cardElevated,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairline,
            error = palette.dangerAccent,
            onError = Color.Black
        )
    } else {
        lightColorScheme(
            primary = palette.primaryAccent,
            onPrimary = Color.White,
            primaryContainer = palette.tabActivePill,
            onPrimaryContainer = palette.primaryAccent,
            secondary = palette.secondaryAccent,
            onSecondary = Color.White,
            secondaryContainer = palette.secondaryAccent.copy(alpha = 0.12f),
            onSecondaryContainer = palette.secondaryAccent,
            tertiary = palette.amberAccent,
            onTertiary = Color.White,
            tertiaryContainer = palette.amberAccent.copy(alpha = 0.14f),
            onTertiaryContainer = palette.inkPrimary,
            background = palette.canvas,
            onBackground = palette.inkPrimary,
            surface = palette.cardSurface,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.cardElevated,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairline,
            error = palette.dangerAccent,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalCockpitColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FieldNavTypography,
            shapes = FieldNavShapes,
            content = content
        )
    }
}
