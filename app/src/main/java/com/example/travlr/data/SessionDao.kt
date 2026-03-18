package com.example.travlr.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {

    @Insert
    suspend fun insert(session: Session): Long

    @Query("UPDATE sessions SET endTimestamp = :endTime WHERE id = :id")
    suspend fun endSession(id: Long, endTime: Long)

    @Query("UPDATE sessions SET name = :name WHERE id = :id")
    suspend fun updateName(id: Long, name: String?)

    @Query("SELECT * FROM sessions ORDER BY startTimestamp DESC")
    fun getAllSessions(): Flow<List<Session>>

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM sessions")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM location_points WHERE sessionId = :sessionId")
    fun getPointCount(sessionId: Long): Flow<Int>

    // --- Wrapped queries ---

    @Query("SELECT * FROM sessions ORDER BY startTimestamp DESC")
    suspend fun getAllSessionsOnce(): List<Session>

    @Query("SELECT COUNT(*) FROM sessions")
    suspend fun getSessionCount(): Int

    @Query("SELECT SUM(endTimestamp - startTimestamp) FROM sessions WHERE endTimestamp IS NOT NULL")
    suspend fun getTotalTrackedTimeMs(): Long?
}
