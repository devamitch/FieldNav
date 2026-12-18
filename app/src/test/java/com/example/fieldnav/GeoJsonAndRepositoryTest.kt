package com.example.fieldnav

import com.example.fieldnav.data.repository.AssetFieldRepository
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.TractorLocationState
import com.example.fieldnav.geo.GeoJsonParseResult
import com.example.fieldnav.geo.GeoJsonParser
import com.example.fieldnav.tracking.TrackRecorder
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoJsonAndRepositoryTest {

    private val validBengaluruGeoJson = """
        {
          "type": "FeatureCollection",
          "features": [
            {
              "type": "Feature",
              "id": "bengaluru-demo-field-01",
              "properties": {
                "field_id": "bengaluru-demo-field-01",
                "name": "Yelahanka Research Block",
                "crop": "Ragi"
              },
              "geometry": {
                "type": "Polygon",
                "coordinates": [
                  [
                    [77.59885, 13.13928],
                    [77.60115, 13.13945],
                    [77.60103, 13.14089],
                    [77.59873, 13.14072],
                    [77.59885, 13.13928]
                  ]
                ]
              }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun parsesValidGeoJsonAndRetainsProperties() {
        val result = GeoJsonParser.parseFieldBoundary(validBengaluruGeoJson, "demo-field.geojson")
        assertTrue(result is GeoJsonParseResult.Success)
        val success = result as GeoJsonParseResult.Success
        assertEquals("Yelahanka Research Block", success.field.name)
        assertEquals("Ragi", success.field.properties["crop"])
        assertEquals(5, success.field.outerRing.size)
        // Verify [longitude, latitude] mapped to GeoPoint(latitude, longitude)
        assertEquals(13.13928, success.field.outerRing.first().latitude, 1e-6)
        assertEquals(77.59885, success.field.outerRing.first().longitude, 1e-6)
    }

    @Test
    fun rejectsMalformedOrInvalidGeoJson() {
        assertTrue(GeoJsonParser.parseFieldBoundary("{not json") is GeoJsonParseResult.Error)
        val pointOnly = """{"type":"Feature","geometry":{"type":"Point","coordinates":[77.6,13.1]}}"""
        assertTrue(GeoJsonParser.parseFieldBoundary(pointOnly) is GeoJsonParseResult.Error)
        val outOfRange = """{"type":"Feature","geometry":{"type":"Polygon","coordinates":[[[250.0,13.1],[77.6,13.1],[77.6,13.2],[250.0,13.1]]]}}"""
        assertTrue(GeoJsonParser.parseFieldBoundary(outOfRange) is GeoJsonParseResult.Error)
    }

    @Test
    fun assetFieldRepositoryLoadsValidFieldsAndCapturesWarnings() = runTest {
        val repo = AssetFieldRepository(
            assetListProvider = { listOf("demo-field.geojson", "broken.geojson") },
            assetLoader = { file ->
                if (file == "demo-field.geojson") validBengaluruGeoJson else "{broken"
            }
        )
        val loadResult = repo.loadAvailableFields()
        assertEquals(1, loadResult.fields.size)
        assertEquals(1, loadResult.warnings.size)
        assertEquals("bengaluru-demo-field-01", loadResult.fields.first().id)
    }

    @Test
    fun trackRecorderFiltersSubHalfMeterJitterAndAccumulatesDistance() {
        val recorder = TrackRecorder()
        val p0 = GeoPoint(13.13950, 77.59900)
        recorder.start(TractorLocationState(position = p0))
        assertEquals(1, recorder.pointCount)

        // Move 0.1m -> ignored
        val jitter = GeoPoint(13.1395005, 77.5990005)
        assertFalse(recorder.onLocationUpdate(TractorLocationState(position = jitter)))
        assertEquals(1, recorder.pointCount)

        // Move ~20m -> recorded
        val p1 = GeoPoint(13.13968, 77.59900)
        assertTrue(recorder.onLocationUpdate(TractorLocationState(position = p1)))
        assertEquals(2, recorder.pointCount)
        assertTrue(recorder.distanceMeters > 18.0)
    }
}
