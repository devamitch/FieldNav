// Package declaration: places graph pathfinding algorithms inside `navigation`.
package com.example.fieldnav.navigation

// Java's PriorityQueue automatically hands us the junction with the lowest cost next—
// so we don't have to sort the open list manually on every step.
import java.util.PriorityQueue

/**
 * Dijkstra's Shortest-Path Algorithm (for farm roads and headlands).
 *
 * Think of Dijkstra as pouring water from the start node: it always visits the
 * closest unvisited junction next until it reaches the destination. It guarantees
 * the lowest total cost path (distance x ground difficulty).
 *
 * Note: Graph pathfinding connects discrete road junctions—it is NOT used to
 * draw parallel crop-row swaths across an open field.
 */
object Dijkstra {

    // Small helper row stored inside the PriorityQueue so it knows how to sort by `cost`.
    private data class NodeEntry(val nodeId: String, val cost: Double) : Comparable<NodeEntry> {
        override fun compareTo(other: NodeEntry): Int = cost.compareTo(other.cost)
    }

    fun findShortestPath(
        graph: RouteGraph,
        startId: String,
        destinationId: String
    ): RouteResult {
        if (startId !in graph.nodeMap || destinationId !in graph.nodeMap) {
            return RouteResult("Dijkstra", emptyList(), 0.0, 0.0, 0, found = false)
        }
        if (startId == destinationId) {
            val single = graph.nodeMap.getValue(startId)
            return RouteResult("Dijkstra", listOf(single), 0.0, 0.0, 1, found = true)
        }

        // `dist` remembers the cheapest cost found so far to reach each junction.
        val dist = HashMap<String, Double>().apply {
            graph.nodes.forEach { put(it.id, Double.POSITIVE_INFINITY) }
            put(startId, 0.0)
        }
        // `distMeters` tracks real physical metres separately from terrain-difficulty cost.
        val distMeters = HashMap<String, Double>().apply {
            put(startId, 0.0)
        }
        // `prev` is a breadcrumb trail: "to reach B cheaply, come from A".
        val prev = HashMap<String, String>()
        val visited = HashSet<String>()
        val queue = PriorityQueue<NodeEntry>()
        queue.add(NodeEntry(startId, 0.0))

        var explored = 0

        while (queue.isNotEmpty()) {
            // Pull the lowest-cost junction out of the queue.
            val current = queue.poll() ?: break
            if (!visited.add(current.nodeId)) continue
            explored++

            // Stop as soon as the destination is pulled from the front of the queue.
            if (current.nodeId == destinationId) {
                break
            }

            // Relax every road connected to `current`: check if going through `current` is cheaper.
            for ((edge, neighborId) in graph.neighborsOf(current.nodeId)) {
                if (neighborId in visited) continue
                val candidateCost = current.cost + edge.weight
                val existingCost = dist[neighborId] ?: Double.POSITIVE_INFINITY
                if (candidateCost < existingCost) {
                    dist[neighborId] = candidateCost
                    distMeters[neighborId] = (distMeters[current.nodeId] ?: 0.0) + edge.distanceMeters
                    prev[neighborId] = current.nodeId
                    queue.add(NodeEntry(neighborId, candidateCost))
                }
            }
        }

        val finalCost = dist[destinationId] ?: Double.POSITIVE_INFINITY
        if (!finalCost.isFinite()) {
            return RouteResult("Dijkstra", emptyList(), 0.0, 0.0, explored, found = false)
        }

        // Walk the `prev` breadcrumbs backwards from destination -> start, then reverse the list.
        val pathIds = mutableListOf<String>()
        var cursor: String? = destinationId
        while (cursor != null) {
            pathIds.add(cursor)
            cursor = prev[cursor]
        }
        pathIds.reverse()

        val nodes = pathIds.mapNotNull { graph.nodeMap[it] }
        return RouteResult(
            algorithmName = "Dijkstra",
            pathNodes = nodes,
            totalCost = finalCost,
            totalDistanceMeters = distMeters[destinationId] ?: 0.0,
            nodesExplored = explored,
            found = true
        )
    }
}
