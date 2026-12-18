// Package declaration: groups the indoor tractor GPS simulator inside `location`.
package com.example.fieldnav.location

// Domain models for field boundaries, guidance swaths, GPS status, and metric helpers.
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.GpsSourceMode
import com.example.fieldnav.domain.models.GpsStatus
import com.example.fieldnav.domain.models.GuidancePlan
import com.example.fieldnav.domain.models.MetricPoint
import com.example.fieldnav.domain.models.TractorLocationState
import com.example.fieldnav.geo.CoordinateConverter
// Kotlin Coroutines run a lightweight timer loop (`delay`) without blocking the UI thread.
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Simulates realistic tractor GPS motion along an in-field multi-pass path
 * (or along the active AB guidance swaths when generated).
 * Why: lets engineers and farmers test guidance, lightbar steering, and track saving indoors.
 */
class LocationSimulator(
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(
        TractorLocationState(
            position = GeoPoint(13.13960, 77.59920),
            speedMps = 0.0,
            bearingDegrees = 85.0,
            accuracyMeters = 1.1f,
            sourceMode = GpsSourceMode.SIMULATOR,
            status = GpsStatus.SIMULATION_PAUSED,
            isInsideActiveField = true
        )
    )
    val state: StateFlow<TractorLocationState> = _state.asStateFlow()

    private var activeField: FieldBoundary? = null
    private var pathPoints: List<GeoPoint> = emptyList()
    private var segmentIndex: Int = 0
    private var segmentProgress: Double = 0.0
    // `Job` is a handle to the running background coroutine loop so `pause()` can cancel it cleanly.
    private var simJob: Job? = null

    private val simSpeedMps = com.example.fieldnav.core.constants.AppConstants.Simulation.DEFAULT_SPEED_MPS
    private val tickMillis = com.example.fieldnav.core.constants.AppConstants.Simulation.TICK_INTERVAL_MS

    /** Prepares the simulated tractor path along either generated AB swaths or the field box. */
    fun configureForField(field: FieldBoundary, guidancePlan: GuidancePlan? = null) {
        activeField = field
        pathPoints = buildSimulationRoute(field, guidancePlan)
        if (_state.value.status != GpsStatus.SIMULATING) {
            val startPt = pathPoints.firstOrNull() ?: field.centroid
            val nextPt = pathPoints.getOrNull(1) ?: startPt
            val bearing = if (startPt != nextPt) {
                CoordinateConverter.bearingDegrees(startPt, nextPt)
            } else {
                0.0
            }
            _state.value = TractorLocationState(
                position = startPt,
                speedMps = 0.0,
                bearingDegrees = bearing,
                accuracyMeters = 1.1f,
                timestampMillis = System.currentTimeMillis(),
                sourceMode = GpsSourceMode.SIMULATOR,
                status = GpsStatus.SIMULATION_PAUSED,
                isInsideActiveField = CoordinateConverter.isPointInsidePolygon(startPt, field.outerRing)
            )
        }
    }

    /** Starts driving the virtual tractor at 3 Hz (`333 ms` per step). */
    fun start() {
        val field = activeField ?: return
        if (pathPoints.size < 2) {
            pathPoints = buildSimulationRoute(field, null)
        }
        if (simJob?.isActive == true) return
        simJob = scope.launch {
            while (isActive) {
                advanceStep(field)
                delay(tickMillis)
            }
        }
    }

    /** Stops the virtual tractor in place without losing its progress. */
    fun pause() {
        simJob?.cancel()
        simJob = null
        val cur = _state.value
        _state.value = cur.copy(
            speedMps = 0.0,
            status = GpsStatus.SIMULATION_PAUSED,
            timestampMillis = System.currentTimeMillis()
        )
    }

    /** Stops simulation and returns the virtual tractor to the very start of the route. */
    fun reset() {
        simJob?.cancel()
        simJob = null
        segmentIndex = 0
        segmentProgress = 0.0
        val field = activeField
        val startPt = pathPoints.firstOrNull() ?: field?.centroid ?: GeoPoint(13.13960, 77.59920)
        val nextPt = pathPoints.getOrNull(1) ?: startPt
        val bearing = if (startPt != nextPt) {
            CoordinateConverter.bearingDegrees(startPt, nextPt)
        } else {
            0.0
        }
        _state.value = TractorLocationState(
            position = startPt,
            speedMps = 0.0,
            bearingDegrees = bearing,
            accuracyMeters = 1.1f,
            timestampMillis = System.currentTimeMillis(),
            sourceMode = GpsSourceMode.SIMULATOR,
            status = GpsStatus.SIMULATION_PAUSED,
            isInsideActiveField = field?.let {
                CoordinateConverter.isPointInsidePolygon(startPt, it.outerRing)
            } ?: true
        )
    }

    /** Advances the simulated tractor forward by `(speed * dt)` meters along the route polyline. */
    private fun advanceStep(field: FieldBoundary) {
        if (pathPoints.size < 2) return
        val dtSec = tickMillis / 1000.0
        var remainingMove = simSpeedMps * dtSec

        while (remainingMove > 0.0 && pathPoints.size >= 2) {
            val from = pathPoints[segmentIndex]
            val to = pathPoints[(segmentIndex + 1) % pathPoints.size]
            val segLen = CoordinateConverter.distanceMeters(from, to).coerceAtLeast(0.1)
            val distLeftOnSeg = segLen * (1.0 - segmentProgress)

            if (remainingMove < distLeftOnSeg) {
                segmentProgress += remainingMove / segLen
                remainingMove = 0.0
            } else {
                remainingMove -= distLeftOnSeg
                segmentIndex = (segmentIndex + 1) % pathPoints.size
                segmentProgress = 0.0
            }
        }

        val from = pathPoints[segmentIndex]
        val to = pathPoints[(segmentIndex + 1) % pathPoints.size]
        val lat = from.latitude + (to.latitude - from.latitude) * segmentProgress
        val lon = from.longitude + (to.longitude - from.longitude) * segmentProgress
        val pos = GeoPoint(lat, lon)
        val bearing = CoordinateConverter.bearingDegrees(from, to)

        _state.value = TractorLocationState(
            position = pos,
            speedMps = simSpeedMps,
            bearingDegrees = bearing,
            accuracyMeters = 1.1f,
            timestampMillis = System.currentTimeMillis(),
            sourceMode = GpsSourceMode.SIMULATOR,
            status = GpsStatus.SIMULATING,
            isInsideActiveField = CoordinateConverter.isPointInsidePolygon(pos, field.outerRing)
        )
    }

    /**
     * Generates a realistic back-and-forth ("boustrophedon" / ox-plowing) driving route.
     * Uses generated AB swaths if available, or creates 4 tidy interior passes inside the field box.
     */
    private fun buildSimulationRoute(
        field: FieldBoundary,
        guidancePlan: GuidancePlan?
    ): List<GeoPoint> {
        if (guidancePlan != null && guidancePlan.lines.isNotEmpty()) {
            // Alternate pass direction on odd vs. even swaths just like real tractor fieldwork.
            val swaths = guidancePlan.lines.take(6)
            val route = mutableListOf<GeoPoint>()
            swaths.forEachIndexed { idx, line ->
                if (idx % 2 == 0) {
                    route.add(line.start)
                    route.add(line.end)
                } else {
                    route.add(line.end)
                    route.add(line.start)
                }
            }
            if (route.size >= 2) return route
        }

        // Default multi-pass path inside field bounding box (shrunk to 72% so turns stay inside boundary).
        val origin = field.centroid
        val ring = field.outerRing.dropLast(1).ifEmpty { field.outerRing }
        val metrics = ring.map { CoordinateConverter.toMetric(it, origin) }
        val minE = (metrics.minOfOrNull { it.eastMeters } ?: -80.0) * 0.72
        val maxE = (metrics.maxOfOrNull { it.eastMeters } ?: 80.0) * 0.72
        val minN = (metrics.minOfOrNull { it.northMeters } ?: -50.0) * 0.72
        val maxN = (metrics.maxOfOrNull { it.northMeters } ?: 50.0) * 0.72

        val passes = 4
        val stepN = (maxN - minN) / (passes - 1).coerceAtLeast(1)
        val waypoints = mutableListOf<GeoPoint>()
        for (i in 0 until passes) {
            val n = minN + stepN * i
            val pLeft = CoordinateConverter.toGeo(MetricPoint(minE, n), origin)
            val pRight = CoordinateConverter.toGeo(MetricPoint(maxE, n), origin)
            if (i % 2 == 0) {
                waypoints.add(pLeft)
                waypoints.add(pRight)
            } else {
                waypoints.add(pRight)
                waypoints.add(pLeft)
            }
        }
        return waypoints
    }
}
