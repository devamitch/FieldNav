package com.example.fieldnav

import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.core.utils.Formatters
import com.example.fieldnav.domain.models.CockpitThemeMode
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.ui.navigation.AppRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormattersAndThemeTest {

    @Test
    fun formattersRenderConsistentLocaleSafeTelemetry() {
        val point = GeoPoint(13.14008, 77.59994)
        assertEquals("13.14008° N, 77.59994° E", Formatters.coordinates(point))
        assertEquals("8.6 km/h", Formatters.speedKmh(2.4))
        assertEquals("±1.1 m", Formatters.accuracyMeters(1.1f))
        assertEquals("3.90 m", Formatters.meters(3.9))
        assertEquals("090°", Formatters.headingDegrees(90.0))
        assertEquals("1:05", Formatters.durationMmSs(1000L, 66_000L))
        assertTrue(Formatters.areaHectaresAndAcres(3.60).contains("3.60 ha"))
    }

    @Test
    fun threeCockpitThemesHaveDistinctDisplayNames() {
        val modes = CockpitThemeMode.entries
        assertEquals(3, modes.size)
        assertEquals(3, modes.map { it.displayName }.toSet().size)
    }

    @Test
    fun navigationRoutesCarryTypeSafePayloads() {
        val fieldRoute = AppRoute.FieldDetail("bengaluru-demo-field-01")
        val trackRoute = AppRoute.TrackDetail(42L)
        assertEquals("bengaluru-demo-field-01", fieldRoute.fieldId)
        assertEquals(42L, trackRoute.trackId)
        assertTrue(AppConstants.Ui.MinTouchTarget.value >= 48f)
    }
}
