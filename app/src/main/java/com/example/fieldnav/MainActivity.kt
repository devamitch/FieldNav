// Package declaration: entry point package for the FieldNav Mini Android application.
package com.example.fieldnav

// Android Activity lifecycle + Edge-to-Edge full-screen display behind status/nav bars.
import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
// Fast tween transitions keep tab & detail navigation crisp with zero overheating.
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.example.fieldnav.core.constants.AppConstants
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.fieldnav.ui.FieldNavViewModel
import com.example.fieldnav.ui.molecules.FloatingPillTabBar
import com.example.fieldnav.ui.molecules.FloatingTabItem
import com.example.fieldnav.ui.navigation.AppRoute
import com.example.fieldnav.ui.screens.FieldDetailScreen
import com.example.fieldnav.ui.screens.FieldGuideScreen
import com.example.fieldnav.ui.screens.FieldsScreen
import com.example.fieldnav.ui.screens.NavigationScreen
import com.example.fieldnav.ui.screens.RouteLabScreen
import com.example.fieldnav.ui.screens.SettingsScreen
import com.example.fieldnav.ui.screens.TrackDetailScreen
import com.example.fieldnav.ui.screens.TracksScreen
import com.example.fieldnav.ui.screens.VehiclesScreen
import com.example.fieldnav.ui.screens.WorkspaceHubScreen
import com.example.fieldnav.ui.theme.FieldNavColors
import com.example.fieldnav.ui.theme.FieldNavTheme

private data class TopTabSpec(
    val id: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val graphRoute: AppRoute,
    val isSelected: (androidx.navigation.NavDestination?) -> Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: FieldNavViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            FieldNavTheme(themeMode = uiState.appSettings.themeMode) {
                val palette = FieldNavColors.current
                val view = LocalView.current
                if (!view.isInEditMode) {
                    LaunchedEffect(palette.isDark) {
                        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
                        val controller = WindowCompat.getInsetsController(window, view)
                        controller.isAppearanceLightStatusBars = !palette.isDark
                        controller.isAppearanceLightNavigationBars = !palette.isDark
                    }
                }
                FieldNavAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun FieldNavAppShell(
    viewModel: FieldNavViewModel = viewModel()
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = FieldNavColors.current

    val topTabs = listOf(
        TopTabSpec(
            id = "navigation",
            label = "Cockpit",
            icon = Icons.Rounded.Explore,
            graphRoute = AppRoute.CockpitTab,
            isSelected = { dest -> dest?.hierarchy?.any { it.hasRoute<AppRoute.CockpitTab>() } == true }
        ),
        TopTabSpec(
            id = "fields",
            label = "Fields",
            icon = Icons.Rounded.Layers,
            graphRoute = AppRoute.FieldsGraph,
            isSelected = { dest -> dest?.hierarchy?.any { it.hasRoute<AppRoute.FieldsGraph>() } == true }
        ),
        TopTabSpec(
            id = "tracks",
            label = "Tracks",
            icon = Icons.Rounded.Route,
            graphRoute = AppRoute.TracksGraph,
            isSelected = { dest -> dest?.hierarchy?.any { it.hasRoute<AppRoute.TracksGraph>() } == true }
        ),
        TopTabSpec(
            id = "workspace",
            label = "Workspace",
            icon = Icons.Rounded.Tune,
            graphRoute = AppRoute.WorkspaceGraph,
            isSelected = { dest -> dest?.hierarchy?.any { it.hasRoute<AppRoute.WorkspaceGraph>() } == true }
        )
    )

    fun switchTopTab(route: AppRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val selectedTabIndex = topTabs.indexOfFirst { it.isSelected(currentDestination) }.coerceAtLeast(0)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = colors.cardSurface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    topTabs.forEach { tab ->
                        val selected = tab.isSelected(currentDestination)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { switchTopTab(tab.graphRoute) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag("nav_rail_${tab.id}")
                        )
                    }
                }
            }

            val isCockpitActive = selectedTabIndex == 0

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // Keep Cockpit MapLibre instance alive & paused when viewing other tabs (0ms return, zero GL thrashing)
                NavigationScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onOpenGuide = {
                        switchTopTab(AppRoute.WorkspaceGraph)
                        navController.navigate(AppRoute.FieldGuide) {
                            launchSingleTop = true
                        }
                    },
                    bottomBarInsetPadding = !useRail,
                    isCockpitVisible = isCockpitActive
                )

                NavHost(
                    navController = navController,
                    startDestination = AppRoute.CockpitTab,
                    enterTransition = { fadeIn(AppConstants.Motion.fastTween()) },
                    exitTransition = { fadeOut(AppConstants.Motion.fastTween()) },
                    popEnterTransition = { fadeIn(AppConstants.Motion.fastTween()) },
                    popExitTransition = { fadeOut(AppConstants.Motion.fastTween()) },
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Tab 1: Cockpit (anchor route; actual view is kept alive underneath for instant switch)
                    composable<AppRoute.CockpitTab> {
                        Box(modifier = Modifier)
                    }

                    // Tab 2: Fields -> FieldDetail
                    navigation<AppRoute.FieldsGraph>(startDestination = AppRoute.FieldsList) {
                        composable<AppRoute.FieldsList> {
                            FieldsScreen(
                                fields = uiState.availableFields,
                                activeFieldId = uiState.activeField?.id,
                                warnings = uiState.fieldLoadWarnings,
                                onOpenFieldDetail = { fieldId ->
                                    navController.navigate(AppRoute.FieldDetail(fieldId))
                                }
                            )
                        }
                        composable<AppRoute.FieldDetail>(
                            enterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            exitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeOut(AppConstants.Motion.fastTween()) },
                            popEnterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            popExitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeOut(AppConstants.Motion.fastTween()) }
                        ) { backStackEntry ->
                            val detailRoute = backStackEntry.toRoute<AppRoute.FieldDetail>()
                            val field = uiState.availableFields.find { it.id == detailRoute.fieldId }
                            FieldDetailScreen(
                                field = field,
                                isActive = field?.id == uiState.activeField?.id,
                                onBack = { navController.popBackStack() },
                                onLoadInCockpit = { fieldId ->
                                    viewModel.selectField(fieldId)
                                    switchTopTab(AppRoute.CockpitTab)
                                },
                                isobusXmlPreview = field?.let { viewModel.buildIsobusXmlForField(it) }.orEmpty(),
                                onTestIsobusRoundTrip = field?.let { f -> { viewModel.testIsobusRoundTripImport(f) } }
                            )
                        }
                    }

                    // Tab 3: Tracks -> TrackDetail
                    navigation<AppRoute.TracksGraph>(startDestination = AppRoute.TracksList) {
                        composable<AppRoute.TracksList> {
                            TracksScreen(
                                tracks = uiState.savedTracks,
                                selectedTrackId = uiState.selectedSavedTrack?.id,
                                onOpenTrackDetail = { trackId ->
                                    navController.navigate(AppRoute.TrackDetail(trackId))
                                },
                                onClearOverlay = { viewModel.clearSavedTrackOverlay() }
                            )
                        }
                        composable<AppRoute.TrackDetail>(
                            enterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            exitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeOut(AppConstants.Motion.fastTween()) },
                            popEnterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            popExitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeOut(AppConstants.Motion.fastTween()) }
                        ) { backStackEntry ->
                            val detailRoute = backStackEntry.toRoute<AppRoute.TrackDetail>()
                            val track = uiState.savedTracks.find { it.id == detailRoute.trackId }
                            TrackDetailScreen(
                                track = track,
                                isDisplayedOnMap = track != null && track.id == uiState.selectedSavedTrack?.id,
                                onBack = { navController.popBackStack() },
                                onViewOnCockpitMap = { selected ->
                                    viewModel.viewSavedTrackOnMap(selected)
                                    switchTopTab(AppRoute.CockpitTab)
                                },
                                onDeleteTrack = { id ->
                                    viewModel.deleteSavedTrack(id)
                                    navController.popBackStack()
                                }
                            )
                        }
                    }

                    // Tab 4: Workspace -> Vehicles / Route Lab / Settings / Field Guide
                    navigation<AppRoute.WorkspaceGraph>(startDestination = AppRoute.WorkspaceHub) {
                        composable<AppRoute.WorkspaceHub> {
                            WorkspaceHubScreen(
                                uiState = uiState,
                                onOpenVehicles = { navController.navigate(AppRoute.VehiclesConfig) },
                                onOpenRouteLab = { navController.navigate(AppRoute.RouteLab) },
                                onOpenSettings = { navController.navigate(AppRoute.Settings) },
                                onOpenFieldGuide = { navController.navigate(AppRoute.FieldGuide) },
                                onCycleTheme = { viewModel.cycleThemeMode() }
                            )
                        }
                        composable<AppRoute.VehiclesConfig>(
                            enterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            exitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeOut(AppConstants.Motion.fastTween()) },
                            popEnterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            popExitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeOut(AppConstants.Motion.fastTween()) }
                        ) {
                            VehiclesScreen(
                                tractorConfig = uiState.tractorConfig,
                                implementConfig = uiState.implementConfig,
                                onBack = { navController.popBackStack() },
                                onSaveConfig = { tractor, implement ->
                                    viewModel.saveVehicleAndImplement(tractor, implement)
                                }
                            )
                        }
                        composable<AppRoute.RouteLab>(
                            enterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            exitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeOut(AppConstants.Motion.fastTween()) },
                            popEnterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            popExitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeOut(AppConstants.Motion.fastTween()) }
                        ) {
                            RouteLabScreen(
                                uiState = uiState,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.Settings>(
                            enterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            exitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeOut(AppConstants.Motion.fastTween()) },
                            popEnterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            popExitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeOut(AppConstants.Motion.fastTween()) }
                        ) {
                            SettingsScreen(
                                settings = uiState.appSettings,
                                basemapFallbackActive = uiState.basemapFallbackActive,
                                onBack = { navController.popBackStack() },
                                onUpdateThemeMode = { viewModel.updateThemeMode(it) },
                                onUpdateMapStyleMode = { viewModel.updateMapStyleMode(it) },
                                onUpdateTileUrl = { viewModel.updateTileUrl(it) },
                                onUpdateBackendConfig = { profile, url ->
                                    viewModel.updateBackendConfig(profile, url)
                                },
                                webSocketSyncState = uiState.webSocketSyncState,
                                onConnectWebSocket = { url -> viewModel.connectWebSocketStream(url) },
                                onDisconnectWebSocket = { viewModel.disconnectWebSocketStream() }
                            )
                        }
                        composable<AppRoute.FieldGuide>(
                            enterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            exitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeOut(AppConstants.Motion.fastTween()) },
                            popEnterTransition = { slideInHorizontally(AppConstants.Motion.fastTween()) { -it / 6 } + fadeIn(AppConstants.Motion.fastTween()) },
                            popExitTransition = { slideOutHorizontally(AppConstants.Motion.fastTween()) { it / 6 } + fadeOut(AppConstants.Motion.fastTween()) }
                        ) {
                            FieldGuideScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }

                if (!useRail) {
                    FloatingPillTabBar(
                        tabs = topTabs.map { FloatingTabItem(it.id, it.label, it.icon) },
                        selectedIndex = selectedTabIndex,
                        onSelectTab = { idx -> switchTopTab(topTabs[idx].graphRoute) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 0.dp)
                    )
                }
            }
        }
    }
}
