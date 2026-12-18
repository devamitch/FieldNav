// Package declaration: places the parallel swath math inside our geospatial (`geo`) module.
package com.example.fieldnav.geo

// AppConstants holds safe limits (e.g. minimum 1m between A and B, max 400 lines on huge farms).
import com.example.fieldnav.core.constants.AppConstants
// Domain models: field polygon, GPS coordinates, output guidance lines, and implement dimensions.
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.GuidanceLine
import com.example.fieldnav.domain.models.GuidancePlan
import com.example.fieldnav.domain.models.ImplementConfig
import com.example.fieldnav.domain.models.MetricPoint
// Standard Kotlin math utilities for vector lengths, rounding row counts, and direction angles.
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

/**
 * Sealed result type: forces callers to handle either a valid [Success] plan or a clear [InvalidInput] message.
 */
sealed interface GuidanceGenerationResult {
    data class Success(val plan: GuidancePlan) : GuidanceGenerationResult
    data class InvalidInput(val reason: String) : GuidanceGenerationResult
}

/**
 * Virtual Line Model Generator: turns Points A & B + Implement Spacing into parallel swaths.
 *
 * How this works in plain English:
 * 1. Convert the field corners and Points A & B from GPS degrees into flat local metres.
 * 2. Find the straight forward arrow from Point A to Point B, plus a 90-degree sideways arrow.
 * 3. Step sideways across the field by (Implement Width - Overlap) metres at a time.
 * 4. Trim (clip) every parallel line so it stops cleanly at the field border.
 * 5. Convert the trimmed endpoints back to GPS coordinates so MapLibre can draw them.
 */
object GuidanceGenerator {

    private const val MIN_AB_SEPARATION_METERS = AppConstants.Geo.MIN_AB_SEPARATION_METERS
    private const val MAX_SWATH_COUNT = AppConstants.Geo.MAX_SWATH_COUNT

    fun generateParallelGuidance(
        field: FieldBoundary,
        pointA: GeoPoint,
        pointB: GeoPoint,
        implement: ImplementConfig
    ): GuidanceGenerationResult {
        if (field.outerRing.size < 4) {
            return GuidanceGenerationResult.InvalidInput("Field boundary polygon is incomplete.")
        }
        val spacing = implement.effectiveSpacingMeters
        if (!spacing.isFinite() || spacing <= 0.1) {
            return GuidanceGenerationResult.InvalidInput("Effective swath spacing must be greater than 0.1 m.")
        }

        // Step 1: Convert GPS degrees into flat metres centered on the middle of the field
        val origin = field.centroid
        val mA = CoordinateConverter.toMetric(pointA, origin)
        val mB = CoordinateConverter.toMetric(pointB, origin)
        val mPolygon = field.outerRing.map { CoordinateConverter.toMetric(it, origin) }

        // Step 2: Check that Points A and B are far enough apart to define a direction
        val dx = mB.eastMeters - mA.eastMeters
        val dy = mB.northMeters - mA.northMeters
        val abLength = hypot(dx, dy)
        if (!abLength.isFinite() || abLength < MIN_AB_SEPARATION_METERS) {
            return GuidanceGenerationResult.InvalidInput(
                "Points A and B must be at least ${MIN_AB_SEPARATION_METERS.toInt()} m apart."
            )
        }

        // Step 3: Build a 1-metre forward arrow (ux, uy) and 1-metre sideways arrow (nx, ny)
        val ux = dx / abLength
        val uy = dy / abLength
        val nx = uy
        val ny = -ux

        val desiredHeading = CoordinateConverter.normalizeDegrees(Math.toDegrees(atan2(ux, uy)))

        // Step 4: Measure how wide the field reaches to the left and right of the A-B line
        val baseDot = mA.eastMeters * nx + mA.northMeters * ny + implement.offsetMeters
        var minProj = Double.POSITIVE_INFINITY
        var maxProj = Double.NEGATIVE_INFINITY
        for (v in mPolygon) {
            val signedDist = (v.eastMeters * nx + v.northMeters * ny) - baseDot
            if (signedDist < minProj) minProj = signedDist
            if (signedDist > maxProj) maxProj = signedDist
        }

        val startIndex = floor(minProj / spacing).toInt() - 1
        val endIndex = ceil(maxProj / spacing).toInt() + 1
        val totalSpan = endIndex - startIndex + 1
        if (totalSpan > MAX_SWATH_COUNT) {
            return GuidanceGenerationResult.InvalidInput("Swath count exceeds safe display limit ($MAX_SWATH_COUNT).")
        }

        val generatedLines = mutableListOf<GuidanceLine>()

        // Always include the user's explicit A->B reference line (clipped or full AB if outside)
        val abClipped = clipInfiniteLineToPolygon(
            anchor = MetricPoint(
                eastMeters = mA.eastMeters + nx * implement.offsetMeters,
                northMeters = mA.northMeters + ny * implement.offsetMeters
            ),
            ux = ux,
            uy = uy,
            polygon = mPolygon
        )
        if (abClipped.isNotEmpty()) {
            abClipped.forEach { (p1, p2) ->
                generatedLines.add(
                    GuidanceLine(
                        swathIndex = 0,
                        start = CoordinateConverter.toGeo(p1, origin),
                        end = CoordinateConverter.toGeo(p2, origin),
                        isPrimaryAb = true
                    )
                )
            }
        } else {
            // If A & B were placed just outside the field, still draw the AB reference segment
            generatedLines.add(
                GuidanceLine(
                    swathIndex = 0,
                    start = pointA,
                    end = pointB,
                    isPrimaryAb = true
                )
            )
        }

        for (k in startIndex..endIndex) {
            if (k == 0 && abClipped.isNotEmpty()) continue
            val shift = k * spacing + implement.offsetMeters
            val anchor = MetricPoint(
                eastMeters = mA.eastMeters + nx * shift,
                northMeters = mA.northMeters + ny * shift
            )
            val segments = clipInfiniteLineToPolygon(anchor, ux, uy, mPolygon)
            for ((sStart, sEnd) in segments) {
                if (CoordinateConverter.metricDistance(sStart, sEnd) >= 0.5) {
                    generatedLines.add(
                        GuidanceLine(
                            swathIndex = k,
                            start = CoordinateConverter.toGeo(sStart, origin),
                            end = CoordinateConverter.toGeo(sEnd, origin),
                            isPrimaryAb = false
                        )
                    )
                }
            }
        }

        return GuidanceGenerationResult.Success(
            GuidancePlan(
                fieldId = field.id,
                pointA = pointA,
                pointB = pointB,
                desiredHeadingDegrees = desiredHeading,
                effectiveSpacingMeters = spacing,
                lines = generatedLines.sortedBy { it.swathIndex }
            )
        )
    }

    /**
     * Intersects infinite line P(t) = anchor + t*(ux, uy) with polygon edges
     * and keeps only subsegments whose midpoints lie strictly inside the polygon.
     */
    internal fun clipInfiniteLineToPolygon(
        anchor: MetricPoint,
        ux: Double,
        uy: Double,
        polygon: List<MetricPoint>
    ): List<Pair<MetricPoint, MetricPoint>> {
        if (polygon.size < 3) return emptyList()
        val ring = if (polygon.first() == polygon.last()) polygon else polygon + polygon.first()
        val tValues = mutableListOf<Double>()

        for (i in 0 until ring.lastIndex) {
            val v1 = ring[i]
            val v2 = ring[i + 1]
            val ex = v2.eastMeters - v1.eastMeters
            val ey = v2.northMeters - v1.northMeters

            // Solve: anchor + t*u = v1 + s*e
            val denom = ux * ey - uy * ex
            if (abs(denom) < 1e-10) continue // Parallel to edge

            val rx = v1.eastMeters - anchor.eastMeters
            val ry = v1.northMeters - anchor.northMeters

            val t = (rx * ey - ry * ex) / denom
            val s = (rx * uy - ry * ux) / denom

            if (s >= -1e-7 && s <= 1.0 + 1e-7) {
                tValues.add(t)
            }
        }

        if (tValues.size < 2) return emptyList()
        tValues.sort()

        // Deduplicate near-identical vertex intersections
        val uniqueT = mutableListOf<Double>()
        for (t in tValues) {
            if (uniqueT.isEmpty() || abs(t - uniqueT.last()) > 1e-5) {
                uniqueT.add(t)
            }
        }

        val segments = mutableListOf<Pair<MetricPoint, MetricPoint>>()
        for (i in 0 until uniqueT.lastIndex) {
            val t0 = uniqueT[i]
            val t1 = uniqueT[i + 1]
            if (t1 - t0 < 1e-4) continue
            val tMid = (t0 + t1) * 0.5
            val midPt = MetricPoint(anchor.eastMeters + tMid * ux, anchor.northMeters + tMid * uy)
            if (CoordinateConverter.isMetricPointInsidePolygon(midPt, ring)) {
                val pStart = MetricPoint(anchor.eastMeters + t0 * ux, anchor.northMeters + t0 * uy)
                val pEnd = MetricPoint(anchor.eastMeters + t1 * ux, anchor.northMeters + t1 * uy)
                segments.add(pStart to pEnd)
            }
        }
        return segments
    }
}
