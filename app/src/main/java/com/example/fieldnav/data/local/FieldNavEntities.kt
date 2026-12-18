// Package declaration: keeps SQLite table definitions and query interfaces in `data.local`.
package com.example.fieldnav.data.local

// Room annotations map Kotlin data classes to SQLite tables and generate SQL boilerplate at compile time.
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
// Kotlin Flow automatically pushes fresh query results to the UI whenever rows are added or deleted.
import kotlinx.coroutines.flow.Flow

/**
 * SQLite table (`recorded_tracks`) storing each saved tractor drive path + GeoJSON LineString text.
 */
@Entity(tableName = "recorded_tracks")
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val fieldId: String,
    val fieldName: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val distanceMeters: Double,
    val pointCount: Int,
    val geoJsonLineString: String
)

/**
 * Single-row SQLite table (`vehicle_configs`) remembering the farmer's tractor and implement setup.
 */
@Entity(tableName = "vehicle_configs")
data class VehicleConfigEntity(
    @PrimaryKey val id: Int = 1,
    val tractorName: String,
    val tractorWidthMeters: Double,
    val tractorLengthMeters: Double,
    val turningRadiusMeters: Double,
    val implementName: String,
    val implementWidthMeters: Double,
    val overlapMeters: Double,
    val offsetMeters: Double
)

/** Data Access Object (DAO) for reading, inserting, and deleting saved tracks. */
@Dao
interface TrackDao {
    @Query("SELECT * FROM recorded_tracks ORDER BY endedAtMillis DESC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    // `suspend` runs database disk writes off the UI thread so scrolling never stutters.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: TrackEntity): Long

    @Query("DELETE FROM recorded_tracks WHERE id = :trackId")
    suspend fun deleteTrack(trackId: Long)
}

/** Data Access Object (DAO) for reading and updating tractor/implement settings. */
@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicle_configs WHERE id = 1")
    fun observeConfig(): Flow<VehicleConfigEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: VehicleConfigEntity)
}
