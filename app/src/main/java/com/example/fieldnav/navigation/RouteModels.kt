// Package declaration: groups graph pathfinding data models with Dijkstra & A*.
package com.example.fieldnav.navigation

// GeoPoint holds each junction's GPS coordinate (latitude, longitude).
import com.example.fieldnav.domain.models.GeoPoint

/**
 * One junction/landmark on a farm road or headland (e.g., Entry Gate, Pump, Depot).
 */
data class RouteNode(
    val id: String,
    val label: String,
    val position: GeoPoint,
    val description: String = ""
)

/**
 * A drivable road segment connecting two junctions.
 * [costMultiplier] models ground condition (1.0 = firm road, 2.1 = muddy furrow).
 */
data class RouteEdge(
    val fromId: String,
    val toId: String,
    val distanceMeters: Double,
    val costMultiplier: Double = 1.0,
    val surfaceLabel: String = "Firm Headland"
) {
    /** Total traversal cost used by Dijkstra & A*: longer or muddier roads cost more. */
    val weight: Double get() = distanceMeters * costMultiplier
}

/**
 * Complete network of junctions ([nodes]) and roads ([edges]) around a field.
 */
data class RouteGraph(
    val nodes: List<RouteNode>,
    val edges: List<RouteEdge>
) {
    // Fast lookup table so algorithms can find any node by ID in O(1) time.
    val nodeMap: Map<String, RouteNode> = nodes.associateBy { it.id }

    /** Returns every road connected to [nodeId] (travels both directions along each edge). */
    fun neighborsOf(nodeId: String): List<Pair<RouteEdge, String>> =
        edges.mapNotNull { edge ->
            when {
                edge.fromId == nodeId -> edge to edge.toId
                edge.toId == nodeId -> edge to edge.fromId
                else -> null
            }
        }
}

/**
 * Final answer returned by Dijkstra or A* so the UI can compare explored nodes, cost, and path.
 */
data class RouteResult(
    val algorithmName: String,
    val pathNodes: List<RouteNode>,
    val totalCost: Double,
    val totalDistanceMeters: Double,
    val nodesExplored: Int,
    val found: Boolean
) {
    /** Converts the chosen node sequence into GPS coordinates for MapLibre to draw as a line. */
    val lineStringPoints: List<GeoPoint>
        get() = pathNodes.map { it.position }
}
