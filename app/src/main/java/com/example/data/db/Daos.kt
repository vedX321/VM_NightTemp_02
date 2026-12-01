package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
  @Query(
    """
    SELECT s.*,
           COUNT(r.id) AS sampleCount,
           MIN(r.calibratedTempC) AS minTempC,
           MAX(r.calibratedTempC) AS maxTempC,
           AVG(r.calibratedTempC) AS avgTempC,
           COALESCE(SUM(CASE WHEN r.isCharging = 1 THEN 1 ELSE 0 END), 0) AS chargingSamples
    FROM recording_sessions s
    LEFT JOIN temperature_readings r ON s.id = r.sessionId
    GROUP BY s.id
    ORDER BY s.startedAtMs DESC
    """
  )
  fun observeSessionsWithStats(): Flow<List<SessionWithStats>>

  @Query("SELECT * FROM recording_sessions WHERE isActive = 1 ORDER BY startedAtMs DESC LIMIT 1")
  fun observeActiveSession(): Flow<RecordingSession?>

  @Query("SELECT * FROM recording_sessions WHERE isActive = 1 ORDER BY startedAtMs DESC LIMIT 1")
  suspend fun getActiveSessionOnce(): RecordingSession?

  @Query("SELECT * FROM recording_sessions WHERE id = :id")
  suspend fun getSessionById(id: Long): RecordingSession?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSession(session: RecordingSession): Long

  @Update
  suspend fun updateSession(session: RecordingSession)

  @Query("DELETE FROM recording_sessions WHERE id = :sessionId")
  suspend fun deleteSessionById(sessionId: Long)

  @Query("DELETE FROM recording_sessions")
  suspend fun deleteAllSessions()
}

@Dao
interface ReadingDao {
  @Query("SELECT * FROM temperature_readings WHERE timestampMs >= :sinceMs ORDER BY timestampMs ASC")
  fun observeReadingsSince(sinceMs: Long): Flow<List<TemperatureReading>>

  @Query("SELECT * FROM temperature_readings WHERE timestampMs >= :sinceMs ORDER BY timestampMs ASC")
  suspend fun getReadingsSinceOnce(sinceMs: Long): List<TemperatureReading>

  @Query("SELECT * FROM temperature_readings WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
  fun observeReadingsForSession(sessionId: Long): Flow<List<TemperatureReading>>

  @Query("SELECT * FROM temperature_readings WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
  suspend fun getReadingsForSessionOnce(sessionId: Long): List<TemperatureReading>

  @Query("SELECT * FROM temperature_readings ORDER BY timestampMs ASC")
  suspend fun getAllReadingsOnce(): List<TemperatureReading>

  @Query("SELECT * FROM temperature_readings ORDER BY timestampMs DESC LIMIT 1")
  fun observeLatestReading(): Flow<TemperatureReading?>

  @Query("SELECT * FROM temperature_readings ORDER BY timestampMs DESC LIMIT 1")
  suspend fun getLatestReadingOnce(): TemperatureReading?

  @Query("SELECT COUNT(*) FROM temperature_readings")
  fun observeTotalReadingCount(): Flow<Int>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertReading(reading: TemperatureReading): Long
}
