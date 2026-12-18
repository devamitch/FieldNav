// Package declaration: places real device GPS & simulator engines inside `location`.
package com.example.fieldnav.location

// Android permissions & system services needed to safely ask the phone for GPS fixes.
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
// Domain models & point-in-polygon check so we know if the tractor is inside the active field.
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.GpsSourceMode
import com.example.fieldnav.domain.models.GpsStatus
import com.example.fieldnav.domain.models.TractorLocationState
import com.example.fieldnav.geo.CoordinateConverter
// Google Play Services FusedLocationProviderClient: combines GPS satellites + cell/Wi-Fi for accurate outdoor positioning.
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
// Kotlin StateFlow pushes each new GPS fix to the ViewModel & MapLibre marker.
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages real foreground device GPS updates via Google Play Services FusedLocationProviderClient.
 *
 * Truthfully preserves real device coordinates even when the device is physically outside
 * the Bengaluru demonstration field (setting isInsideActiveField = false rather than spoofing).
 */
class DeviceLocationManager(context: Context) {

    // Use `applicationContext` so holding this manager never leaks an Activity screen.
    private val appContext = context.applicationContext
    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(appContext)

    private val _state = MutableStateFlow(
        TractorLocationState(
            position = GeoPoint(13.13960, 77.59920),
            sourceMode = GpsSourceMode.DEVICE_GPS,
            status = GpsStatus.DEVICE_SEARCHING,
            isInsideActiveField = false
        )
    )
    val state: StateFlow<TractorLocationState> = _state.asStateFlow()

    private var activeField: FieldBoundary? = null
    private var isTracking = false

    // Android calls this callback each time the phone's GPS chip delivers a fresh coordinate.
    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            handleLocationSample(loc)
        }
    }

    /** Updates which field boundary we test for "inside vs. outside field" status. */
    fun setActiveField(field: FieldBoundary?) {
        activeField = field
        val current = _state.value
        if (field != null && current.status == GpsStatus.DEVICE_LOCKED) {
            _state.value = current.copy(
                isInsideActiveField = CoordinateConverter.isPointInsidePolygon(
                    current.position,
                    field.outerRing
                )
            )
        }
    }

    /** Checks whether the user has already granted foreground fine or coarse location permission. */
    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /** Starts high-accuracy foreground GPS updates (~1 Hz). Never requests background location. */
    @SuppressLint("MissingPermission")
    fun startForegroundUpdates() {
        if (!hasLocationPermission()) {
            _state.value = _state.value.copy(
                sourceMode = GpsSourceMode.DEVICE_GPS,
                status = GpsStatus.PERMISSION_REQUIRED
            )
            return
        }
        if (isTracking) return

        _state.value = _state.value.copy(
            sourceMode = GpsSourceMode.DEVICE_GPS,
            status = GpsStatus.DEVICE_SEARCHING
        )

        // Fetch cached last location immediately so the UI shows a position before the next satellite fix.
        fusedClient.lastLocation
            .addOnSuccessListener { cached ->
                if (cached != null) handleLocationSample(cached)
            }
            .addOnFailureListener {
                if (_state.value.status == GpsStatus.DEVICE_SEARCHING) {
                    _state.value = _state.value.copy(status = GpsStatus.GPS_UNAVAILABLE)
                }
            }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .setWaitForAccurateLocation(false)
            .build()

        runCatching {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
            isTracking = true
        }.onFailure {
            _state.value = _state.value.copy(status = GpsStatus.GPS_UNAVAILABLE)
        }
    }

    /** Stops GPS polling cleanly to save phone battery when switching back to Simulator or closing. */
    fun stopForegroundUpdates() {
        if (isTracking) {
            runCatching { fusedClient.removeLocationUpdates(locationCallback) }
            isTracking = false
        }
    }

    /** Validates one raw Android [Location] sample and converts it to [TractorLocationState]. */
    private fun handleLocationSample(loc: Location) {
        if (!loc.latitude.isFinite() || !loc.longitude.isFinite()) return

        // Check staleness (if a cached fix is older than 60s and coarse > 250m, keep searching).
        val ageMillis = System.currentTimeMillis() - loc.time
        val pos = GeoPoint(latitude = loc.latitude, longitude = loc.longitude)
        val insideField = activeField?.let {
            CoordinateConverter.isPointInsidePolygon(pos, it.outerRing)
        } ?: false

        val accuracy = if (loc.hasAccuracy()) loc.accuracy else 999f
        val speed = if (loc.hasSpeed()) loc.speed.toDouble() else 0.0
        val bearing = if (loc.hasBearing()) loc.bearing.toDouble() else _state.value.bearingDegrees
        val status = if (ageMillis > 60_000L && accuracy > 250f) {
            GpsStatus.DEVICE_SEARCHING
        } else {
            GpsStatus.DEVICE_LOCKED
        }

        _state.value = TractorLocationState(
            position = pos,
            speedMps = speed,
            bearingDegrees = bearing,
            accuracyMeters = accuracy,
            timestampMillis = loc.time.takeIf { it > 0L } ?: System.currentTimeMillis(),
            sourceMode = GpsSourceMode.DEVICE_GPS,
            status = status,
            isInsideActiveField = insideField
        )
    }
}
