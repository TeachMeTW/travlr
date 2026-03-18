package com.example.travlr.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationPointDao {

    @Insert
    suspend fun insert(point: LocationPoint)

    @Query("SELECT * FROM location_points WHERE sessionId = :sessionId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLastPointInSession(sessionId: Long): LocationPoint?

    @Query("SELECT * FROM location_points WHERE sessionId IS NULL ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLastUnsortedPoint(): LocationPoint?

    @Query("SELECT COUNT(*) FROM location_points")
    fun getTotalCount(): Flow<Int>

    @Query("SELECT * FROM location_points ORDER BY timestamp DESC LIMIT 1")
    fun getLatestPoint(): Flow<LocationPoint?>

    @Query("SELECT MIN(timestamp) FROM location_points")
    fun getEarliestTimestamp(): Flow<Long?>

    @Query("SELECT * FROM location_points WHERE sessionId = :sessionId ORDER BY timestamp DESC")
    fun getPointsBySession(sessionId: Long): Flow<List<LocationPoint>>

    @Query("SELECT * FROM location_points WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun getPointsBySessionAsc(sessionId: Long): Flow<List<LocationPoint>>

    @Query("SELECT * FROM location_points WHERE sessionId IS NULL ORDER BY timestamp DESC")
    fun getUnsortedPoints(): Flow<List<LocationPoint>>

    @Query("DELETE FROM location_points WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM location_points WHERE sessionId IS NULL")
    suspend fun deleteUnsorted()

    // --- Wrapped & trajectory queries ---

    @Query("SELECT * FROM location_points WHERE sessionId IS NOT NULL ORDER BY timestamp ASC")
    suspend fun getAllSessionPoints(): List<LocationPoint>

    @Query("SELECT MAX(speed) FROM location_points WHERE sessionId IS NOT NULL")
    suspend fun getMaxSpeed(): Float?

    @Query("SELECT timestamp FROM location_points WHERE sessionId IS NOT NULL")
    suspend fun getAllTimestamps(): List<Long>

    @Query("SELECT * FROM location_points WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    suspend fun getPointsBySessionAscOnce(sessionId: Long): List<LocationPoint>
}
