// Package declaration: groups tractor GPS trail recording logic inside `tracking`.
package com.example.fieldnav.tracking

// Domain models for field metadata, GPS coordinates, and recording status state machine.
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.RecordedTrack
import com.example.fieldnav.domain.models.RecordingStatus
import com.example.fieldnav.domain.models.TrackPoint
import com.example.fieldnav.domain.models.TractorLocationState
// CoordinateConverter gives Haversine distance in metres to filter tiny GPS wobble when stopped.
import com.example.fieldnav.geo.CoordinateConverter

/**
 * Accumulates filtered GPS samples into an active path and builds a [RecordedTrack]
 * ready for Room SQLite persistence and GeoJSON LineString serialization.
 */
class TrackRecorder {
    var status: RecordingStatus = RecordingStatus.IDLE
        private set

    private val points = mutableListOf<TrackPoint>()
    private var startedAtMillis: Long = 0L
    private var totalDistanceMeters: Double = 0.0

    val recordedPoints: List<GeoPoint>
        get() = points.map { it.position }

    val distanceMeters: Double
        get() = totalDistanceMeters

    val pointCount: Int
        get() = points.size

    /** Begins a fresh GPS recording and captures the tractor's starting point immediately. */
    fun start(initialLocation: TractorLocationState? = null) {
        points.clear()
        totalDistanceMeters = 0.0
        startedAtMillis = System.currentTimeMillis()
        status = RecordingStatus.RECORDING
        if (initialLocation != null) {
            recordSample(initialLocation, force = true)
        }
    }

    /** Temporarily pauses recording (e.g. while refilling fertilizer) without clearing points. */
    fun pause() {
        if (status == RecordingStatus.RECORDING) {
            status = RecordingStatus.PAUSED
        }
    }

    /** Continues appending new GPS points onto the paused trail. */
    fun resume() {
        if (status == RecordingStatus.PAUSED) {
            status = RecordingStatus.RECORDING
        }
    }

    /** Called on every incoming GPS tick; returns `true` only when a new point is accepted. */
    fun onLocationUpdate(location: TractorLocationState): Boolean {
        if (status != RecordingStatus.RECORDING) return false
        return recordSample(location, force = false)
    }

    /**
     * Jitter filter: skips recording a point if the tractor moved less than 0.5 m since the last sample,
     * keeping stored GeoJSON tracks clean and compact.
     */
    private fun recordSample(location: TractorLocationState, force: Boolean): Boolean {
        val last = points.lastOrNull()
        if (last != null && !force) {
            val step = CoordinateConverter.distanceMeters(last.position, location.position)
            if (step < 0.5) return false
            totalDistanceMeters += step
        }
        points.add(
            TrackPoint(
                position = location.position,
                timestampMillis = location.timestampMillis,
                speedMps = location.speedMps,
                bearingDegrees = location.bearingDegrees
            )
        )
        return true
    }

    /** Packages the recorded breadcrumbs into a [RecordedTrack] ready for SQLite Room storage. */
    fun buildTrackForSave(field: FieldBoundary?, customName: String): RecordedTrack? {
        if (points.size < 2) return null
        val now = System.currentTimeMillis()
        return RecordedTrack(
            name = customName.ifBlank { "Track ${points.size} pts" },
            fieldId = field?.id ?: "external",
            fieldName = field?.name ?: "External GPS",
            startedAtMillis = startedAtMillis.takeIf { it > 0L } ?: now,
            endedAtMillis = now,
            distanceMeters = totalDistanceMeters,
            points = recordedPoints
        )
    }

    /** Resets recorder state back to idle after saving or cancelling. */
    fun reset() {
        status = RecordingStatus.IDLE
        points.clear()
        totalDistanceMeters = 0.0
        startedAtMillis = 0L
    }
}
