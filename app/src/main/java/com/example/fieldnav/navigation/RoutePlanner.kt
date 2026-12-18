// Package declaration: places the farm road-graph builder inside `navigation`.
package com.example.fieldnav.navigation

// Domain models & CoordinateConverter so nodes/edges adapt proportionally to any loaded field size.
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.MetricPoint
import com.example.fieldnav.geo.CoordinateConverter

/** Lets the user switch between Dijkstra and A* inside Route Lab. */
enum class RouteAlgorithm {
    DIJKSTRA,
    A_STAR
}

/**
 * Builds an illustrative agricultural headland/access navigation graph for the active field
 * and runs Dijkstra or A* independently.
 *
 * Why edges have cost multipliers:
 * A 100 m shortcut across a muddy wet spot (2.10x cost = 210) is "more expensive" for a tractor
 * than a 140 m drive along a firm gravel bund road (1.0x cost = 140), so both algorithms route
 * around the mud!
 */
object RoutePlanner {

    /** Creates 7 named waypoints scaled to fit inside whatever field boundary is loaded. */
    fun buildFieldRouteGraph(field: FieldBoundary): RouteGraph {
        val origin = field.centroid
        val ring = field.outerRing.dropLast(1).ifEmpty { field.outerRing }
        val metrics = ring.map { CoordinateConverter.toMetric(it, origin) }
        val minE = metrics.minOfOrNull { it.eastMeters } ?: -100.0
        val maxE = metrics.maxOfOrNull { it.eastMeters } ?: 100.0
        val minN = metrics.minOfOrNull { it.northMeters } ?: -70.0
        val maxN = metrics.maxOfOrNull { it.northMeters } ?: 70.0

        val spanE = (maxE - minE).coerceAtLeast(40.0)
        val spanN = (maxN - minN).coerceAtLeast(40.0)

        fun pt(eFrac: Double, nFrac: Double): GeoPoint {
            val e = minE + spanE * eFrac
            val n = minN + spanN * nFrac
            return CoordinateConverter.toGeo(MetricPoint(e, n), origin)
        }

        val nodes = listOf(
            RouteNode("gate", "N1 Gate", pt(0.06, 0.10), "South-West Entry Gate"),
            RouteNode("west_headland", "N2 W-Head", pt(0.08, 0.86), "North-West Turning Headland"),
            RouteNode("pump", "N3 Pump", pt(0.45, 0.15), "Borewell & Valve Station"),
            RouteNode("culvert", "N4 Culvert", pt(0.50, 0.52), "Center Track Crossing"),
            RouteNode("north_edge", "N5 N-Track", pt(0.55, 0.88), "Firm North Bund Road"),
            RouteNode("east_marsh", "N6 Wet Spot", pt(0.84, 0.36), "Soft Irrigated Soil"),
            RouteNode("depot", "N7 Depot", pt(0.92, 0.84), "North-East Refill Bay")
        )
        val byId = nodes.associateBy { it.id }

        fun edge(from: String, to: String, mult: Double, label: String): RouteEdge {
            val d = CoordinateConverter.distanceMeters(byId.getValue(from).position, byId.getValue(to).position)
            return RouteEdge(from, to, d, mult, label)
        }

        val edges = listOf(
            edge("gate", "west_headland", 1.0, "Firm Headland"),
            edge("gate", "pump", 1.0, "Gravel Access"),
            edge("west_headland", "north_edge", 1.0, "Firm Bund"),
            edge("west_headland", "culvert", 1.35, "Tilled Furrow"),
            edge("pump", "culvert", 1.25, "Center Lane"),
            edge("pump", "east_marsh", 2.10, "Damp Furrow (High Cost)"),
            edge("culvert", "north_edge", 1.15, "Cross Track"),
            edge("culvert", "east_marsh", 1.90, "Soft Loam"),
            edge("culvert", "depot", 1.45, "Diagonal Cut"),
            edge("north_edge", "depot", 1.0, "Firm Bund"),
            edge("east_marsh", "depot", 1.65, "East Headland")
        )

        return RouteGraph(nodes, edges)
    }

    /** Dispatches the selected shortest-path solver ([DIJKSTRA] or [A_STAR]). */
    fun calculateRoute(
        graph: RouteGraph,
        startId: String,
        destinationId: String,
        algorithm: RouteAlgorithm
    ): RouteResult = when (algorithm) {
        RouteAlgorithm.DIJKSTRA -> Dijkstra.findShortestPath(graph, startId, destinationId)
        RouteAlgorithm.A_STAR -> AStar.findShortestPath(graph, startId, destinationId)
    }
}
