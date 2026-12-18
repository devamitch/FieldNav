// Package declaration: places text & number formatting utilities inside `core.utils`.
package com.example.fieldnav.core.utils

// AppConstants gives the hectares-to-acres conversion factor.
import com.example.fieldnav.core.constants.AppConstants
// GeoPoint holds latitude & longitude degrees.
import com.example.fieldnav.domain.models.GeoPoint
// Java date/number formatting helpers: Locale.US ensures decimal points (`.`) instead of commas (`,`).
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure, locale-safe formatting utilities shared across screens and atomic components.
 * Why: Keeps screens clean by putting `"%.2f m"` and `km/h` conversions in one reusable place.
 */
object Formatters {

    /** Formats GPS degrees cleanly for the cab telemetry badge. */
    fun coordinates(point: GeoPoint): String =
        String.format(Locale.US, "%.5f° N, %.5f° E", point.latitude, point.longitude)

    /** Converts metres per second (GPS unit) into kilometres per hour (driver-friendly speed). */
    fun speedKmh(speedMps: Double): String =
        String.format(Locale.US, "%.1f km/h", speedMps * 3.6)

    /** Shows GPS receiver accuracy radius (smaller is better, e.g. ±1.1 m). */
    fun accuracyMeters(accuracy: Float): String =
        String.format(Locale.US, "±%.1f m", accuracy)

    /** Formats any distance in metres with configurable decimal precision. */
    fun meters(value: Double, decimals: Int = 2): String =
        String.format(Locale.US, "%.${decimals}f m", value)

    /** Pads compass bearing to 3 digits (e.g. `085°`). */
    fun headingDegrees(degrees: Double): String =
        String.format(Locale.US, "%03.0f°", degrees)

    /** Displays field area in both metric hectares and imperial acres. */
    fun areaHectaresAndAcres(hectares: Double): String =
        String.format(
            Locale.US,
            "%.2f ha • %.2f ac",
            hectares,
            hectares * AppConstants.Geo.HECTARES_TO_ACRES
        )

    /** Turns two epoch timestamps into a `M:SS` drive duration label. */
    fun durationMmSs(startMillis: Long, endMillis: Long): String {
        val totalSec = ((endMillis - startMillis) / 1000L).coerceAtLeast(1L)
        return String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
    }

    /** Formats a timestamp as a short readable date/time (e.g. `18 Dec, 09:42`). */
    fun shortDateTime(timestampMillis: Long): String {
        val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
        return fmt.format(Date(timestampMillis))
    }
}
