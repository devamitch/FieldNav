// Package declaration: groups all map geometry & math files inside the `geo` module.
package com.example.fieldnav.geo

// Import our domain data classes:
// GeoPoint = GPS latitude/longitude in degrees (like Google Maps).
// MetricPoint = flat X/Y coordinates in metres (easy for spacing crop rows).
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.MetricPoint
// Standard Kotlin math utilities (trigonometry, square roots, absolute values).
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Converts between GPS degrees (WGS84) and flat local metres (East / North).
 *
 * Why a non-Android developer needs this:
 * GPS gives curved Earth angles (e.g. 13.1400° N, 77.5999° E), where 1 degree of longitude
 * shrinks as you move away from the equator. You cannot simply add "4 metres" to a GPS degree!
 * So we convert GPS degrees into flat metres centered on the field, do exact geometry math
 * (like 3.90 m implement spacing), and then convert back to GPS degrees for MapLibre to draw.
 */
object CoordinateConverter {

    // Radius of the Earth in metres (WGS84 equatorial radius = 6,378,137 m).
    private const val EARTH_RADIUS_METERS = AppConstants.Geo.EARTH_RADIUS_METERS

    /**
     * Converts a GPS [point] into flat East/North metres measured from [origin].
     */
    fun toMetric(point: GeoPoint, origin: GeoPoint): MetricPoint {
        val originLatRad = Math.toRadians(origin.latitude)
        val dLonRad = Math.toRadians(point.longitude - origin.longitude)
        val dLatRad = Math.toRadians(point.latitude - origin.latitude)
        // Multiply longitude difference by cos(latitude) to account for Earth's curvature at this latitude.
        val east = dLonRad * EARTH_RADIUS_METERS * cos(originLatRad)
        val north = dLatRad * EARTH_RADIUS_METERS
        return MetricPoint(eastMeters = east, northMeters = north)
    }

    /**
     * Converts flat East/North metres [metric] back into GPS latitude/longitude around [origin].
     */
    fun toGeo(metric: MetricPoint, origin: GeoPoint): GeoPoint {
        val originLatRad = Math.toRadians(origin.latitude)
        val cosLat = cos(originLatRad).coerceAtLeast(1e-6) // Guard against division by zero near poles.
        val dLatDeg = Math.toDegrees(metric.northMeters / EARTH_RADIUS_METERS)
        val dLonDeg = Math.toDegrees(metric.eastMeters / (EARTH_RADIUS_METERS * cosLat))
        return GeoPoint(
            latitude = origin.latitude + dLatDeg,
            longitude = origin.longitude + dLonDeg
        )
    }

    /**
     * Computes true surface distance in metres between two GPS points using the Haversine formula.
     */
    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2.0 * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Computes straight-line distance in metres between two flat local points (Pythagorean theorem).
     */
    fun metricDistance(a: MetricPoint, b: MetricPoint): Double =
        hypot(b.eastMeters - a.eastMeters, b.northMeters - a.northMeters)

    /**
     * Returns compass direction in degrees [0, 360): 0 = North, 90 = East, 180 = South, 270 = West.
     */
    fun bearingDegrees(from: GeoPoint, to: GeoPoint): Double {
        val m = toMetric(to, from)
        val rad = atan2(m.eastMeters, m.northMeters) // Note: atan2(east, north) gives clockwise compass angle.
        return normalizeDegrees(Math.toDegrees(rad))
    }

    /** Wraps any angle cleanly into [0.0, 360.0). */
    fun normalizeDegrees(deg: Double): Double {
        val mod = deg % 360.0
        return if (mod < 0.0) mod + 360.0 else mod
    }

    /** Computes the smallest signed turn angle (-180..+180) from one compass bearing to another. */
    fun shortestAngleDiffDegrees(fromDeg: Double, toDeg: Double): Double {
        var diff = (toDeg - fromDeg + 180.0) % 360.0
        if (diff < 0.0) diff += 360.0
        return diff - 180.0
    }

    /**
     * Calculates field area in hectares (1 hectare = 10,000 square metres) using the Shoelace formula.
     */
    fun computePolygonAreaHectares(ring: List<GeoPoint>): Double {
        if (ring.size < 3) return 0.0
        val origin = ring.first()
        val pts = ring.map { toMetric(it, origin) }
        var sum = 0.0
        for (i in pts.indices) {
            val p1 = pts[i]
            val p2 = pts[(i + 1) % pts.size]
            sum += (p1.eastMeters * p2.northMeters) - (p2.eastMeters * p1.northMeters)
        }
        return abs(sum) / 2.0 / 10_000.0
    }

    /**
     * Checks if a GPS coordinate lies inside a closed field boundary polygon (Ray-Casting algorithm).
     */
    fun isPointInsidePolygon(point: GeoPoint, ring: List<GeoPoint>): Boolean {
        if (ring.size < 3) return false
        val mRing = ring.map { toMetric(it, point) }
        return isMetricPointInsidePolygon(MetricPoint(0.0, 0.0), mRing)
    }

    /** Ray-casting point-in-polygon check in flat metric coordinates. */
    fun isMetricPointInsidePolygon(pt: MetricPoint, polygon: List<MetricPoint>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val xi = polygon[i].eastMeters
            val yi = polygon[i].northMeters
            val xj = polygon[j].eastMeters
            val yj = polygon[j].northMeters
            val intersects = ((yi > pt.northMeters) != (yj > pt.northMeters)) &&
                (pt.eastMeters < (xj - xi) * (pt.northMeters - yi) / ((yj - yi).takeIf { abs(it) > 1e-12 } ?: 1e-12) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    /**
     * Moves a starting GPS point by [distanceMeters] along a compass [bearingDegrees].
     */
    fun offsetByBearing(origin: GeoPoint, bearingDegrees: Double, distanceMeters: Double): GeoPoint {
        val rad = bearingDegrees * PI / 180.0
        val east = sin(rad) * distanceMeters
        val north = cos(rad) * distanceMeters
        return toGeo(MetricPoint(east, north), origin)
    }
}
