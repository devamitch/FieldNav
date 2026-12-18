// Package declaration: concrete offline storage implementations (Room SQLite + Jetpack DataStore).
package com.example.fieldnav.data.repository

// Android Context is needed by Jetpack DataStore to create its preferences file safely.
import android.content.Context
// Jetpack DataStore saves lightweight key/value user preferences asynchronously (replaces SharedPreferences).
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
// Room DAOs and Entities map between SQLite database rows and clean domain models.
import com.example.fieldnav.data.local.TrackDao
import com.example.fieldnav.data.local.TrackEntity
import com.example.fieldnav.data.local.VehicleConfigEntity
import com.example.fieldnav.data.local.VehicleDao
import com.example.fieldnav.domain.models.BackendProfile
import com.example.fieldnav.domain.models.CockpitThemeMode
import com.example.fieldnav.domain.models.ImplementConfig
import com.example.fieldnav.domain.models.MapStyleMode
import com.example.fieldnav.domain.models.RecordedTrack
import com.example.fieldnav.domain.models.TractorConfig
import com.example.fieldnav.geo.GeoJsonParser
// Kotlin Flow streams live updates whenever stored tracks or settings change.
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Translates SQLite [TrackEntity] database rows into clean [RecordedTrack] objects
 * and serializes recorded paths to GeoJSON LineStrings when saving.
 */
class RoomTrackRepository(
    private val trackDao: TrackDao
) : TrackRepository {

    override fun observeTracks(): Flow<List<RecordedTrack>> =
        trackDao.observeAllTracks().map { entities ->
            entities.map { entity ->
                RecordedTrack(
                    id = entity.id,
                    name = entity.name,
                    fieldId = entity.fieldId,
                    fieldName = entity.fieldName,
                    startedAtMillis = entity.startedAtMillis,
                    endedAtMillis = entity.endedAtMillis,
                    distanceMeters = entity.distanceMeters,
                    points = GeoJsonParser.parseLineStringPoints(entity.geoJsonLineString)
                )
            }
        }

    override suspend fun saveTrack(track: RecordedTrack): Long {
        val geoJson = GeoJsonParser.lineStringToGeoJsonString(track.points, track.name)
        val entity = TrackEntity(
            name = track.name,
            fieldId = track.fieldId,
            fieldName = track.fieldName,
            startedAtMillis = track.startedAtMillis,
            endedAtMillis = track.endedAtMillis,
            distanceMeters = track.distanceMeters,
            pointCount = track.points.size,
            geoJsonLineString = geoJson
        )
        return trackDao.insertTrack(entity)
    }

    override suspend fun deleteTrack(trackId: Long) {
        trackDao.deleteTrack(trackId)
    }
}

/**
 * Reads and saves the active Tractor dimensions and Implement working width / overlap
 * in Room SQLite so the farmer doesn't have to re-enter machine widths on restart.
 */
class RoomVehicleRepository(
    private val vehicleDao: VehicleDao
) : VehicleRepository {

    override fun observeVehicleConfig(): Flow<Pair<TractorConfig, ImplementConfig>> =
        vehicleDao.observeConfig().map { entity ->
            if (entity == null) {
                TractorConfig() to ImplementConfig()
            } else {
                TractorConfig(
                    name = entity.tractorName,
                    widthMeters = entity.tractorWidthMeters,
                    lengthMeters = entity.tractorLengthMeters,
                    minTurningRadiusMeters = entity.turningRadiusMeters
                ) to ImplementConfig(
                    name = entity.implementName,
                    workingWidthMeters = entity.implementWidthMeters,
                    overlapMeters = entity.overlapMeters,
                    offsetMeters = entity.offsetMeters
                )
            }
        }

    override suspend fun saveVehicleConfig(tractor: TractorConfig, implement: ImplementConfig) {
        vehicleDao.upsertConfig(
            VehicleConfigEntity(
                id = 1, // Fixed primary key 1 enforces a single active machine profile row.
                tractorName = tractor.name,
                tractorWidthMeters = tractor.widthMeters,
                tractorLengthMeters = tractor.lengthMeters,
                turningRadiusMeters = tractor.minTurningRadiusMeters,
                implementName = implement.name,
                implementWidthMeters = implement.workingWidthMeters,
                overlapMeters = implement.overlapMeters,
                offsetMeters = implement.offsetMeters
            )
        )
    }
}

// Kotlin extension property: creates a single thread-safe Preferences DataStore file on disk.
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "fieldnav_settings")

/** Bundle of persisted user preferences (theme, online/offline map mode, tile URL, sync endpoint). */
data class AppSettings(
    val themeMode: CockpitThemeMode = CockpitThemeMode.IOS_DAYLIGHT,
    val mapStyleMode: MapStyleMode = MapStyleMode.OSM_ONLINE,
    val osmTileUrlTemplate: String = "https://tile.openstreetmap.org/{z}/{x}/{y}.png",
    val backendConfig: BackendConfig = BackendConfig()
)

/**
 * Reads and writes [AppSettings] using Jetpack DataStore so user choices survive app restarts
 * without blocking the UI thread.
 */
class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("cockpit_theme_mode")
        val MAP_STYLE = stringPreferencesKey("map_style_mode")
        val TILE_URL = stringPreferencesKey("osm_tile_url")
        val BACKEND_PROFILE = stringPreferencesKey("backend_profile")
        val BACKEND_CUSTOM_URL = stringPreferencesKey("backend_custom_url")
    }

    /** Reactive Flow emitting an [AppSettings] snapshot whenever any preference changes. */
    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val theme = runCatching {
            CockpitThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: CockpitThemeMode.IOS_DAYLIGHT.name)
        }.getOrDefault(CockpitThemeMode.IOS_DAYLIGHT)
        val style = runCatching {
            MapStyleMode.valueOf(prefs[Keys.MAP_STYLE] ?: MapStyleMode.OSM_ONLINE.name)
        }.getOrDefault(MapStyleMode.OSM_ONLINE)
        val tileUrl = prefs[Keys.TILE_URL] ?: "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        val profile = runCatching {
            BackendProfile.valueOf(prefs[Keys.BACKEND_PROFILE] ?: BackendProfile.EMULATOR_LOCALHOST.name)
        }.getOrDefault(BackendProfile.EMULATOR_LOCALHOST)
        val customUrl = prefs[Keys.BACKEND_CUSTOM_URL] ?: profile.defaultBaseUrl
        AppSettings(
            themeMode = theme,
            mapStyleMode = style,
            osmTileUrlTemplate = tileUrl,
            backendConfig = BackendConfig(profile = profile, customBaseUrl = customUrl)
        )
    }

    suspend fun updateThemeMode(mode: CockpitThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateMapStyleMode(mode: MapStyleMode) {
        context.settingsDataStore.edit { it[Keys.MAP_STYLE] = mode.name }
    }

    suspend fun updateTileUrl(url: String) {
        context.settingsDataStore.edit { it[Keys.TILE_URL] = url.trim() }
    }

    suspend fun updateBackendConfig(profile: BackendProfile, customUrl: String) {
        context.settingsDataStore.edit {
            it[Keys.BACKEND_PROFILE] = profile.name
            it[Keys.BACKEND_CUSTOM_URL] = customUrl.trim()
        }
    }
}
