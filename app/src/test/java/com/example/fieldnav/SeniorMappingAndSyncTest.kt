// Package declaration: keeps automated JVM unit tests alongside the rest of the FieldNav test suite.
package com.example.fieldnav

// Domain & module imports being verified by this test class.
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.ImplementConfig
import com.example.fieldnav.domain.models.RecordedTrack
import com.example.fieldnav.domain.models.TractorConfig
import com.example.fieldnav.geo.GeoBoundingBox
import com.example.fieldnav.geo.GuidanceGenerationResult
import com.example.fieldnav.geo.GuidanceGenerator
import com.example.fieldnav.geo.SpatialFieldIndex
import com.example.fieldnav.geo.WaypointFramework
import com.example.fieldnav.geo.WaypointRole
import com.example.fieldnav.isobus.IsobusParseResult
import com.example.fieldnav.isobus.IsobusTaskXmlCodec
import com.example.fieldnav.sync.TelemetryWebSocketClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM unit tests covering big-farm spatial indexing, Boustrophedon waypoint generation,
 * ISOBUS-GEO ISO 11783-10 TASKDATA.XML export/import, and WebSocket/REST cloud sync payloads.
 */
class SeniorMappingAndSyncTest {

    private val largeEstate = FieldBoundary(
        id = "bengaluru-big-estate-03",
        name = "Rajanukunte Commercial Estate",
        region = "Bengaluru Rural",
        cropType = "Maize",
        areaHectares = 24.0,
        outerRing = listOf(
            GeoPoint(13.15000, 77.59000),
            GeoPoint(13.15015, 77.59320),
            GeoPoint(13.15080, 77.59510),
            GeoPoint(13.15280, 77.59525),
            GeoPoint(13.15440, 77.59440),
            GeoPoint(13.15460, 77.59180),
            GeoPoint(13.15390, 77.58980),
            GeoPoint(13.15160, 77.58955),
            GeoPoint(13.15000, 77.59000)
        ),
        properties = mapOf("isobus_partfield_id" to "PFD-301")
    )

    private val distantField = FieldBoundary(
        id = "distant-plot",
        name = "Distant Northern Plot",
        region = "Hyderabad",
        cropType = "Cotton",
        areaHectares = 10.0,
        outerRing = listOf(
            GeoPoint(17.3800, 78.4800),
            GeoPoint(17.3800, 78.4850),
            GeoPoint(17.3850, 78.4850),
            GeoPoint(17.3850, 78.4800),
            GeoPoint(17.3800, 78.4800)
        )
    )

    @Test
    fun spatialIndexFiltersViewportAndSimplifiesLargeRing() {
        val bengaluruViewport = GeoBoundingBox(
            minLatitude = 13.148,
            maxLatitude = 13.156,
            minLongitude = 77.588,
            maxLongitude = 77.597
        )
        val visible = SpatialFieldIndex.filterFieldsInViewport(
            fields = listOf(largeEstate, distantField),
            viewport = bengaluruViewport
        )
        assertEquals(listOf("bengaluru-big-estate-03"), visible.map { it.id })

        // Create a dense 40-point collinear-jittered edge and verify Douglas-Peucker simplifies it cleanly
        val denseRing = buildList {
            for (i in 0..19) {
                add(GeoPoint(13.1500 + i * 0.0001, 77.5900 + (if (i % 2 == 0) 0.0 else 0.000001)))
            }
            add(GeoPoint(13.1520, 77.5930))
            add(GeoPoint(13.1500, 77.5930))
            add(GeoPoint(13.1500, 77.5900))
        }
        val simplified = SpatialFieldIndex.simplifyRing(denseRing, toleranceMeters = 1.0)
        assertTrue("Expected Douglas-Peucker to compress nearly collinear points", simplified.size < denseRing.size)
        assertEquals("Simplified ring must stay closed", simplified.first(), simplified.last())

        val multiGeoJson = com.example.fieldnav.geo.GeoJsonParser.fieldsToGeoJsonFeatureCollection(
            listOf(largeEstate, distantField)
        )
        assertTrue(multiGeoJson.contains(largeEstate.name))
        assertTrue(multiGeoJson.contains(distantField.name))
    }

    @Test
    fun waypointFrameworkBuildsBoustrophedonPassesAndHeadlandTurns() {
        val implement = ImplementConfig(workingWidthMeters = 6.0, overlapMeters = 0.2)
        val tractor = TractorConfig(minTurningRadiusMeters = 4.5)
        val planRes = GuidanceGenerator.generateParallelGuidance(
            field = largeEstate,
            pointA = largeEstate.outerRing[0],
            pointB = largeEstate.outerRing[1],
            implement = implement
        )
        assertTrue(planRes is GuidanceGenerationResult.Success)
        val plan = (planRes as GuidanceGenerationResult.Success).plan

        val mission = WaypointFramework.generateMissionWaypoints(plan, tractor, maxPasses = 6, turnArcSteps = 4)
        assertEquals(6, mission.passCount)
        assertTrue(mission.totalWorkMeters > 100.0)
        assertTrue(mission.totalHeadlandTurnMeters > 10.0)

        val entries = mission.waypoints.count { it.role == WaypointRole.PASS_ENTRY }
        val exits = mission.waypoints.count { it.role == WaypointRole.PASS_EXIT }
        val turns = mission.waypoints.count { it.role == WaypointRole.HEADLAND_TURN }
        assertEquals(6, entries)
        assertEquals(6, exits)
        assertEquals((6 - 1) * 4, turns)
    }

    @Test
    fun isobusTaskXmlRoundTripPreservesFieldBoundaryAndGuidanceLine() {
        val implement = ImplementConfig(workingWidthMeters = 4.5, overlapMeters = 0.15)
        val plan = (GuidanceGenerator.generateParallelGuidance(
            field = largeEstate,
            pointA = largeEstate.outerRing[0],
            pointB = largeEstate.outerRing[1],
            implement = implement
        ) as GuidanceGenerationResult.Success).plan

        val xml = IsobusTaskXmlCodec.exportTaskDataXml(largeEstate, plan, implement)
        assertTrue(xml.contains("<ISO11783_TaskData"))
        assertTrue(xml.contains("PFD-301"))

        val parsed = IsobusTaskXmlCodec.parseTaskDataXml(xml)
        assertTrue(parsed is IsobusParseResult.Success)
        val ok = parsed as IsobusParseResult.Success
        assertEquals(largeEstate.name, ok.field.name)
        assertEquals(largeEstate.areaHectares, ok.field.areaHectares, 0.05)
        assertEquals(largeEstate.outerRing.size, ok.field.outerRing.size)
        assertNotNull(ok.pointA)
        assertNotNull(ok.pointB)
        assertEquals(implement.effectiveSpacingMeters, ok.swathWidthMeters ?: 0.0, 0.01)

        // Malformed XML must fail safely with Error
        val bad = IsobusTaskXmlCodec.parseTaskDataXml("<Broken><NoPfd/></Broken>")
        assertTrue(bad is IsobusParseResult.Error)
        assertFalse((bad as IsobusParseResult.Error).reason.isBlank())
    }

    @Test
    fun webSocketUrlConversionAndTrackSyncPayloadAreValid() {
        val client = TelemetryWebSocketClient()
        assertEquals("ws://10.0.2.2:8000/ws/telemetry", client.buildWebSocketUrl("http://10.0.2.2:8000/"))
        assertEquals("wss://api.fieldnav.farm/ws/telemetry", client.buildWebSocketUrl("https://api.fieldnav.farm"))

        val track = RecordedTrack(
            id = 42L,
            name = "Morning Spray Pass",
            fieldId = largeEstate.id,
            fieldName = largeEstate.name,
            startedAtMillis = 1000L,
            endedAtMillis = 2000L,
            distanceMeters = 310.5,
            points = listOf(largeEstate.outerRing[0], largeEstate.outerRing[1])
        )
        val payload = client.buildTrackSyncPayload(track)
        assertEquals("Morning Spray Pass", payload.trackName)
        assertEquals(largeEstate.id, payload.fieldId)
        assertTrue(payload.geoJsonFeature.contains("\"LineString\""))
    }
}
