package com.example.fieldnav

import com.example.fieldnav.domain.models.CrossTrackSide
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.GuidanceLine
import com.example.fieldnav.domain.models.GuidancePlan
import com.example.fieldnav.geo.CoordinateConverter
import com.example.fieldnav.geo.CrossTrackCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CrossTrackCalculatorTest {

    private val pointA = GeoPoint(13.14000, 77.59900)
    private val pointB = CoordinateConverter.offsetByBearing(pointA, bearingDegrees = 0.0, distanceMeters = 100.0)
    private val plan = GuidancePlan(
        fieldId = "f1",
        pointA = pointA,
        pointB = pointB,
        desiredHeadingDegrees = 0.0,
        effectiveSpacingMeters = 4.0,
        lines = listOf(
            GuidanceLine(swathIndex = 0, start = pointA, end = pointB, isPrimaryAb = true)
        )
    )

    @Test
    fun tractorToRightOfNorthboundLinePromptsSteerLeft() {
        val tractorRight = CoordinateConverter.offsetByBearing(pointA, bearingDegrees = 90.0, distanceMeters = 1.2)
        val xte = CrossTrackCalculator.calculate(
            tractorPosition = tractorRight,
            tractorBearingDegrees = 0.0,
            tractorSpeedMps = 2.0,
            plan = plan
        )
        assertNotNull(xte)
        assertEquals(CrossTrackSide.STEER_LEFT, xte!!.side)
        assertEquals(1.2, xte.distanceMeters, 0.05)
    }

    @Test
    fun tractorToLeftOfNorthboundLinePromptsSteerRight() {
        val tractorLeft = CoordinateConverter.offsetByBearing(pointA, bearingDegrees = 270.0, distanceMeters = 0.9)
        val xte = CrossTrackCalculator.calculate(
            tractorPosition = tractorLeft,
            tractorBearingDegrees = 0.0,
            tractorSpeedMps = 2.0,
            plan = plan
        )
        assertNotNull(xte)
        assertEquals(CrossTrackSide.STEER_RIGHT, xte!!.side)
        assertEquals(0.9, xte.distanceMeters, 0.05)
    }

    @Test
    fun tractorWithinDeadbandReportsOnLine() {
        val nearLine = CoordinateConverter.offsetByBearing(pointA, bearingDegrees = 90.0, distanceMeters = 0.08)
        val xte = CrossTrackCalculator.calculate(
            tractorPosition = nearLine,
            tractorBearingDegrees = 0.0,
            tractorSpeedMps = 2.0,
            plan = plan
        )
        assertNotNull(xte)
        assertEquals(CrossTrackSide.ON_LINE, xte!!.side)
    }

    @Test
    fun southboundReturnPassFlipsLeftRightCueCorrectly() {
        // Tractor heading South (180 deg) while positioned East of line => line is to tractor's RIGHT
        val eastOfLine = CoordinateConverter.offsetByBearing(pointA, bearingDegrees = 90.0, distanceMeters = 1.0)
        val xte = CrossTrackCalculator.calculate(
            tractorPosition = eastOfLine,
            tractorBearingDegrees = 180.0,
            tractorSpeedMps = 2.0,
            plan = plan
        )
        assertNotNull(xte)
        assertEquals(CrossTrackSide.STEER_RIGHT, xte!!.side)
        assertEquals(180.0, xte.desiredHeadingDegrees, 0.5)
    }
}
