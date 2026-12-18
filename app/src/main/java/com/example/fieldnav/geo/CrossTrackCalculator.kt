// Package declaration: places Cross-Track Error math inside our geospatial (`geo`) module.
package com.example.fieldnav.geo

// Domain models:
// - CrossTrackSide: tells the cab lightbar whether to steer LEFT, RIGHT, or stay ON_LINE.
// - CrossTrackTelemetry: holds distance off-line, active row number, and heading error.
// - GeoPoint: GPS coordinate (latitude, longitude).
// - GuidancePlan: the set of parallel crop-row swaths generated from Points A & B.
import com.example.fieldnav.domain.models.CrossTrackSide
import com.example.fieldnav.domain.models.CrossTrackTelemetry
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.GuidancePlan
// Kotlin standard math: abs() turns -2.5 into +2.5; hypot(x, y) finds straight line length sqrt(x² + y²).
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Calculates live Cross-Track Error (XTE) in plain terms:
 * - Finds which guidance line is closest to the tractor right now.
 * - Measures the exact sideways distance in metres from that line.
 * - Detects if the tractor is driving forward (A -> B) or returning (B -> A)
 *   so "Steer Left" and "Steer Right" always match the driver's view out the windshield.
 */
object CrossTrackCalculator {

    // Within 15 cm of the line, the tractor is considered centered ("ON_LINE").
    private const val ON_LINE_THRESHOLD_METERS = 0.15

    fun calculate(
        tractorPosition: GeoPoint,
        tractorBearingDegrees: Double,
        tractorSpeedMps: Double,
        plan: GuidancePlan?
    ): CrossTrackTelemetry? {
        if (plan == null || plan.lines.isEmpty()) return null

        // Convert the tractor's GPS position into flat local metres relative to Point A.
        val origin = plan.pointA
        val mTractor = CoordinateConverter.toMetric(tractorPosition, origin)

        // If the tractor is parked (< 0.25 m/s), GPS compass noise jumps around, so use the A->B heading.
        val effectiveBearing = if (tractorSpeedMps > 0.25) {
            CoordinateConverter.normalizeDegrees(tractorBearingDegrees)
        } else {
            plan.desiredHeadingDegrees
        }
        // Check if the tractor is driving in the opposite direction (turning back from B -> A).
        val diffFromAb = abs(
            CoordinateConverter.shortestAngleDiffDegrees(effectiveBearing, plan.desiredHeadingDegrees)
        )
        val isReversePass = diffFromAb > 90.0
        val desiredPassHeading = if (isReversePass) {
            CoordinateConverter.normalizeDegrees(plan.desiredHeadingDegrees + 180.0)
        } else {
            plan.desiredHeadingDegrees
        }

        var bestSwathIndex = 0
        var bestAbsDist = Double.POSITIVE_INFINITY
        var bestSignedOffset = 0.0

        // Loop over every parallel swath and find the closest one to the tractor.
        for (line in plan.lines) {
            val mStart = CoordinateConverter.toMetric(line.start, origin)
            val mEnd = CoordinateConverter.toMetric(line.end, origin)
            val dx = mEnd.eastMeters - mStart.eastMeters
            val dy = mEnd.northMeters - mStart.northMeters
            val len = hypot(dx, dy)
            if (len < 1e-6) continue

            // Build a 1-metre forward vector pointing along the tractor's current pass direction.
            val ux = if (isReversePass) -dx / len else dx / len
            val uy = if (isReversePass) -dy / len else dy / len

            // Rotate the forward vector 90° clockwise to get the "right-hand" sideways vector.
            val nx = uy
            val ny = -ux

            val relEast = mTractor.eastMeters - mStart.eastMeters
            val relNorth = mTractor.northMeters - mStart.northMeters

            // Dot product gives exact sideways distance in metres:
            // positive = tractor drifted RIGHT of line; negative = tractor drifted LEFT of line.
            val signedOffset = relEast * nx + relNorth * ny
            val absDist = abs(signedOffset)

            if (absDist < bestAbsDist) {
                bestAbsDist = absDist
                bestSignedOffset = signedOffset
                bestSwathIndex = line.swathIndex
            }
        }

        if (!bestAbsDist.isFinite()) return null

        // Convert signed offset into a clear driver steering instruction.
        val side = when {
            bestAbsDist <= ON_LINE_THRESHOLD_METERS -> CrossTrackSide.ON_LINE
            bestSignedOffset > 0.0 -> CrossTrackSide.STEER_LEFT
            else -> CrossTrackSide.STEER_RIGHT
        }

        val headingErr = CoordinateConverter.shortestAngleDiffDegrees(
            fromDeg = desiredPassHeading,
            toDeg = effectiveBearing
        )

        return CrossTrackTelemetry(
            distanceMeters = bestAbsDist,
            signedOffsetMeters = bestSignedOffset,
            activeSwathIndex = bestSwathIndex,
            side = side,
            currentHeadingDegrees = effectiveBearing,
            desiredHeadingDegrees = desiredPassHeading,
            headingErrorDegrees = headingErr
        )
    }
}
