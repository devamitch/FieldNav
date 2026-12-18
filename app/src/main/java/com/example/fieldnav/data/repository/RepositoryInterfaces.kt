// Package declaration: defines clean contracts between the ViewModel and storage/cloud backends.
package com.example.fieldnav.data.repository

// Domain models shared across local Room/assets and future cloud API implementations.
import com.example.fieldnav.domain.models.BackendProfile
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.ImplementConfig
import com.example.fieldnav.domain.models.RecordedTrack
import com.example.fieldnav.domain.models.TractorConfig
// Flow emits live updates whenever saved tracks or tractor settings change.
import kotlinx.coroutines.flow.Flow

/**
 * Repository abstractions decouple ViewModels from storage/network details.
 * Today, AssetFieldRepository and Room repositories serve local data offline.
 * Cloud synchronization (`FieldCloudSync.kt`) can plug behind these exact interfaces
 * without rewriting UI screens or ViewModels.
 */
interface FieldRepository {
    suspend fun loadAvailableFields(): FieldLoadResult
}

/** Bundles loaded fields along with any non-fatal warnings from malformed GeoJSON files. */
data class FieldLoadResult(
    val fields: List<FieldBoundary>,
    val warnings: List<String> = emptyList()
)

/** Contract for saving, listing, and deleting tractor GPS trails. */
interface TrackRepository {
    fun observeTracks(): Flow<List<RecordedTrack>>
    suspend fun saveTrack(track: RecordedTrack): Long
    suspend fun deleteTrack(trackId: Long)
}

/** Contract for saving and observing tractor dimensions & implement spacing. */
interface VehicleRepository {
    fun observeVehicleConfig(): Flow<Pair<TractorConfig, ImplementConfig>>
    suspend fun saveVehicleConfig(tractor: TractorConfig, implement: ImplementConfig)
}

/** Holds the active REST / WebSocket backend profile selected by the user in Settings. */
data class BackendConfig(
    val profile: BackendProfile = BackendProfile.EMULATOR_LOCALHOST,
    val customBaseUrl: String = BackendProfile.EMULATOR_LOCALHOST.defaultBaseUrl
) {
    val activeBaseUrl: String
        get() = when (profile) {
            BackendProfile.EMULATOR_LOCALHOST -> BackendProfile.EMULATOR_LOCALHOST.defaultBaseUrl
            BackendProfile.PHYSICAL_LAN -> customBaseUrl.ifBlank { profile.defaultBaseUrl }
            BackendProfile.PRODUCTION_HTTPS -> customBaseUrl.ifBlank { profile.defaultBaseUrl }
        }
}
