// Package declaration: keeps shared app-wide numbers and UI rules in one folder.
package com.example.fieldnav.core.constants

// Compose animation curves:
// - FastOutSlowInEasing: natural quick start, gentle stop (like iOS animations).
// - Spring / spring / tween: define how fast drawers & buttons slide or fade.
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
// `dp` (density-independent pixels) scales UI sizes consistently across small phones & tablets.
import androidx.compose.ui.unit.dp

/**
 * Centralized application constants so geospatial rules, UI spacing,
 * snappy motion curves, and map defaults live in one source of truth.
 */
object AppConstants {

    /** Physical Earth & agricultural guidance math constants. */
    object Geo {
        // WGS84 Earth radius in metres, used to turn GPS degrees into flat metres.
        const val EARTH_RADIUS_METERS = 6_378_137.0
        // 1 hectare = 2.47105 acres (converted cleanly for farmers).
        const val HECTARES_TO_ACRES = 2.47105
        // Points A and B must be at least 1 m apart so heading math never divides by zero.
        const val MIN_AB_SEPARATION_METERS = 1.0
        // Maximum parallel lines drawn on screen (400 covers huge commercial estates safely).
        const val MAX_SWATH_COUNT = 400
        // Tractor within +/- 15 cm of a guidance line reads "ON LINE".
        const val ON_LINE_DEADBAND_METERS = 0.15
        // Each LED segment on the steering lightbar represents 25 cm of drift.
        const val LIGHTBAR_STEP_METERS = 0.25
        // Ignore GPS points closer than 0.5 m so parked GPS jitter doesn't draw messy knots.
        const val TRACK_JITTER_FILTER_METERS = 0.5
    }

    /** MapLibre camera & OpenStreetMap tile defaults. */
    object Map {
        const val DEFAULT_OSM_TILE_URL = "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        const val DEFAULT_FIELD_ZOOM = 16.8
        const val TRACTOR_FOLLOW_ZOOM = 17.5
        const val ROUTE_LAB_ZOOM = 16.5
        const val DEFAULT_LATITUDE = 13.14008
        const val DEFAULT_LONGITUDE = 77.59994
    }

    /** Tractor GPS simulator speed and update rate. */
    object Simulation {
        // ~2.4 m/s = ~8.6 km/h (realistic harrowing/spraying speed).
        const val DEFAULT_SPEED_MPS = 2.4
        // 333 ms = 3 updates per second: smooth movement without overheating the phone GPU.
        const val TICK_INTERVAL_MS = 333L
        const val SIMULATED_ACCURACY_METERS = 1.1f
    }

    /** Shared layout dimensions (Android accessibility requires >= 48.dp touch targets). */
    object Ui {
        val MinTouchTarget = 48.dp
        val ScreenPadding = 16.dp
        val CardRadius = 16.dp
        val PillRadius = 999.dp
        val HairlineWidth = 1.dp
        val FloatingTabBarHeight = 58.dp
        val BottomBarClearance = 82.dp
    }

    /** Animation timing presets shared across navigation and expandable sheets. */
    object Motion {
        const val NAV_TRANSITION_MS = 140
        const val FAST_UI_MS = 120

        fun <T> snappySpring() = spring<T>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 950f
        )

        fun <T> fastTween() = tween<T>(
            durationMillis = FAST_UI_MS,
            easing = FastOutSlowInEasing
        )
    }
}
