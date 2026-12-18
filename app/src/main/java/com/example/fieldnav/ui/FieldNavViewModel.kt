// Package declaration: places the main screen state coordinator (`ViewModel`) in `ui`.
package com.example.fieldnav.ui

// Android Application gives access to bundled assets & Room SQLite without leaking an Activity.
import android.app.Application
// AndroidViewModel survives phone rotation; viewModelScope cancels background work when closed.
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
// Data layer: Room database + repositories (clean interfaces so local storage can swap to cloud later).
import com.example.fieldnav.data.local.FieldNavDatabase
import com.example.fieldnav.data.repository.AppSettings
import com.example.fieldnav.data.repository.AssetFieldRepository
import com.example.fieldnav.data.repository.FieldRepository
import com.example.fieldnav.data.repository.RoomTrackRepository
import com.example.fieldnav.data.repository.RoomVehicleRepository
import com.example.fieldnav.data.repository.SettingsRepository
import com.example.fieldnav.data.repository.TrackRepository
import com.example.fieldnav.data.repository.VehicleRepository
// Domain models: plain Kotlin data classes representing tractor, implement, field, and telemetry state.
import com.example.fieldnav.domain.models.BackendProfile
import com.example.fieldnav.domain.models.CockpitThemeMode
import com.example.fieldnav.domain.models.CrossTrackTelemetry
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.GpsSourceMode
import com.example.fieldnav.domain.models.GpsStatus
import com.example.fieldnav.domain.models.GuidancePlan
import com.example.fieldnav.domain.models.ImplementConfig
import com.example.fieldnav.domain.models.MapStyleMode
import com.example.fieldnav.domain.models.PlacementMode
import com.example.fieldnav.domain.models.RecordedTrack
import com.example.fieldnav.domain.models.RecordingStatus
import com.example.fieldnav.domain.models.TractorConfig
import com.example.fieldnav.domain.models.TractorLocationState
// Geospatial math modules: coordinate conversion, cross-track error, parallel lines, spatial index, waypoints.
import com.example.fieldnav.geo.CoordinateConverter
import com.example.fieldnav.geo.CrossTrackCalculator
import com.example.fieldnav.geo.GeoBoundingBox
import com.example.fieldnav.geo.GuidanceGenerationResult
import com.example.fieldnav.geo.GuidanceGenerator
import com.example.fieldnav.geo.SpatialFieldIndex
import com.example.fieldnav.geo.WaypointFramework
import com.example.fieldnav.geo.WaypointMission
// ISOBUS-GEO (ISO 11783-10 TASKDATA.XML) tractor terminal import/export codec.
import com.example.fieldnav.isobus.IsobusParseResult
import com.example.fieldnav.isobus.IsobusTaskXmlCodec
// Location engines: simulator for testing indoors + FusedLocationProviderClient for real outdoor GPS.
import com.example.fieldnav.location.DeviceLocationManager
import com.example.fieldnav.location.LocationSimulator
// Graph pathfinding modules: Dijkstra & A* across headland road networks.
import com.example.fieldnav.navigation.RouteAlgorithm
import com.example.fieldnav.navigation.RouteGraph
import com.example.fieldnav.navigation.RoutePlanner
import com.example.fieldnav.navigation.RouteResult
// Real-time cloud sync: OkHttp WebSocket telemetry streamer + Retrofit REST contract.
import com.example.fieldnav.sync.TelemetryWebSocketClient
import com.example.fieldnav.sync.WebSocketStatus
import com.example.fieldnav.sync.WebSocketSyncState
// TrackRecorder filters GPS jitter and builds GeoJSON trails for Room storage.
import com.example.fieldnav.tracking.TrackRecorder
// Kotlin StateFlow (like React Zustand/Redux store) pushes immutable UI snapshots safely to Compose.
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Single immutable snapshot of everything shown across all 4 app tabs.
 * Think of this like one typed React state object: Compose re-renders only the widgets whose fields change.
 */
data class NavigationUiState(
    val availableFields: List<FieldBoundary> = emptyList(),
    val activeField: FieldBoundary? = null,
    val nearbyFields: List<FieldBoundary> = emptyList(),
    val fieldLoadWarnings: List<String> = emptyList(),
    val visibleViewportFieldsCount: Int = 0,
    val tractorConfig: TractorConfig = TractorConfig(),
    val implementConfig: ImplementConfig = ImplementConfig(),
    val gpsSourceMode: GpsSourceMode = GpsSourceMode.SIMULATOR,
    val tractorLocation: TractorLocationState = TractorLocationState(
        position = GeoPoint(13.13960, 77.59920)
    ),
    val placementMode: PlacementMode = PlacementMode.NONE,
    val pointA: GeoPoint? = null,
    val pointB: GeoPoint? = null,
    val guidancePlan: GuidancePlan? = null,
    val waypointMission: WaypointMission? = null,
    val showHeadlandTurns: Boolean = false,
    val crossTrack: CrossTrackTelemetry? = null,
    val recordingStatus: RecordingStatus = RecordingStatus.IDLE,
    val liveTrackPoints: List<GeoPoint> = emptyList(),
    val liveTrackDistanceMeters: Double = 0.0,
    val savedTracks: List<RecordedTrack> = emptyList(),
    val selectedSavedTrack: RecordedTrack? = null,
    val routeGraph: RouteGraph? = null,
    val routeAlgorithm: RouteAlgorithm = RouteAlgorithm.A_STAR,
    val routeStartNodeId: String = "gate",
    val routeEndNodeId: String = "depot",
    val routeResult: RouteResult? = null,
    val showRouteOverlayOnMap: Boolean = false,
    val appSettings: AppSettings = AppSettings(),
    val webSocketSyncState: WebSocketSyncState = WebSocketSyncState(),
    val basemapFallbackActive: Boolean = false,
    val cameraTarget: GeoPoint? = GeoPoint(13.14008, 77.59994),
    val cameraZoom: Double = 16.8,
    val cameraMoveNonce: Int = 0,
    val statusBanner: String? = null
)

/**
 * Main ViewModel ("brain" of FieldNav Mini).
 * Connects repositories, GPS streams, AB guidance math, headland waypoint generation,
 * ISOBUS XML import/export, and OkHttp WebSocket telemetry into one reactive `uiState`.
 */
class FieldNavViewModel(application: Application) : AndroidViewModel(application) {

    // Local SQLite Room database & repository implementations
    private val database = FieldNavDatabase.getInstance(application)
    private val fieldRepository: FieldRepository = AssetFieldRepository(application)
    private val trackRepository: TrackRepository = RoomTrackRepository(database.trackDao())
    private val vehicleRepository: VehicleRepository = RoomVehicleRepository(database.vehicleDao())
    private val settingsRepository = SettingsRepository(application)

    // Real-time location, recording, and WebSocket engines
    private val locationSimulator = LocationSimulator(viewModelScope)
    private val deviceLocationManager = DeviceLocationManager(application)
    private val trackRecorder = TrackRecorder()
    private val telemetryWebSocketClient = TelemetryWebSocketClient()

    private val _uiState = MutableStateFlow(NavigationUiState())
    val uiState: StateFlow<NavigationUiState> = _uiState.asStateFlow()

    init {
        loadBundledFields()
        observeRepositories()
        observeLocationStreams()
    }

    /** Loads all GeoJSON farm boundaries from `assets/fields/` on startup. */
    private fun loadBundledFields() {
        viewModelScope.launch {
            val result = fieldRepository.loadAvailableFields()
            val firstField = result.fields.firstOrNull()
            _uiState.update { state ->
                state.copy(
                    availableFields = result.fields,
                    fieldLoadWarnings = result.warnings
                )
            }
            if (firstField != null) {
                activateField(firstField, autoSeedAb = true)
            }
        }
    }

    /** Listens to Room tracks, saved tractor config, DataStore settings, and WebSocket status. */
    private fun observeRepositories() {
        viewModelScope.launch {
            trackRepository.observeTracks().collect { tracks ->
                _uiState.update { it.copy(savedTracks = tracks) }
            }
        }
        viewModelScope.launch {
            vehicleRepository.observeVehicleConfig().collect { (tractor, implement) ->
                _uiState.update { it.copy(tractorConfig = tractor, implementConfig = implement) }
                val current = _uiState.value
                if (current.activeField != null && current.pointA != null && current.pointB != null && current.guidancePlan != null) {
                    regenerateGuidanceSilently(current.activeField, current.pointA, current.pointB, implement, tractor)
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.update {
                    it.copy(
                        appSettings = settings,
                        basemapFallbackActive = settings.mapStyleMode == MapStyleMode.OFFLINE_FALLBACK
                    )
                }
            }
        }
        viewModelScope.launch {
            telemetryWebSocketClient.syncState.collect { wsState ->
                _uiState.update { it.copy(webSocketSyncState = wsState) }
            }
        }
    }

    /** Subscribes to both the indoor GPS simulator and real outdoor FusedLocationProviderClient. */
    private fun observeLocationStreams() {
        viewModelScope.launch {
            locationSimulator.state.collect { simLoc ->
                if (_uiState.value.gpsSourceMode == GpsSourceMode.SIMULATOR) {
                    applyIncomingLocation(simLoc)
                }
            }
        }
        viewModelScope.launch {
            deviceLocationManager.state.collect { gpsLoc ->
                if (_uiState.value.gpsSourceMode == GpsSourceMode.DEVICE_GPS) {
                    applyIncomingLocation(gpsLoc)
                }
            }
        }
    }

    /** Updates cross-track error, live track trail, and optional WebSocket stream on each GPS tick. */
    private fun applyIncomingLocation(loc: TractorLocationState) {
        val current = _uiState.value
        val activeField = current.activeField
        val inside = activeField?.let {
            CoordinateConverter.isPointInsidePolygon(loc.position, it.outerRing)
        } ?: false
        val enrichedLoc = loc.copy(isInsideActiveField = inside)

        val addedToTrack = trackRecorder.onLocationUpdate(enrichedLoc)
        val crossTrack = CrossTrackCalculator.calculate(
            tractorPosition = enrichedLoc.position,
            tractorBearingDegrees = enrichedLoc.bearingDegrees,
            tractorSpeedMps = enrichedLoc.speedMps,
            plan = current.guidancePlan
        )

        // If user connected the live WebSocket stream, send each telemetry tick as JSON.
        if (telemetryWebSocketClient.syncState.value.status == WebSocketStatus.CONNECTED) {
            telemetryWebSocketClient.sendTelemetry(
                fieldId = activeField?.id ?: "unknown",
                tractor = enrichedLoc,
                crossTrack = crossTrack
            )
        }

        _uiState.update { state ->
            state.copy(
                tractorLocation = enrichedLoc,
                crossTrack = crossTrack,
                liveTrackPoints = if (addedToTrack) trackRecorder.recordedPoints else state.liveTrackPoints,
                liveTrackDistanceMeters = if (addedToTrack) trackRecorder.distanceMeters else state.liveTrackDistanceMeters
            )
        }
    }

    fun selectField(fieldId: String) {
        val field = _uiState.value.availableFields.find { it.id == fieldId } ?: return
        activateField(field, autoSeedAb = true)
    }

    /** Activates a field boundary, builds its headland road graph, AB swaths, and drivable waypoint mission. */
    private fun activateField(field: FieldBoundary, autoSeedAb: Boolean) {
        deviceLocationManager.setActiveField(field)
        val graph = RoutePlanner.buildFieldRouteGraph(field)
        val initialRoute = RoutePlanner.calculateRoute(
            graph = graph,
            startId = "gate",
            destinationId = "depot",
            algorithm = _uiState.value.routeAlgorithm
        )

        // Seed sensible A & B points on the southern edge of the field for quick exploration
        val ring = field.outerRing
        val defaultA = if (autoSeedAb && ring.size >= 2) ring[0] else null
        val defaultB = if (autoSeedAb && ring.size >= 2) ring[1] else null

        val guidance = if (defaultA != null && defaultB != null) {
            when (val res = GuidanceGenerator.generateParallelGuidance(field, defaultA, defaultB, _uiState.value.implementConfig)) {
                is GuidanceGenerationResult.Success -> res.plan
                is GuidanceGenerationResult.InvalidInput -> null
            }
        } else {
            null
        }

        // Convert straight virtual lines into sequenced back-and-forth waypoints + curved headland U-turns.
        val mission = guidance?.let {
            WaypointFramework.generateMissionWaypoints(it, _uiState.value.tractorConfig)
        }

        // Spatial index check: filter nearby farm plots overlapping a ~3 km viewport around this field.
        val visibleFields = GeoBoundingBox.fromPoints(field.outerRing)?.let { box ->
            val padded = GeoBoundingBox(
                minLatitude = box.minLatitude - 0.03,
                maxLatitude = box.maxLatitude + 0.03,
                minLongitude = box.minLongitude - 0.03,
                maxLongitude = box.maxLongitude + 0.03
            )
            SpatialFieldIndex.filterFieldsInViewport(_uiState.value.availableFields, padded)
        } ?: _uiState.value.availableFields
        val nearbyFields = visibleFields.filter { it.id != field.id }

        locationSimulator.configureForField(field, guidance)

        _uiState.update { state ->
            state.copy(
                activeField = field,
                nearbyFields = nearbyFields,
                visibleViewportFieldsCount = visibleFields.size,
                pointA = defaultA,
                pointB = defaultB,
                guidancePlan = guidance,
                waypointMission = mission,
                placementMode = PlacementMode.NONE,
                routeGraph = graph,
                routeStartNodeId = "gate",
                routeEndNodeId = "depot",
                routeResult = initialRoute,
                cameraTarget = field.centroid,
                cameraZoom = if (field.areaHectares > 10.0) 15.6 else 16.8,
                cameraMoveNonce = state.cameraMoveNonce + 1,
                statusBanner = "Loaded ${field.name} (${String.format("%.2f", field.areaHectares)} ha)"
            )
        }
    }

    fun beginSetPointA() {
        _uiState.update {
            it.copy(
                placementMode = PlacementMode.SET_POINT_A,
                statusBanner = "Tap the map or tap 'Drop at Tractor' to set Point A"
            )
        }
    }

    fun beginSetPointB() {
        _uiState.update {
            it.copy(
                placementMode = PlacementMode.SET_POINT_B,
                statusBanner = "Tap the map or tap 'Drop at Tractor' to set Point B"
            )
        }
    }

    fun cancelPlacementMode() {
        _uiState.update { it.copy(placementMode = PlacementMode.NONE) }
    }

    fun onMapTapped(point: GeoPoint) {
        when (_uiState.value.placementMode) {
            PlacementMode.SET_POINT_A -> {
                _uiState.update {
                    it.copy(
                        pointA = point,
                        placementMode = PlacementMode.NONE,
                        statusBanner = "Point A updated. Set Point B or tap Guidance."
                    )
                }
            }
            PlacementMode.SET_POINT_B -> {
                _uiState.update {
                    it.copy(
                        pointB = point,
                        placementMode = PlacementMode.NONE,
                        statusBanner = "Point B updated. Tap Guidance to generate parallel lines."
                    )
                }
            }
            PlacementMode.NONE -> Unit
        }
    }

    fun dropPointAtTractor() {
        val tractorPos = _uiState.value.tractorLocation.position
        when (_uiState.value.placementMode) {
            PlacementMode.SET_POINT_A -> {
                _uiState.update {
                    it.copy(
                        pointA = tractorPos,
                        placementMode = PlacementMode.NONE,
                        statusBanner = "Point A dropped at tractor GPS position."
                    )
                }
            }
            PlacementMode.SET_POINT_B -> {
                _uiState.update {
                    it.copy(
                        pointB = tractorPos,
                        placementMode = PlacementMode.NONE,
                        statusBanner = "Point B dropped at tractor GPS position."
                    )
                }
            }
            PlacementMode.NONE -> Unit
        }
    }

    fun generateGuidance() {
        val state = _uiState.value
        val field = state.activeField ?: return
        val a = state.pointA
        val b = state.pointB
        if (a == null || b == null) {
            _uiState.update { it.copy(statusBanner = "Please set both Point A and Point B first.") }
            return
        }
        when (val result = GuidanceGenerator.generateParallelGuidance(field, a, b, state.implementConfig)) {
            is GuidanceGenerationResult.Success -> {
                locationSimulator.configureForField(field, result.plan)
                val mission = WaypointFramework.generateMissionWaypoints(result.plan, state.tractorConfig)
                val xte = CrossTrackCalculator.calculate(
                    tractorPosition = state.tractorLocation.position,
                    tractorBearingDegrees = state.tractorLocation.bearingDegrees,
                    tractorSpeedMps = state.tractorLocation.speedMps,
                    plan = result.plan
                )
                _uiState.update {
                    it.copy(
                        guidancePlan = result.plan,
                        waypointMission = mission,
                        crossTrack = xte,
                        statusBanner = "Generated ${result.plan.lines.size} swaths & ${mission.waypoints.size} headland waypoints"
                    )
                }
            }
            is GuidanceGenerationResult.InvalidInput -> {
                _uiState.update { it.copy(statusBanner = result.reason) }
            }
        }
    }

    private fun regenerateGuidanceSilently(
        field: FieldBoundary,
        a: GeoPoint,
        b: GeoPoint,
        implement: ImplementConfig,
        tractor: TractorConfig
    ) {
        val res = GuidanceGenerator.generateParallelGuidance(field, a, b, implement)
        if (res is GuidanceGenerationResult.Success) {
            locationSimulator.configureForField(field, res.plan)
            val mission = WaypointFramework.generateMissionWaypoints(res.plan, tractor)
            _uiState.update { it.copy(guidancePlan = res.plan, waypointMission = mission) }
        }
    }

    fun toggleSimulation() {
        val current = _uiState.value
        if (current.gpsSourceMode == GpsSourceMode.DEVICE_GPS) {
            deviceLocationManager.stopForegroundUpdates()
            _uiState.update { it.copy(gpsSourceMode = GpsSourceMode.SIMULATOR) }
            locationSimulator.start()
            return
        }
        if (current.tractorLocation.status == GpsStatus.SIMULATING) {
            locationSimulator.pause()
            _uiState.update { it.copy(statusBanner = "Tractor simulation paused.") }
        } else {
            locationSimulator.start()
            _uiState.update { it.copy(statusBanner = "Tractor simulation active.") }
        }
    }

    fun resetSimulation() {
        locationSimulator.reset()
        _uiState.update { it.copy(statusBanner = "Simulator reset to field start.") }
    }

    fun hasDeviceLocationPermission(): Boolean = deviceLocationManager.hasLocationPermission()

    fun activateDeviceGps() {
        locationSimulator.pause()
        _uiState.update {
            it.copy(
                gpsSourceMode = GpsSourceMode.DEVICE_GPS,
                statusBanner = "Listening for foreground device GPS..."
            )
        }
        deviceLocationManager.startForegroundUpdates()
    }

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) {
            activateDeviceGps()
        } else {
            _uiState.update {
                it.copy(
                    gpsSourceMode = GpsSourceMode.SIMULATOR,
                    tractorLocation = it.tractorLocation.copy(status = GpsStatus.PERMISSION_REQUIRED),
                    statusBanner = "Location permission denied. Continuing in Simulator mode."
                )
            }
        }
    }

    fun startOrResumeRecording() {
        when (trackRecorder.status) {
            RecordingStatus.IDLE -> {
                trackRecorder.start(_uiState.value.tractorLocation)
                _uiState.update {
                    it.copy(
                        recordingStatus = RecordingStatus.RECORDING,
                        liveTrackPoints = trackRecorder.recordedPoints,
                        liveTrackDistanceMeters = 0.0,
                        statusBanner = "Recording GPS track..."
                    )
                }
            }
            RecordingStatus.PAUSED -> {
                trackRecorder.resume()
                _uiState.update {
                    it.copy(
                        recordingStatus = RecordingStatus.RECORDING,
                        statusBanner = "Track recording resumed."
                    )
                }
            }
            RecordingStatus.RECORDING -> Unit
        }
    }

    fun pauseRecording() {
        trackRecorder.pause()
        _uiState.update {
            it.copy(
                recordingStatus = trackRecorder.status,
                statusBanner = "Track recording paused (${trackRecorder.pointCount} pts)."
            )
        }
    }

    fun saveCurrentTrack(customName: String) {
        val track = trackRecorder.buildTrackForSave(_uiState.value.activeField, customName)
        if (track == null) {
            _uiState.update {
                it.copy(statusBanner = "Move the tractor to record at least 2 points before saving.")
            }
            return
        }
        viewModelScope.launch {
            trackRepository.saveTrack(track)
            trackRecorder.reset()
            _uiState.update {
                it.copy(
                    recordingStatus = RecordingStatus.IDLE,
                    liveTrackPoints = emptyList(),
                    liveTrackDistanceMeters = 0.0,
                    selectedSavedTrack = track,
                    statusBanner = "Saved '${track.name}' (${String.format("%.1f", track.distanceMeters)} m)"
                )
            }
        }
    }

    fun viewSavedTrackOnMap(track: RecordedTrack) {
        val target = track.points.firstOrNull() ?: _uiState.value.activeField?.centroid
        _uiState.update {
            it.copy(
                selectedSavedTrack = track,
                cameraTarget = target,
                cameraZoom = 16.8,
                cameraMoveNonce = it.cameraMoveNonce + 1,
                statusBanner = "Showing saved track '${track.name}'"
            )
        }
    }

    fun clearSavedTrackOverlay() {
        _uiState.update { it.copy(selectedSavedTrack = null) }
    }

    fun deleteSavedTrack(trackId: Long) {
        viewModelScope.launch {
            trackRepository.deleteTrack(trackId)
            _uiState.update { state ->
                val cleared = if (state.selectedSavedTrack?.id == trackId) null else state.selectedSavedTrack
                state.copy(selectedSavedTrack = cleared, statusBanner = "Deleted saved track.")
            }
        }
    }

    fun resetNavigation() {
        locationSimulator.reset()
        trackRecorder.reset()
        _uiState.update {
            it.copy(
                pointA = null,
                pointB = null,
                guidancePlan = null,
                crossTrack = null,
                placementMode = PlacementMode.NONE,
                recordingStatus = RecordingStatus.IDLE,
                liveTrackPoints = emptyList(),
                liveTrackDistanceMeters = 0.0,
                selectedSavedTrack = null,
                statusBanner = "Navigation, AB lines, and active recording reset."
            )
        }
    }

    fun saveVehicleAndImplement(tractor: TractorConfig, implement: ImplementConfig) {
        viewModelScope.launch {
            vehicleRepository.saveVehicleConfig(tractor, implement)
            _uiState.update {
                it.copy(
                    tractorConfig = tractor,
                    implementConfig = implement,
                    statusBanner = "Saved vehicle config (effective spacing ${String.format("%.2f", implement.effectiveSpacingMeters)} m)"
                )
            }
        }
    }

    fun selectRouteStart(nodeId: String) {
        _uiState.update { it.copy(routeStartNodeId = nodeId) }
        runRouteCalculation()
    }

    fun selectRouteEnd(nodeId: String) {
        _uiState.update { it.copy(routeEndNodeId = nodeId) }
        runRouteCalculation()
    }

    fun selectRouteAlgorithm(algorithm: RouteAlgorithm) {
        _uiState.update { it.copy(routeAlgorithm = algorithm) }
        runRouteCalculation()
    }

    fun runRouteCalculation() {
        val state = _uiState.value
        val graph = state.routeGraph ?: return
        val result = RoutePlanner.calculateRoute(
            graph = graph,
            startId = state.routeStartNodeId,
            destinationId = state.routeEndNodeId,
            algorithm = state.routeAlgorithm
        )
        _uiState.update {
            it.copy(
                routeResult = result,
                showRouteOverlayOnMap = true
            )
        }
    }

    fun setRouteOverlayVisible(visible: Boolean) {
        _uiState.update { it.copy(showRouteOverlayOnMap = visible) }
    }

    /** Toggles drawing curved headland U-turns & pass entry/exit waypoints on the MapLibre canvas. */
    fun setHeadlandTurnsVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                showHeadlandTurns = visible,
                statusBanner = if (visible) "Showing headland turn arcs & waypoints on map." else "Headland turn arcs hidden."
            )
        }
    }

    /** Generates an ISO 11783-10 (`TASKDATA.XML`) document for any field boundary + active AB line. */
    fun buildIsobusXmlForField(field: FieldBoundary): String {
        val state = _uiState.value
        val matchingPlan = state.guidancePlan?.takeIf { it.fieldId == field.id }
        val matchingTracks = state.savedTracks.filter { it.fieldId == field.id }
        return IsobusTaskXmlCodec.exportTaskDataXml(
            field = field,
            guidancePlan = matchingPlan,
            implement = state.implementConfig,
            tracks = matchingTracks
        )
    }

    /**
     * Exports [field] to ISO 11783-10 XML and immediately parses it back via [IsobusTaskXmlCodec]
     * to verify hardware terminal compatibility and activate the imported boundary.
     */
    fun testIsobusRoundTripImport(field: FieldBoundary): String {
        val xml = buildIsobusXmlForField(field)
        return when (val parsed = IsobusTaskXmlCodec.parseTaskDataXml(xml)) {
            is IsobusParseResult.Success -> {
                val corners = (parsed.field.outerRing.size - 1).coerceAtLeast(3)
                val abStatus = if (parsed.pointA != null && parsed.pointB != null) "AB <GPN> preserved" else "Boundary <PLN> only"
                val msg = "ISOXML verified: ${parsed.field.name} ($corners pts, $abStatus)"
                _uiState.update { it.copy(statusBanner = msg) }
                msg
            }
            is IsobusParseResult.Error -> {
                _uiState.update { it.copy(statusBanner = parsed.reason) }
                parsed.reason
            }
        }
    }

    /** Connects the real OkHttp WebSocket client to the configured FastAPI/cloud endpoint. */
    fun connectWebSocketStream(baseUrl: String) {
        telemetryWebSocketClient.connect(baseUrl)
    }

    /** Cleanly closes any open WebSocket telemetry stream. */
    fun disconnectWebSocketStream() {
        telemetryWebSocketClient.disconnect()
    }

    fun updateThemeMode(mode: CockpitThemeMode) {
        viewModelScope.launch {
            settingsRepository.updateThemeMode(mode)
        }
    }

    fun cycleThemeMode() {
        val modes = CockpitThemeMode.entries
        val current = _uiState.value.appSettings.themeMode
        val next = modes[(modes.indexOf(current) + 1) % modes.size]
        updateThemeMode(next)
        _uiState.update { it.copy(statusBanner = "Theme switched to ${next.displayName}") }
    }

    fun updateMapStyleMode(mode: MapStyleMode) {
        viewModelScope.launch {
            settingsRepository.updateMapStyleMode(mode)
        }
    }

    fun updateTileUrl(url: String) {
        viewModelScope.launch {
            settingsRepository.updateTileUrl(url)
        }
    }

    fun updateBackendConfig(profile: BackendProfile, customUrl: String) {
        viewModelScope.launch {
            settingsRepository.updateBackendConfig(profile, customUrl)
        }
    }

    fun onBasemapLoadFailed() {
        if (_uiState.value.appSettings.mapStyleMode == MapStyleMode.OSM_ONLINE && !_uiState.value.basemapFallbackActive) {
            _uiState.update {
                it.copy(
                    basemapFallbackActive = true,
                    statusBanner = "Basemap tiles unavailable offline—showing local field geometry."
                )
            }
        }
    }

    fun recenterOnField() {
        val centroid = _uiState.value.activeField?.centroid ?: return
        _uiState.update {
            it.copy(
                cameraTarget = centroid,
                cameraZoom = 16.8,
                cameraMoveNonce = it.cameraMoveNonce + 1
            )
        }
    }

    fun recenterOnTractor() {
        val pos = _uiState.value.tractorLocation.position
        _uiState.update {
            it.copy(
                cameraTarget = pos,
                cameraZoom = 17.5,
                cameraMoveNonce = it.cameraMoveNonce + 1
            )
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    override fun onCleared() {
        super.onCleared()
        deviceLocationManager.stopForegroundUpdates()
        telemetryWebSocketClient.disconnect()
    }
}
