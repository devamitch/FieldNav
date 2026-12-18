package com.example.fieldnav

import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.navigation.AStar
import com.example.fieldnav.navigation.Dijkstra
import com.example.fieldnav.navigation.RouteEdge
import com.example.fieldnav.navigation.RouteGraph
import com.example.fieldnav.navigation.RouteNode
import com.example.fieldnav.navigation.RoutePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingAlgorithmsTest {

    private val field = FieldBoundary(
        id = "f1",
        name = "Bengaluru Plot",
        region = "Bengaluru",
        cropType = "Ragi",
        areaHectares = 4.0,
        outerRing = listOf(
            GeoPoint(13.13928, 77.59885),
            GeoPoint(13.13945, 77.60115),
            GeoPoint(13.14089, 77.60103),
            GeoPoint(13.14072, 77.59873),
            GeoPoint(13.13928, 77.59885)
        )
    )

    @Test
    fun dijkstraAndAStarFindSameOptimalCostAndPath() {
        val graph = RoutePlanner.buildFieldRouteGraph(field)
        val dijkstraRes = Dijkstra.findShortestPath(graph, "gate", "depot")
        val aStarRes = AStar.findShortestPath(graph, "gate", "depot")

        assertTrue(dijkstraRes.found)
        assertTrue(aStarRes.found)
        assertEquals(dijkstraRes.totalCost, aStarRes.totalCost, 1e-4)
        assertEquals(dijkstraRes.pathNodes.map { it.id }, aStarRes.pathNodes.map { it.id })
        assertTrue(
            "A* should explore <= nodes than Dijkstra",
            aStarRes.nodesExplored <= dijkstraRes.nodesExplored
        )
        assertEquals(aStarRes.pathNodes.size, aStarRes.lineStringPoints.size)
    }

    @Test
    fun weightedCostPrefersFirmDetourOverExpensiveShortCut() {
        val nodes = listOf(
            RouteNode("a", "Start", GeoPoint(13.1390, 77.5990)),
            RouteNode("b", "Detour", GeoPoint(13.1398, 77.5990)),
            RouteNode("c", "Goal", GeoPoint(13.1398, 77.6000))
        )
        val edges = listOf(
            RouteEdge("a", "c", distanceMeters = 100.0, costMultiplier = 5.0, surfaceLabel = "Mud"), // weight 500
            RouteEdge("a", "b", distanceMeters = 80.0, costMultiplier = 1.0, surfaceLabel = "Road"), // weight 80
            RouteEdge("b", "c", distanceMeters = 80.0, costMultiplier = 1.0, surfaceLabel = "Road")  // weight 80
        )
        val graph = RouteGraph(nodes, edges)

        val d = Dijkstra.findShortestPath(graph, "a", "c")
        val a = AStar.findShortestPath(graph, "a", "c")

        assertEquals(listOf("a", "b", "c"), d.pathNodes.map { it.id })
        assertEquals(listOf("a", "b", "c"), a.pathNodes.map { it.id })
        assertEquals(160.0, a.totalCost, 1e-6)
    }

    @Test
    fun unreachableDestinationReturnsNotFound() {
        val graph = RouteGraph(
            nodes = listOf(
                RouteNode("a", "A", GeoPoint(13.139, 77.599)),
                RouteNode("b", "B", GeoPoint(13.140, 77.600))
            ),
            edges = emptyList()
        )
        assertFalse(Dijkstra.findShortestPath(graph, "a", "b").found)
        assertFalse(AStar.findShortestPath(graph, "a", "b").found)
    }
}
