// Package declaration: organizes all geospatial (map math & geometry) files into one folder.
package com.example.fieldnav.geo

// Import our app's domain models (GeoPoint = GPS latitude/longitude, FieldBoundary = farm polygon).
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.GuidanceLine
// Standard Kotlin math helpers: abs() makes negative numbers positive; max() picks the larger number.
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Represents a simple rectangular map window ("Bounding Box") using GPS degrees.
 *
 * Why this exists (even for non-developers):
 * Imagine standing on a huge 5,000-hectare farm with 200 fields. Drawing every single field
 * and guidance line across the whole country on the phone screen at once would waste battery
 * and slow down the map. A bounding box lets us ask: "Is this field inside the visible screen?"
 */
data class GeoBoundingBox(
    val minLatitude: Double,
    val maxLatitude: Double,
    val minLongitude: Double,
    val maxLongitude: Double
) {
    /**
     * Checks whether this rectangle overlaps another rectangle.
     * Used for fast "viewport culling" (skip drawing things outside the camera screen).
     */
    fun intersects(other: GeoBoundingBox): Boolean {
        val latOverlap = minLatitude <= other.maxLatitude && maxLatitude >= other.minLatitude
        val lonOverlap = minLongitude <= other.maxLongitude && maxLongitude >= other.minLongitude
        return latOverlap && lonOverlap
    }

    /**
     * Checks if a single GPS point lies inside this rectangle.
     */
    fun contains(point: GeoPoint): Boolean =
        point.latitude in minLatitude..maxLatitude &&
            point.longitude in minLongitude..maxLongitude

    companion object {
        /**
         * Computes the tightest rectangle around any list of GPS points (like a field boundary).
         */
        fun fromPoints(points: List<GeoPoint>): GeoBoundingBox? {
            if (points.isEmpty()) return null
            var minLat = Double.POSITIVE_INFINITY
            var maxLat = Double.NEGATIVE_INFINITY
            var minLon = Double.POSITIVE_INFINITY
            var maxLon = Double.NEGATIVE_INFINITY
            for (pt in points) {
                minLat = min(minLat, pt.latitude)
                maxLat = max(maxLat, pt.latitude)
                minLon = min(minLon, pt.longitude)
                maxLon = max(maxLon, pt.longitude)
            }
            return GeoBoundingBox(minLat, maxLat, minLon, maxLon)
        }
    }
}

/**
 * Scalable Mapping Scheme for Large Farms:
 * 1. Viewport Culling: quickly filters fields & guidance lines to only those inside the visible map box.
 * 2. Douglas-Peucker Simplification: reduces thousands of GPS boundary corners when zoomed far out
 *    so MapLibre OpenGL renders massive farms smoothly at 60 FPS without overheating.
 */
object SpatialFieldIndex {

    /**
     * Filters a large catalog of fields down to only the fields visible in [viewport].
     */
    fun filterFieldsInViewport(
        fields: List<FieldBoundary>,
        viewport: GeoBoundingBox
    ): List<FieldBoundary> = fields.filter { field ->
        val fieldBox = GeoBoundingBox.fromPoints(field.outerRing) ?: return@filter false
        fieldBox.intersects(viewport)
    }

    /**
     * Filters guidance swaths to only those whose bounding box overlaps [viewport].
     * On a 2 km wide estate with hundreds of passes, only visible swaths need GPU upload.
     */
    fun filterGuidanceLinesInViewport(
        lines: List<GuidanceLine>,
        viewport: GeoBoundingBox
    ): List<GuidanceLine> = lines.filter { line ->
        val minLat = min(line.start.latitude, line.end.latitude)
        val maxLat = max(line.start.latitude, line.end.latitude)
        val minLon = min(line.start.longitude, line.end.longitude)
        val maxLon = max(line.start.longitude, line.end.longitude)
        GeoBoundingBox(minLat, maxLat, minLon, maxLon).intersects(viewport)
    }

    /**
     * Douglas-Peucker Polygon Simplification (LOD = Level of Detail):
     * Keeps the essential shape of a field boundary while removing tiny zig-zag points smaller
     * than [toleranceMeters] when the farmer zooms out to look at the entire farm.
     */
    fun simplifyRing(
        ring: List<GeoPoint>,
        toleranceMeters: Double
    ): List<GeoPoint> {
        if (ring.size <= 4 || toleranceMeters <= 0.0) return ring
        val origin = ring.first()
        val openMetric = ring.dropLast(1).map { CoordinateConverter.toMetric(it, origin) }
        if (openMetric.size <= 3) return ring

        val simplifiedMetric = douglasPeucker(openMetric, toleranceMeters)
        val backToGeo = simplifiedMetric.map { CoordinateConverter.toGeo(it, origin) }
        return if (backToGeo.first() == backToGeo.last()) backToGeo else backToGeo + backToGeo.first()
    }

    private fun douglasPeucker(
        pts: List<com.example.fieldnav.domain.models.MetricPoint>,
        epsilon: Double
    ): List<com.example.fieldnav.domain.models.MetricPoint> {
        if (pts.size < 3) return pts
        val start = pts.first()
        val end = pts.last()

        var maxDist = 0.0
        var maxIdx = 0
        for (i in 1 until pts.lastIndex) {
            val d = perpendicularDistanceMeters(pts[i], start, end)
            if (d > maxDist) {
                maxDist = d
                maxIdx = i
            }
        }

        return if (maxDist > epsilon) {
            val left = douglasPeucker(pts.subList(0, maxIdx + 1), epsilon)
            val right = douglasPeucker(pts.subList(maxIdx, pts.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(start, end)
        }
    }

    private fun perpendicularDistanceMeters(
        p: com.example.fieldnav.domain.models.MetricPoint,
        a: com.example.fieldnav.domain.models.MetricPoint,
        b: com.example.fieldnav.domain.models.MetricPoint
    ): Double {
        val dx = b.eastMeters - a.eastMeters
        val dy = b.northMeters - a.northMeters
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-9) return CoordinateConverter.metricDistance(p, a)
        val area2 = abs(dy * p.eastMeters - dx * p.northMeters + b.eastMeters * a.northMeters - b.northMeters * a.eastMeters)
        return area2 / kotlin.math.sqrt(lenSq)
    }
}
