// Package declaration: organizes all navigation screen destinations in one place.
package com.example.fieldnav.ui.navigation

// @Serializable tells Kotlin to safely encode screen parameters (like fieldId or trackId)
// across navigation transitions—similar to typed params in React Navigation TypeScript!
import kotlinx.serialization.Serializable

/**
 * Compile-time type-safe routes for our 4-tab + nested navigation architecture.
 * `sealed interface` means every possible screen in the app is listed right here.
 */
sealed interface AppRoute {

    // Top-level 4 tab graphs (shown in the bottom floating pill bar / tablet rail)
    @Serializable
    data object CockpitTab : AppRoute

    @Serializable
    data object FieldsGraph : AppRoute

    @Serializable
    data object TracksGraph : AppRoute

    @Serializable
    data object WorkspaceGraph : AppRoute

    // Nested destinations inside Fields tab
    @Serializable
    data object FieldsList : AppRoute

    @Serializable
    data class FieldDetail(val fieldId: String) : AppRoute

    // Nested destinations inside Tracks tab
    @Serializable
    data object TracksList : AppRoute

    @Serializable
    data class TrackDetail(val trackId: Long) : AppRoute

    // Nested destinations inside Workspace tab
    @Serializable
    data object WorkspaceHub : AppRoute

    @Serializable
    data object VehiclesConfig : AppRoute

    @Serializable
    data object RouteLab : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data object FieldGuide : AppRoute
}
