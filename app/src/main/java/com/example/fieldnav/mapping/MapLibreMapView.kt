// Package declaration: places the MapLibre OpenGL map rendering bridge inside `mapping`.
package com.example.fieldnav.mapping

// Android Bitmap/Canvas classes draw our rotating tractor arrow icon once in memory.
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
// Jetpack Compose layout, state, and lifecycle helpers.
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
// AndroidView embeds a classic Android View (MapLibre's native OpenGL MapView) inside Compose.
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
// App domain models + geospatial utilities (GeoJSON serializer, spatial simplification, waypoints).
import com.example.fieldnav.domain.models.CockpitThemeMode
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.GuidanceLine
import com.example.fieldnav.domain.models.GuidancePlan
import com.example.fieldnav.domain.models.MapStyleMode
import com.example.fieldnav.geo.GeoJsonParser
import com.example.fieldnav.geo.SpatialFieldIndex
import com.example.fieldnav.geo.WaypointMission
import com.example.fieldnav.geo.WaypointRole
import com.example.fieldnav.navigation.RouteGraph
import com.example.fieldnav.navigation.RouteResult
// MapLibre Native Android OpenGL SDK: renders vector shapes, raster OSM tiles, and GPS icons on GPU.
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconRotate
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource

/**
 * Unique IDs for every MapLibre data Source (GeoJSON input) and visual Layer (how GPU draws it).
 * Keeping IDs in one object prevents typos when updating layers at runtime.
 */
private object MapLayers {
    const val NEARBY_FIELDS_SOURCE = "nearby-fields-source"
    const val NEARBY_FIELDS_FILL_LAYER = "nearby-fields-fill-layer"
    const val NEARBY_FIELDS_OUTLINE_LAYER = "nearby-fields-outline-layer"

    const val FIELD_SOURCE = "field-source"
    const val FIELD_FILL_LAYER = "field-fill-layer"
    const val FIELD_OUTLINE_LAYER = "field-outline-layer"

    const val PARALLEL_SOURCE = "parallel-guidance-source"
    const val PARALLEL_LAYER = "parallel-guidance-layer"

    const val ACTIVE_SWATH_SOURCE = "active-swath-source"
    const val ACTIVE_SWATH_LAYER = "active-swath-layer"

    const val AB_SOURCE = "ab-reference-source"
    const val AB_LAYER = "ab-reference-layer"

    const val HEADLAND_TURNS_SOURCE = "headland-turns-source"
    const val HEADLAND_TURNS_LAYER = "headland-turns-layer"

    const val WAYPOINT_MARKERS_SOURCE = "waypoint-markers-source"
    const val WAYPOINT_MARKERS_LAYER = "waypoint-markers-layer"

    const val ROUTE_EDGES_SOURCE = "route-edges-source"
    const val ROUTE_EDGES_LAYER = "route-edges-layer"

    const val ROUTE_PATH_SOURCE = "route-path-source"
    const val ROUTE_PATH_LAYER = "route-path-layer"

    const val SAVED_TRACK_SOURCE = "saved-track-source"
    const val SAVED_TRACK_LAYER = "saved-track-layer"

    const val LIVE_TRACK_SOURCE = "live-track-source"
    const val LIVE_TRACK_LAYER = "live-track-layer"

    const val ROUTE_NODES_SOURCE = "route-nodes-source"
    const val ROUTE_NODES_LAYER = "route-nodes-layer"

    const val AB_POINTS_SOURCE = "ab-points-source"
    const val AB_POINTS_LAYER = "ab-points-layer"

    const val TRACTOR_SOURCE = "tractor-source"
    const val TRACTOR_HALO_LAYER = "tractor-halo-layer"
    const val TRACTOR_ICON_LAYER = "tractor-icon-layer"
    const val TRACTOR_ICON_ID = "fieldnav-tractor-arrow"
}

/**
 * Snapshot of all map layers passed from ViewModel -> MapLibre.
 */
data class MapRenderData(
    val field: FieldBoundary?,
    val nearbyFields: List<FieldBoundary> = emptyList(),
    val guidancePlan: GuidancePlan?,
    val activeSwathIndex: Int?,
    val pointA: GeoPoint?,
    val pointB: GeoPoint?,
    val tractorPosition: GeoPoint,
    val tractorBearingDegrees: Double,
    val liveTrackPoints: List<GeoPoint>,
    val savedTrackPoints: List<GeoPoint>,
    val routeGraph: RouteGraph? = null,
    val routeResult: RouteResult? = null,
    val showRouteOverlay: Boolean = false,
    val waypointMission: WaypointMission? = null,
    val showHeadlandTurns: Boolean = false
)

/**
 * Tracks the last values pushed to each MapLibre GeoJsonSource so unchanged layers
 * (like the field polygon or hundreds of parallel swaths) are NEVER re-serialized or re-tessellated
 * on tractor GPS ticks. This prevents GPU/CPU overheating and keeps scrolling silky.
 */
private class SourceRenderCache {
    var styleInstance: Style? = null
    var nearbyFieldIds: List<String>? = null
    var fieldId: String? = null
    var guidancePlan: GuidancePlan? = null
    var activeSwathIndex: Int? = Int.MIN_VALUE
    var showHeadlandTurns: Boolean? = null
    var waypointMission: WaypointMission? = null
    var showRouteOverlay: Boolean? = null
    var routeGraph: RouteGraph? = null
    var routeResult: RouteResult? = null
    var savedTrackPoints: List<GeoPoint>? = null
    var liveTrackSize: Int = -1
    var liveTrackLast: GeoPoint? = null
    var pointA: GeoPoint? = null
    var pointB: GeoPoint? = null
    var tractorPos: GeoPoint? = null
    var tractorBearing: Double = Double.NaN

    fun resetForNewStyle(style: Style) {
        styleInstance = style
        nearbyFieldIds = null
        fieldId = null
        guidancePlan = null
        activeSwathIndex = Int.MIN_VALUE
        showHeadlandTurns = null
        waypointMission = null
        showRouteOverlay = null
        routeGraph = null
        routeResult = null
        savedTrackPoints = null
        liveTrackSize = -1
        liveTrackLast = null
        pointA = null
        pointB = null
        tractorPos = null
        tractorBearing = Double.NaN
    }
}

@Composable
fun MapLibreMapView(
    renderData: MapRenderData,
    styleMode: MapStyleMode,
    themeMode: CockpitThemeMode = CockpitThemeMode.IOS_DAYLIGHT,
    tileUrlTemplate: String,
    cameraTarget: GeoPoint?,
    cameraZoom: Double,
    cameraMoveNonce: Int,
    onMapClick: (GeoPoint) -> Unit,
    onBasemapLoadFailed: () -> Unit,
    isVisible: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val latestOnMapClick by rememberUpdatedState(onMapClick)
    val latestOnBasemapFailed by rememberUpdatedState(onBasemapLoadFailed)
    val latestRenderData by rememberUpdatedState(renderData)
    val latestIsVisible by rememberUpdatedState(isVisible)
    val renderCache = remember { SourceRenderCache() }

    remember(context) {
        MapLibre.getInstance(context.applicationContext)
        true
    }

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
        }
    }

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }

    LaunchedEffect(mapView, isVisible) {
        if (isVisible) {
            mapView.visibility = android.view.View.VISIBLE
            mapView.onStart()
            mapView.onResume()
        } else {
            mapView.onPause()
            mapView.onStop()
            mapView.visibility = android.view.View.GONE
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (latestIsVisible) mapView.onStart()
                Lifecycle.Event.ON_RESUME -> if (latestIsVisible) mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            mapLibreMap = map
            map.uiSettings.isRotateGesturesEnabled = true
            map.uiSettings.isTiltGesturesEnabled = false
            map.uiSettings.isAttributionEnabled = false
            map.uiSettings.isLogoEnabled = false

            map.addOnMapClickListener { latLng ->
                latestOnMapClick(GeoPoint(latLng.latitude, latLng.longitude))
                true
            }
            mapView.addOnDidFailLoadingMapListener {
                latestOnBasemapFailed()
            }

            val target = cameraTarget ?: latestRenderData.field?.centroid ?: latestRenderData.tractorPosition
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(target.latitude, target.longitude))
                .zoom(cameraZoom)
                .build()
        }
    }

    LaunchedEffect(mapLibreMap, styleMode, themeMode, tileUrlTemplate) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val styleJson = MapStyleConfig.buildStyleJson(styleMode, themeMode, tileUrlTemplate)
        loadedStyle = null
        map.setStyle(Style.Builder().fromJson(styleJson)) { style ->
            ensureSourcesAndLayers(style)
            renderCache.resetForNewStyle(style)
            loadedStyle = style
            pushDiffedRenderData(style, latestRenderData, renderCache)
        }
    }

    LaunchedEffect(loadedStyle, renderData) {
        val style = loadedStyle ?: return@LaunchedEffect
        pushDiffedRenderData(style, renderData, renderCache)
    }

    LaunchedEffect(mapLibreMap, cameraMoveNonce) {
        if (cameraMoveNonce <= 0) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        val target = cameraTarget ?: return@LaunchedEffect
        map.animateCamera(
            CameraUpdateFactory.newLatLngZoom(
                LatLng(target.latitude, target.longitude),
                cameraZoom
            ),
            260
        )
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier.fillMaxSize()
    )
}

private fun ensureSourcesAndLayers(style: Style) {
    if (style.getImage(MapLayers.TRACTOR_ICON_ID) == null) {
        style.addImage(MapLayers.TRACTOR_ICON_ID, createTractorArrowBitmap())
    }

    fun addSourceIfMissing(id: String) {
        if (style.getSource(id) == null) {
            style.addSource(GeoJsonSource(id, GeoJsonParser.EMPTY_FEATURE_COLLECTION))
        }
    }

    addSourceIfMissing(MapLayers.NEARBY_FIELDS_SOURCE)
    addSourceIfMissing(MapLayers.FIELD_SOURCE)
    addSourceIfMissing(MapLayers.PARALLEL_SOURCE)
    addSourceIfMissing(MapLayers.ACTIVE_SWATH_SOURCE)
    addSourceIfMissing(MapLayers.AB_SOURCE)
    addSourceIfMissing(MapLayers.HEADLAND_TURNS_SOURCE)
    addSourceIfMissing(MapLayers.WAYPOINT_MARKERS_SOURCE)
    addSourceIfMissing(MapLayers.ROUTE_EDGES_SOURCE)
    addSourceIfMissing(MapLayers.ROUTE_PATH_SOURCE)
    addSourceIfMissing(MapLayers.SAVED_TRACK_SOURCE)
    addSourceIfMissing(MapLayers.LIVE_TRACK_SOURCE)
    addSourceIfMissing(MapLayers.ROUTE_NODES_SOURCE)
    addSourceIfMissing(MapLayers.AB_POINTS_SOURCE)
    addSourceIfMissing(MapLayers.TRACTOR_SOURCE)

    // Surrounding farm blocks in the viewport (rendered softly beneath the active field)
    if (style.getLayer(MapLayers.NEARBY_FIELDS_FILL_LAYER) == null) {
        style.addLayer(
            FillLayer(MapLayers.NEARBY_FIELDS_FILL_LAYER, MapLayers.NEARBY_FIELDS_SOURCE).withProperties(
                fillColor(Color.parseColor("#64748B")),
                fillOpacity(0.06f)
            )
        )
    }
    if (style.getLayer(MapLayers.NEARBY_FIELDS_OUTLINE_LAYER) == null) {
        style.addLayer(
            LineLayer(MapLayers.NEARBY_FIELDS_OUTLINE_LAYER, MapLayers.NEARBY_FIELDS_SOURCE).withProperties(
                lineColor(Color.parseColor("#64748B")),
                lineWidth(1.6f),
                lineDasharray(arrayOf(3.0f, 2.0f)),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(MapLayers.FIELD_FILL_LAYER) == null) {
        style.addLayer(
            FillLayer(MapLayers.FIELD_FILL_LAYER, MapLayers.FIELD_SOURCE).withProperties(
                fillColor(Color.parseColor("#16A34A")),
                fillOpacity(0.12f)
            )
        )
    }
    if (style.getLayer(MapLayers.FIELD_OUTLINE_LAYER) == null) {
        style.addLayer(
            LineLayer(MapLayers.FIELD_OUTLINE_LAYER, MapLayers.FIELD_SOURCE).withProperties(
                lineColor(Color.parseColor("#15803D")),
                lineWidth(2.6f),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(MapLayers.PARALLEL_LAYER) == null) {
        style.addLayer(
            LineLayer(MapLayers.PARALLEL_LAYER, MapLayers.PARALLEL_SOURCE).withProperties(
                lineColor(Color.parseColor("#0284C7")),
                lineWidth(1.8f),
                lineCap(Property.LINE_CAP_ROUND)
            )
        )
    }
    if (style.getLayer(MapLayers.ACTIVE_SWATH_LAYER) == null) {
        style.addLayer(
            LineLayer(MapLayers.ACTIVE_SWATH_LAYER, MapLayers.ACTIVE_SWATH_SOURCE).withProperties(
                lineColor(Color.parseColor("#16A34A")),
                lineWidth(3.4f),
                lineCap(Property.LINE_CAP_ROUND)
            )
        )
    }
    if (style.getLayer(MapLayers.AB_LAYER) == null) {
        style.addLayer(
            LineLayer(MapLayers.AB_LAYER, MapLayers.AB_SOURCE).withProperties(
                lineColor(Color.parseColor("#D97706")),
                lineWidth(3.2f),
                lineCap(Property.LINE_CAP_ROUND)
            )
        )
    }
    // Curved headland U-turn paths between adjacent crop rows (dashed amber curve)
    if (style.getLayer(MapLayers.HEADLAND_TURNS_LAYER) == null) {
        style.addLayer(
            LineLayer(MapLayers.HEADLAND_TURNS_LAYER, MapLayers.HEADLAND_TURNS_SOURCE).withProperties(
                lineColor(Color.parseColor("#F59E0B")),
                lineWidth(2.4f),
                lineDasharray(arrayOf(2.0f, 1.5f)),
                lineCap(Property.LINE_CAP_ROUND)
            )
        )
    }
    // Pass entry/exit waypoint dots showing where the implement lowers & lifts
    if (style.getLayer(MapLayers.WAYPOINT_MARKERS_LAYER) == null) {
        style.addLayer(
            CircleLayer(MapLayers.WAYPOINT_MARKERS_LAYER, MapLayers.WAYPOINT_MARKERS_SOURCE).withProperties(
                circleRadius(4.2f),
                circleColor(Color.parseColor("#F59E0B")),
                circleStrokeColor(Color.WHITE),
                circleStrokeWidth(1.4f)
            )
        )
    }
    if (style.getLayer(MapLayers.ROUTE_EDGES_LAYER) == null) {
        style.addLayer(
            LineLayer(MapLayers.ROUTE_EDGES_LAYER, MapLayers.ROUTE_EDGES_SOURCE).withProperties(
                lineColor(Color.parseColor("#64748B")),
                lineWidth(1.8f),
                lineDasharray(arrayOf(2.5f, 2.0f))
            )
        )
    }
    if (style.getLayer(MapLayers.ROUTE_PATH_LAYER) == null) {
        style.addLayer(
            LineLayer(MapLayers.ROUTE_PATH_LAYER, MapLayers.ROUTE_PATH_SOURCE).withProperties(
                lineColor(Color.parseColor("#4F46E5")),
                lineWidth(4.0f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(MapLayers.SAVED_TRACK_LAYER) == null) {
        style.addLayer(
            LineLayer(MapLayers.SAVED_TRACK_LAYER, MapLayers.SAVED_TRACK_SOURCE).withProperties(
                lineColor(Color.parseColor("#0D9488")),
                lineWidth(3.2f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(MapLayers.LIVE_TRACK_LAYER) == null) {
        style.addLayer(
            LineLayer(MapLayers.LIVE_TRACK_LAYER, MapLayers.LIVE_TRACK_SOURCE).withProperties(
                lineColor(Color.parseColor("#EA580C")),
                lineWidth(3.4f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(MapLayers.ROUTE_NODES_LAYER) == null) {
        style.addLayer(
            CircleLayer(MapLayers.ROUTE_NODES_LAYER, MapLayers.ROUTE_NODES_SOURCE).withProperties(
                circleRadius(6.0f),
                circleColor(Color.parseColor("#4F46E5")),
                circleStrokeColor(Color.WHITE),
                circleStrokeWidth(2.0f)
            )
        )
    }
    if (style.getLayer(MapLayers.AB_POINTS_LAYER) == null) {
        style.addLayer(
            CircleLayer(MapLayers.AB_POINTS_LAYER, MapLayers.AB_POINTS_SOURCE).withProperties(
                circleRadius(7.0f),
                circleColor(Color.parseColor("#D97706")),
                circleStrokeColor(Color.WHITE),
                circleStrokeWidth(2.2f)
            )
        )
    }
    if (style.getLayer(MapLayers.TRACTOR_HALO_LAYER) == null) {
        style.addLayer(
            CircleLayer(MapLayers.TRACTOR_HALO_LAYER, MapLayers.TRACTOR_SOURCE).withProperties(
                circleRadius(13f),
                circleColor(Color.parseColor("#15803D")),
                circleStrokeColor(Color.WHITE),
                circleStrokeWidth(2.2f)
            )
        )
    }
    if (style.getLayer(MapLayers.TRACTOR_ICON_LAYER) == null) {
        style.addLayer(
            SymbolLayer(MapLayers.TRACTOR_ICON_LAYER, MapLayers.TRACTOR_SOURCE).withProperties(
                iconImage(MapLayers.TRACTOR_ICON_ID),
                iconAllowOverlap(true),
                iconIgnorePlacement(true)
            )
        )
    }
}

private fun pushDiffedRenderData(
    style: Style,
    data: MapRenderData,
    cache: SourceRenderCache
) {
    // 0. Nearby farm plots in viewport (only re-sent when active plot changes, simplifying dense borders)
    val nearbyIds = data.nearbyFields.map { it.id }
    if (cache.nearbyFieldIds != nearbyIds) {
        cache.nearbyFieldIds = nearbyIds
        val simplifiedNearby = data.nearbyFields.map { raw ->
            if (raw.outerRing.size > 48) {
                raw.copy(outerRing = SpatialFieldIndex.simplifyRing(raw.outerRing, toleranceMeters = 1.0))
            } else {
                raw
            }
        }
        style.getSourceAs<GeoJsonSource>(MapLayers.NEARBY_FIELDS_SOURCE)?.setGeoJson(
            GeoJsonParser.fieldsToGeoJsonFeatureCollection(simplifiedNearby)
        )
    }

    // 1. Field boundary (only when field changes; simplifies massive multi-vertex rings smoothly)
    val newFieldId = data.field?.id ?: "__NONE__"
    if (cache.fieldId != newFieldId) {
        cache.fieldId = newFieldId
        val renderField = data.field?.let { raw ->
            if (raw.outerRing.size > 64) {
                raw.copy(outerRing = SpatialFieldIndex.simplifyRing(raw.outerRing, toleranceMeters = 0.5))
            } else {
                raw
            }
        }
        style.getSourceAs<GeoJsonSource>(MapLayers.FIELD_SOURCE)?.setGeoJson(
            renderField?.let { GeoJsonParser.fieldToGeoJsonFeatureCollection(it) }
                ?: GeoJsonParser.EMPTY_FEATURE_COLLECTION
        )
    }

    // 2. Parallel swaths & active swath (only when plan or activeSwathIndex changes)
    val planChanged = cache.guidancePlan !== data.guidancePlan
    val activeChanged = cache.activeSwathIndex != data.activeSwathIndex
    if (planChanged || activeChanged) {
        val plan = data.guidancePlan
        if (planChanged) {
            cache.guidancePlan = plan
            val abLines = plan?.lines?.filter { it.isPrimaryAb }.orEmpty()
            style.getSourceAs<GeoJsonSource>(MapLayers.AB_SOURCE)?.setGeoJson(
                linesToFeatureCollection(abLines, "ab")
            )
        }
        cache.activeSwathIndex = data.activeSwathIndex
        val activeLines = plan?.lines?.filter {
            !it.isPrimaryAb && data.activeSwathIndex != null && it.swathIndex == data.activeSwathIndex
        }.orEmpty()
        val parallelLines = plan?.lines?.filter {
            !it.isPrimaryAb && (data.activeSwathIndex == null || it.swathIndex != data.activeSwathIndex)
        }.orEmpty()
        style.getSourceAs<GeoJsonSource>(MapLayers.PARALLEL_SOURCE)?.setGeoJson(
            linesToFeatureCollection(parallelLines, "parallel")
        )
        style.getSourceAs<GeoJsonSource>(MapLayers.ACTIVE_SWATH_SOURCE)?.setGeoJson(
            linesToFeatureCollection(activeLines, "active")
        )
    }

    // 2b. Headland turn arcs & entry/exit waypoints (only when toggled or mission updates)
    if (cache.showHeadlandTurns != data.showHeadlandTurns || cache.waypointMission !== data.waypointMission) {
        cache.showHeadlandTurns = data.showHeadlandTurns
        cache.waypointMission = data.waypointMission
        val mission = data.waypointMission
        if (data.showHeadlandTurns && mission != null && mission.waypoints.isNotEmpty()) {
            val turnArcFeatures = mutableListOf<String>()
            val currentArc = mutableListOf<GeoPoint>()
            val wps = mission.waypoints
            for (idx in wps.indices) {
                val wp = wps[idx]
                when (wp.role) {
                    WaypointRole.PASS_EXIT -> {
                        currentArc.clear()
                        currentArc.add(wp.position)
                    }
                    WaypointRole.HEADLAND_TURN -> {
                        if (currentArc.isNotEmpty()) currentArc.add(wp.position)
                    }
                    WaypointRole.PASS_ENTRY -> {
                        if (currentArc.size >= 2) {
                            currentArc.add(wp.position)
                            val coords = currentArc.joinToString(",") { "[${it.longitude},${it.latitude}]" }
                            turnArcFeatures.add(
                                """{"type":"Feature","properties":{"kind":"headland_turn"},"geometry":{"type":"LineString","coordinates":[$coords]}}"""
                            )
                        }
                        currentArc.clear()
                    }
                }
            }
            style.getSourceAs<GeoJsonSource>(MapLayers.HEADLAND_TURNS_SOURCE)?.setGeoJson(
                """{"type":"FeatureCollection","features":[${turnArcFeatures.joinToString(",")}]}"""
            )
            val markerPoints = wps.filter { it.role != WaypointRole.HEADLAND_TURN }
                .map { it.position to if (it.role == WaypointRole.PASS_ENTRY) "IN" else "OUT" }
            style.getSourceAs<GeoJsonSource>(MapLayers.WAYPOINT_MARKERS_SOURCE)?.setGeoJson(
                GeoJsonParser.pointsToFeatureCollection(markerPoints)
            )
        } else {
            style.getSourceAs<GeoJsonSource>(MapLayers.HEADLAND_TURNS_SOURCE)
                ?.setGeoJson(GeoJsonParser.EMPTY_FEATURE_COLLECTION)
            style.getSourceAs<GeoJsonSource>(MapLayers.WAYPOINT_MARKERS_SOURCE)
                ?.setGeoJson(GeoJsonParser.EMPTY_FEATURE_COLLECTION)
        }
    }

    // 3. Route Lab overlay (only when toggle/graph/result changes)
    if (cache.showRouteOverlay != data.showRouteOverlay ||
        cache.routeGraph !== data.routeGraph ||
        cache.routeResult !== data.routeResult
    ) {
        cache.showRouteOverlay = data.showRouteOverlay
        cache.routeGraph = data.routeGraph
        cache.routeResult = data.routeResult

        if (data.showRouteOverlay && data.routeGraph != null) {
            val edgeFeatures = data.routeGraph.edges.mapNotNull { edge ->
                val from = data.routeGraph.nodeMap[edge.fromId]?.position ?: return@mapNotNull null
                val to = data.routeGraph.nodeMap[edge.toId]?.position ?: return@mapNotNull null
                """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[[${from.longitude},${from.latitude}],[${to.longitude},${to.latitude}]]}}"""
            }
            style.getSourceAs<GeoJsonSource>(MapLayers.ROUTE_EDGES_SOURCE)?.setGeoJson(
                """{"type":"FeatureCollection","features":[${edgeFeatures.joinToString(",")}]}"""
            )
            style.getSourceAs<GeoJsonSource>(MapLayers.ROUTE_NODES_SOURCE)?.setGeoJson(
                GeoJsonParser.pointsToFeatureCollection(
                    data.routeGraph.nodes.map { it.position to it.label }
                )
            )
            val pathPoints = data.routeResult?.lineStringPoints.orEmpty()
            style.getSourceAs<GeoJsonSource>(MapLayers.ROUTE_PATH_SOURCE)?.setGeoJson(
                GeoJsonParser.lineStringToFeatureCollection(pathPoints, "route")
            )
        } else {
            style.getSourceAs<GeoJsonSource>(MapLayers.ROUTE_EDGES_SOURCE)
                ?.setGeoJson(GeoJsonParser.EMPTY_FEATURE_COLLECTION)
            style.getSourceAs<GeoJsonSource>(MapLayers.ROUTE_NODES_SOURCE)
                ?.setGeoJson(GeoJsonParser.EMPTY_FEATURE_COLLECTION)
            style.getSourceAs<GeoJsonSource>(MapLayers.ROUTE_PATH_SOURCE)
                ?.setGeoJson(GeoJsonParser.EMPTY_FEATURE_COLLECTION)
        }
    }

    // 4. Saved track overlay (only when reference changes)
    if (cache.savedTrackPoints !== data.savedTrackPoints) {
        cache.savedTrackPoints = data.savedTrackPoints
        style.getSourceAs<GeoJsonSource>(MapLayers.SAVED_TRACK_SOURCE)?.setGeoJson(
            GeoJsonParser.lineStringToFeatureCollection(data.savedTrackPoints, "saved")
        )
    }

    // 5. Live recording trail (only when a new point is added or cleared)
    val liveSize = data.liveTrackPoints.size
    val liveLast = data.liveTrackPoints.lastOrNull()
    if (cache.liveTrackSize != liveSize || cache.liveTrackLast != liveLast) {
        cache.liveTrackSize = liveSize
        cache.liveTrackLast = liveLast
        style.getSourceAs<GeoJsonSource>(MapLayers.LIVE_TRACK_SOURCE)?.setGeoJson(
            GeoJsonParser.lineStringToFeatureCollection(data.liveTrackPoints, "live")
        )
    }

    // 6. A/B markers (only when points change)
    if (cache.pointA != data.pointA || cache.pointB != data.pointB) {
        cache.pointA = data.pointA
        cache.pointB = data.pointB
        val abMarkers = buildList {
            data.pointA?.let { add(it to "A") }
            data.pointB?.let { add(it to "B") }
        }
        style.getSourceAs<GeoJsonSource>(MapLayers.AB_POINTS_SOURCE)?.setGeoJson(
            GeoJsonParser.pointsToFeatureCollection(abMarkers)
        )
    }

    // 7. Tractor position & bearing (updates cleanly without touching any other layer!)
    if (cache.tractorPos != data.tractorPosition) {
        cache.tractorPos = data.tractorPosition
        style.getSourceAs<GeoJsonSource>(MapLayers.TRACTOR_SOURCE)?.setGeoJson(
            GeoJsonParser.pointsToFeatureCollection(listOf(data.tractorPosition to "Tractor"))
        )
    }
    if (cache.tractorBearing != data.tractorBearingDegrees) {
        cache.tractorBearing = data.tractorBearingDegrees
        style.getLayerAs<SymbolLayer>(MapLayers.TRACTOR_ICON_LAYER)?.setProperties(
            iconRotate(data.tractorBearingDegrees.toFloat())
        )
    }
}

private fun linesToFeatureCollection(
    lines: List<GuidanceLine>,
    kind: String
): String {
    if (lines.isEmpty()) return GeoJsonParser.EMPTY_FEATURE_COLLECTION
    val features = lines.joinToString(",") { line ->
        """{"type":"Feature","properties":{"kind":"$kind"},"geometry":{"type":"LineString","coordinates":[[${line.start.longitude},${line.start.latitude}],[${line.end.longitude},${line.end.latitude}]]}}"""
    }
    return """{"type":"FeatureCollection","features":[$features]}"""
}

private fun createTractorArrowBitmap(): Bitmap {
    val size = 60
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F59E0B")
        style = Paint.Style.FILL
    }
    val path = Path().apply {
        moveTo(size / 2f, 9f)
        lineTo(size - 15f, size - 13f)
        lineTo(size / 2f, size - 22f)
        lineTo(15f, size - 13f)
        close()
    }
    canvas.drawPath(path, paint)
    return bitmap
}
