// Package declaration: places A* right alongside Dijkstra inside `navigation`.
package com.example.fieldnav.navigation

// CoordinateConverter gives straight-line Haversine distance in metres for our "compass guess".
import com.example.fieldnav.geo.CoordinateConverter
// PriorityQueue always pops the junction with the lowest fScore = (cost so far + guess to goal).
import java.util.PriorityQueue

/**
 * A* (A-Star) Shortest-Path Algorithm.
 *
 * Like Dijkstra, A* guarantees the exact cheapest path, but it adds a smart
 * "compass guess" (straight-line distance to the goal). That heuristic pulls
 * the search toward the destination so it usually checks fewer nodes than Dijkstra.
 */
object AStar {

    // Stores both `gScore` (known cost from start) and `fScore` (gScore + straight-line guess).
    private data class AStarEntry(
        val nodeId: String,
        val gScore: Double,
        val fScore: Double
    ) : Comparable<AStarEntry> {
        override fun compareTo(other: AStarEntry): Int = fScore.compareTo(other.fScore)
    }

    fun findShortestPath(
        graph: RouteGraph,
        startId: String,
        destinationId: String
    ): RouteResult {
        val startNode = graph.nodeMap[startId]
        val destNode = graph.nodeMap[destinationId]
        if (startNode == null || destNode == null) {
            return RouteResult("A*", emptyList(), 0.0, 0.0, 0, found = false)
        }
        if (startId == destinationId) {
            return RouteResult("A*", listOf(startNode), 0.0, 0.0, 1, found = true)
        }

        // Admissibility rule: never overestimate the remaining cost, so multiply distance by the cheapest edge factor.
        val minMultiplier = graph.edges.minOfOrNull { it.costMultiplier }?.coerceAtLeast(0.1) ?: 1.0

        fun heuristic(nodeId: String): Double {
            val node = graph.nodeMap[nodeId] ?: return 0.0
            return CoordinateConverter.distanceMeters(node.position, destNode.position) * minMultiplier
        }

        val gScores = HashMap<String, Double>().apply {
            graph.nodes.forEach { put(it.id, Double.POSITIVE_INFINITY) }
            put(startId, 0.0)
        }
        val distMeters = HashMap<String, Double>().apply {
            put(startId, 0.0)
        }
        val prev = HashMap<String, String>()
        val closedSet = HashSet<String>()
        val openQueue = PriorityQueue<AStarEntry>()
        openQueue.add(AStarEntry(startId, gScore = 0.0, fScore = heuristic(startId)))

        var explored = 0

        while (openQueue.isNotEmpty()) {
            val current = openQueue.poll() ?: break
            if (!closedSet.add(current.nodeId)) continue
            explored++

            if (current.nodeId == destinationId) {
                break
            }

            for ((edge, neighborId) in graph.neighborsOf(current.nodeId)) {
                if (neighborId in closedSet) continue
                val tentativeG = current.gScore + edge.weight
                val existingG = gScores[neighborId] ?: Double.POSITIVE_INFINITY
                if (tentativeG < existingG) {
                    gScores[neighborId] = tentativeG
                    distMeters[neighborId] = (distMeters[current.nodeId] ?: 0.0) + edge.distanceMeters
                    prev[neighborId] = current.nodeId
                    // f = actual cost spent so far + optimistic straight-line estimate to finish.
                    val f = tentativeG + heuristic(neighborId)
                    openQueue.add(AStarEntry(neighborId, gScore = tentativeG, fScore = f))
                }
            }
        }

        val finalCost = gScores[destinationId] ?: Double.POSITIVE_INFINITY
        if (!finalCost.isFinite()) {
            return RouteResult("A*", emptyList(), 0.0, 0.0, explored, found = false)
        }

        val pathIds = mutableListOf<String>()
        var cursor: String? = destinationId
        while (cursor != null) {
            pathIds.add(cursor)
            cursor = prev[cursor]
        }
        pathIds.reverse()

        val nodes = pathIds.mapNotNull { graph.nodeMap[it] }
        return RouteResult(
            algorithmName = "A*",
            pathNodes = nodes,
            totalCost = finalCost,
            totalDistanceMeters = distMeters[destinationId] ?: 0.0,
            nodesExplored = explored,
            found = true
        )
    }
}
