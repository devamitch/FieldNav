package com.example.fieldnav

import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.ImplementConfig
import com.example.fieldnav.geo.CoordinateConverter
import com.example.fieldnav.geo.GuidanceGenerationResult
import com.example.fieldnav.geo.GuidanceGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GuidanceGeneratorTest {

    private val bengaluruField = FieldBoundary(
        id = "test-field",
        name = "Test Rectangular Field",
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
    fun coordinateConversionRoundTripIsSubMillimetreAccurate() {
        val origin = bengaluruField.centroid
        val sample = GeoPoint(13.14050, 77.60040)
        val metric = CoordinateConverter.toMetric(sample, origin)
        val roundTrip = CoordinateConverter.toGeo(metric, origin)

        val errorMeters = CoordinateConverter.distanceMeters(sample, roundTrip)
        assertTrue("Round-trip error should be < 1 mm, was $errorMeters m", errorMeters < 0.001)
    }

    @Test
    fun directionVectorAndHeadingMatchAbBearing() {
        val pointA = GeoPoint(13.13950, 77.59900)
        val pointB = CoordinateConverter.offsetByBearing(pointA, bearingDegrees = 90.0, distanceMeters = 100.0)
        val implement = ImplementConfig(workingWidthMeters = 4.0, overlapMeters = 0.10)

        val result = GuidanceGenerator.generateParallelGuidance(bengaluruField, pointA, pointB, implement)
        assertTrue(result is GuidanceGenerationResult.Success)
        val plan = (result as GuidanceGenerationResult.Success).plan

        assertEquals(90.0, plan.desiredHeadingDegrees, 0.2)
        assertEquals(3.90, plan.effectiveSpacingMeters, 1e-6)
    }

    @Test
    fun perpendicularLineSpacingMatchesImplementEffectiveWidth() {
        val pointA = GeoPoint(13.14000, 77.59900)
        val pointB = GeoPoint(13.14000, 77.60050) // Due East
        val implement = ImplementConfig(workingWidthMeters = 4.0, overlapMeters = 0.10)

        val result = GuidanceGenerator.generateParallelGuidance(bengaluruField, pointA, pointB, implement)
        val plan = (result as GuidanceGenerationResult.Success).plan

        assertTrue("Should generate multiple swaths", plan.lines.size >= 10)
        val sortedByIndex = plan.lines.sortedBy { it.swathIndex }
        val line0 = sortedByIndex.first { it.swathIndex == 0 }
        val line1 = sortedByIndex.first { it.swathIndex == 1 }

        val origin = bengaluruField.centroid
        val m0 = CoordinateConverter.toMetric(line0.start, origin)
        val m1 = CoordinateConverter.toMetric(line1.start, origin)
        val northDiff = abs(m1.northMeters - m0.northMeters)
        assertEquals(3.90, northDiff, 0.05)
    }

    @Test
    fun clippedLinesStayWithinFieldBoundary() {
        val pointA = GeoPoint(13.13940, 77.59900)
        val pointB = GeoPoint(13.13955, 77.60080)
        val implement = ImplementConfig(workingWidthMeters = 6.0, overlapMeters = 0.0)

        val result = GuidanceGenerator.generateParallelGuidance(bengaluruField, pointA, pointB, implement)
        val plan = (result as GuidanceGenerationResult.Success).plan

        val origin = bengaluruField.centroid
        val metricPoly = bengaluruField.outerRing.map { CoordinateConverter.toMetric(it, origin) }
        val minE = metricPoly.minOf { it.eastMeters } - 0.1
        val maxE = metricPoly.maxOf { it.eastMeters } + 0.1
        val minN = metricPoly.minOf { it.northMeters } - 0.1
        val maxN = metricPoly.maxOf { it.northMeters } + 0.1

        plan.lines.forEach { line ->
            val ms = CoordinateConverter.toMetric(line.start, origin)
            val me = CoordinateConverter.toMetric(line.end, origin)
            assertTrue(ms.eastMeters in minE..maxE && ms.northMeters in minN..maxN)
            assertTrue(me.eastMeters in minE..maxE && me.northMeters in minN..maxN)
        }
    }

    @Test
    fun duplicateOrTooCloseAbPointsReturnInvalidInput() {
        val pointA = GeoPoint(13.14000, 77.59950)
        val pointB = GeoPoint(13.14000, 77.59950)
        val implement = ImplementConfig()

        val result = GuidanceGenerator.generateParallelGuidance(bengaluruField, pointA, pointB, implement)
        assertTrue(result is GuidanceGenerationResult.InvalidInput)
    }
}
