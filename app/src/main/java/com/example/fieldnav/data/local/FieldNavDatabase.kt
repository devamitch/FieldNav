// Package declaration: places local SQLite database setup inside `data.local`.
package com.example.fieldnav.data.local

// Android Context lets Room locate the app's private SQLite folder on the phone.
import android.content.Context
// Room annotations & builder turn Kotlin interfaces into real SQLite tables automatically.
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Local SQLite database for offline tractor data (tracks + tractor/implement setup).
 * `@Database` tells Room which table classes exist and the schema version.
 */
@Database(
    entities = [TrackEntity::class, VehicleConfigEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FieldNavDatabase : RoomDatabase() {
    /** Provides SQLite queries for saved tractor drive trails. */
    abstract fun trackDao(): TrackDao
    /** Provides SQLite queries for tractor & implement width settings. */
    abstract fun vehicleDao(): VehicleDao

    companion object {
        // @Volatile ensures every background thread immediately sees the shared database instance.
        @Volatile
        private var INSTANCE: FieldNavDatabase? = null

        /** Returns one shared database connection (creating `fieldnav_mini.db` on first run). */
        fun getInstance(context: Context): FieldNavDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FieldNavDatabase::class.java,
                    "fieldnav_mini.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
