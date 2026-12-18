// Package declaration: groups this waypoint builder with our other geospatial tools.
package com.example.fieldnav.geo

// Domain models: GPS coordinates, guidance swaths, tractor geometry (turning radius), and local metric points.
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.GuidanceLine
import com.example.fieldnav.domain.models.GuidancePlan
import com.example.fieldnav.domain.models.MetricPoint
import com.example.fieldnav.domain.models.TractorConfig
// Standard Kotlin trig functions used to draw smooth curved tractor U-turns at field edges.
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Classifies each waypoint generated along a tractor's field mission.
 * - PASS_ENTRY: The start of a straight crop row where the implement lowers into the soil.
 * - PASS_EXIT: The end of a straight crop row where the implement lifts out before turning.
 * - HEADLAND_TURN: An intermediate curved waypoint along the smooth U-turn at the headland.
 */
enum class WaypointRole {
    PASS_ENTRY,
    PASS_EXIT,
    HEADLAND_TURN
}

/**
 * One sequenced waypoint in a tractor mission plan.
 */
data class GuidanceWaypoint(
    val sequenceIndex: Int,
    val swathIndex: Int,
    val position: GeoPoint,
    val targetHeadingDegrees: Double,
    val role: WaypointRole,
    val implementEngaged: Boolean
)

/**
 * Complete Waypoint Mission built from a Virtual Line Model (GuidancePlan):
 * Orders parallel swaths in a Boustrophedon ("ox-turning") zig-zag pattern and inserts
 * smooth headland turning arcs that respect the tractor's minimum turning radius.
 */
data class WaypointMission(
    val fieldId: String,
    val waypoints: List<GuidanceWaypoint>,
    val totalWorkMeters: Double,
    val totalHeadlandTurnMeters: Double,
    val passCount: Int
)

/**
 * Waypoint Generation Framework:
 * Bridges "virtual guidance lines" (where to plant/spray) with an actual drivable sequence of
 * waypoints and curved headland turns for the tractor operator or autonomous steer controller.
 */
object WaypointFramework {

    /**
     * Generates a complete back-and-forth tractor mission from [plan] and [tractor].
     *
     * @param maxPasses Caps preview passes if desired so UI and Route Lab previews stay fast.
     * @param turnArcSteps Number of smooth curve points inserted into each headland U-turn.
     */
    fun generateMissionWaypoints(
        plan: GuidancePlan,
        tractor: TractorConfig,
        maxPasses: Int = 24,
        turnArcSteps: Int = 5
    ): WaypointMission {
        val orderedLines = plan.lines
            .sortedBy { it.swathIndex }
            .take(maxPasses.coerceAtLeast(1))

        if (orderedLines.isEmpty()) {
            return WaypointMission(plan.fieldId, emptyList(), 0.0, 0.0, 0)
        }

        val waypoints = mutableListOf<GuidanceWaypoint>()
        var seq = 0
        var workMeters = 0.0
        var turnMeters = 0.0
        var previousExit: Pair<GeoPoint, Double>? = null

        orderedLines.forEachIndexed { passIdx, line ->
            // Alternate travel direction each row (Boustrophedon pattern) to minimize empty driving.
            val reverse = passIdx % 2 == 1
            val entry = if (reverse) line.end else line.start
            val exit = if (reverse) line.start else line.end
            val passHeading = CoordinateConverter.bearingDegrees(entry, exit)

            // If we finished a previous row, build smooth curved headland turn waypoints to the next row.
            if (previousExit != null) {
                val (prevPos, prevHeading) = previousExit
                val turnPoints = buildHeadlandTurnArc(
                    fromPos = prevPos,
                    fromHeadingDeg = prevHeading,
                    toPos = entry,
                    turningRadiusMeters = tractor.minTurningRadiusMeters,
                    steps = turnArcSteps
                )
                var prevTurnPt = prevPos
                for (arcPt in turnPoints) {
                    turnMeters += CoordinateConverter.distanceMeters(prevTurnPt, arcPt)
                    waypoints.add(
                        GuidanceWaypoint(
                            sequenceIndex = seq++,
                            swathIndex = line.swathIndex,
                            position = arcPt,
                            targetHeadingDegrees = CoordinateConverter.bearingDegrees(prevTurnPt, arcPt),
                            role = WaypointRole.HEADLAND_TURN,
                            implementEngaged = false
                        )
                    )
                    prevTurnPt = arcPt
                }
                turnMeters += CoordinateConverter.distanceMeters(prevTurnPt, entry)
            }

            // Entry waypoint (lower implement)
            waypoints.add(
                GuidanceWaypoint(
                    sequenceIndex = seq++,
                    swathIndex = line.swathIndex,
                    position = entry,
                    targetHeadingDegrees = passHeading,
                    role = WaypointRole.PASS_ENTRY,
                    implementEngaged = true
                )
            )
            // Exit waypoint (lift implement)
            workMeters += CoordinateConverter.distanceMeters(entry, exit)
            waypoints.add(
                GuidanceWaypoint(
                    sequenceIndex = seq++,
                    swathIndex = line.swathIndex,
                    position = exit,
                    targetHeadingDegrees = passHeading,
                    role = WaypointRole.PASS_EXIT,
                    implementEngaged = false
                )
            )
            previousExit = exit to passHeading
        }

        return WaypointMission(
            fieldId = plan.fieldId,
            waypoints = waypoints,
            totalWorkMeters = workMeters,
            totalHeadlandTurnMeters = turnMeters,
            passCount = orderedLines.size
        )
    }

    /**
     * Generates smooth quadratic-like arc points curving outward in the headland by at least
     * [turningRadiusMeters] so the tractor swings wide enough without scraping adjacent rows.
     */
    private fun buildHeadlandTurnArc(
        fromPos: GeoPoint,
        fromHeadingDeg: Double,
        toPos: GeoPoint,
        turningRadiusMeters: Double,
        steps: Int
    ): List<GeoPoint> {
        if (steps <= 0) return emptyList()
        val origin = fromPos
        val mStart = MetricPoint(0.0, 0.0)
        val mEnd = CoordinateConverter.toMetric(toPos, origin)

        // Forward unit direction of the outgoing pass (0 deg = North, 90 deg = East)
        val hRad = fromHeadingDeg * PI / 180.0
        val fwdE = sin(hRad)
        val fwdN = cos(hRad)

        // Midpoint pushed forward into the headland by the tractor's safe turning radius
        val rowGap = hypot(mEnd.eastMeters - mStart.eastMeters, mEnd.northMeters - mStart.northMeters)
        val apexPush = maxOf(turningRadiusMeters, rowGap * 0.65)
        val ctrlE = (mStart.eastMeters + mEnd.eastMeters) * 0.5 + fwdE * apexPush
        val ctrlN = (mStart.northMeters + mEnd.northMeters) * 0.5 + fwdN * apexPush

        val arc = mutableListOf<GeoPoint>()
        for (i in 1..steps) {
            val t = i.toDouble() / (steps + 1).toDouble()
            val oneMinusT = 1.0 - t
            // Quadratic Bezier curve through (mStart -> control -> mEnd)
            val e = oneMinusT * oneMinusT * mStart.eastMeters +
                2.0 * oneMinusT * t * ctrlE +
                t * t * mEnd.eastMeters
            val n = oneMinusT * oneMinusT * mStart.northMeters +
                2.0 * oneMinusT * t * ctrlN +
                t * t * mEnd.northMeters
            arc.add(CoordinateConverter.toGeo(MetricPoint(e, n), origin))
        }
        return arc
    }
}
