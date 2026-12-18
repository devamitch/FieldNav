// Package declaration: holds all pure Kotlin "domain models" (the vocabulary of our farm app).
// Notice: this file imports ZERO Android framework classes so every model works in pure unit tests too!
package com.example.fieldnav.domain.models

/** A single GPS location on Earth using standard WGS84 latitude/longitude degrees. */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

/** A flat 2D coordinate measured in local metres East and North from a field origin. */
data class MetricPoint(
    val eastMeters: Double,
    val northMeters: Double
)

/**
 * Represents one agricultural plot/paddock loaded from GeoJSON or ISOBUS XML.
 * [outerRing] is a closed list of GPS corners where the first and last corner match.
 */
data class FieldBoundary(
    val id: String,
    val name: String,
    val region: String,
    val cropType: String,
    val areaHectares: Double,
    val outerRing: List<GeoPoint>,
    val properties: Map<String, String> = emptyMap(),
    val assetFileName: String = ""
) {
    /** Computes the geographic center point of the field polygon (used to center the map camera). */
    val centroid: GeoPoint
        get() {
            val ring = if (outerRing.size > 1 && outerRing.first() == outerRing.last()) {
                outerRing.dropLast(1)
            } else {
                outerRing
            }
            if (ring.isEmpty()) return GeoPoint(0.0, 0.0)
            val avgLat = ring.sumOf { it.latitude } / ring.size
            val avgLon = ring.sumOf { it.longitude } / ring.size
            return GeoPoint(avgLat, avgLon)
        }
}

/** Physical dimensions of the tractor, including [minTurningRadiusMeters] for headland U-turns. */
data class TractorConfig(
    val name: String = "TAFE 7515 Cab",
    val widthMeters: Double = 2.2,
    val lengthMeters: Double = 4.1,
    val minTurningRadiusMeters: Double = 4.5
)

/** Dimensions of the towed tool (sprayer, harrow, planter). */
data class ImplementConfig(
    val name: String = "FieldMaster Harrow 4m",
    val workingWidthMeters: Double = 4.0,
    val overlapMeters: Double = 0.10,
    val offsetMeters: Double = 0.0
) {
    /** Actual sideways distance between tractor passes after subtracting intentional overlap. */
    val effectiveSpacingMeters: Double
        get() = (workingWidthMeters - overlapMeters).coerceAtLeast(0.5)
}

/** One straight crop-row line inside a guidance plan (`swathIndex = 0` is the main A-B line). */
data class GuidanceLine(
    val swathIndex: Int,
    val start: GeoPoint,
    val end: GeoPoint,
    val isPrimaryAb: Boolean = false
)

/** Complete set of parallel crop-row swaths generated from Points A and B. */
data class GuidancePlan(
    val fieldId: String,
    val pointA: GeoPoint,
    val pointB: GeoPoint,
    val desiredHeadingDegrees: Double,
    val effectiveSpacingMeters: Double,
    val lines: List<GuidanceLine>
)

/** Plain steering command shown to the tractor operator on the cab lightbar. */
enum class CrossTrackSide {
    ON_LINE,
    STEER_LEFT,
    STEER_RIGHT
}

/** Live Cross-Track Error (XTE) snapshot comparing tractor position against the nearest swath. */
data class CrossTrackTelemetry(
    val distanceMeters: Double,
    val signedOffsetMeters: Double,
    val activeSwathIndex: Int,
    val side: CrossTrackSide,
    val currentHeadingDegrees: Double,
    val desiredHeadingDegrees: Double,
    val headingErrorDegrees: Double
)

/** Whether tractor GPS comes from the built-in simulator or the physical phone GPS chip. */
enum class GpsSourceMode {
    SIMULATOR,
    DEVICE_GPS
}

/** Human-readable health state of the active GPS source. */
enum class GpsStatus {
    SIMULATING,
    SIMULATION_PAUSED,
    DEVICE_SEARCHING,
    DEVICE_LOCKED,
    PERMISSION_REQUIRED,
    GPS_UNAVAILABLE
}

/** Current live tractor telemetry snapshot (location, speed, heading, accuracy, inside/outside field). */
data class TractorLocationState(
    val position: GeoPoint,
    val speedMps: Double = 0.0,
    val bearingDegrees: Double = 0.0,
    val accuracyMeters: Float = 1.0f,
    val timestampMillis: Long = System.currentTimeMillis(),
    val sourceMode: GpsSourceMode = GpsSourceMode.SIMULATOR,
    val status: GpsStatus = GpsStatus.SIMULATION_PAUSED,
    val isInsideActiveField: Boolean = true
) {
    /** Converts GPS speed from m/s into km/h for display. */
    val speedKmh: Double get() = speedMps * 3.6
}

/** State machine for recording a tractor drive trail. */
enum class RecordingStatus {
    IDLE,
    RECORDING,
    PAUSED
}

/** One bread-crumb point captured during track recording. */
data class TrackPoint(
    val position: GeoPoint,
    val timestampMillis: Long,
    val speedMps: Double,
    val bearingDegrees: Double
)

/** A completed tractor drive trail saved locally in SQLite (Room). */
data class RecordedTrack(
    val id: Long = 0L,
    val name: String,
    val fieldId: String,
    val fieldName: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val distanceMeters: Double,
    val points: List<GeoPoint>
)

/** Tracks whether the next map tap drops Point A or Point B. */
enum class PlacementMode {
    NONE,
    SET_POINT_A,
    SET_POINT_B
}

/** Controls whether MapLibre fetches OpenStreetMap tiles or draws pure vector lines offline. */
enum class MapStyleMode {
    OSM_ONLINE,
    OFFLINE_FALLBACK
}

/** Three switchable cab cockpit themes inspired by iOS Daylight, CarPlay Night, and Field Hardware. */
enum class CockpitThemeMode(val displayName: String, val subtitle: String) {
    IOS_DAYLIGHT("iOS Daylight", "Apple Maps bright glass"),
    CARPLAY_DARK("CarPlay Obsidian", "Zero-glare night cab"),
    TITANIUM_SAGE("Titanium Sage", "Warm tactile hardware")
}

/** Preset server URLs for connecting OkHttp WebSockets & Retrofit REST to a farm cloud server. */
enum class BackendProfile(val label: String, val defaultBaseUrl: String) {
    EMULATOR_LOCALHOST("Android Emulator (10.0.2.2)", "http://10.0.2.2:8000"),
    PHYSICAL_LAN("Physical Phone (LAN IP)", "http://192.168.1.50:8000"),
    PRODUCTION_HTTPS("Production (HTTPS)", "https://api.fieldnav.example.com")
}
