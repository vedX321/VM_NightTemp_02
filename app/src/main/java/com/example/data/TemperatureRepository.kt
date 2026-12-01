package com.example.data

import com.example.data.db.ReadingDao
import com.example.data.db.RecordingSession
import com.example.data.db.SessionDao
import com.example.data.db.SessionWithStats
import com.example.data.db.TemperatureReading
import com.example.data.prefs.PreferencesRepository
import com.example.data.prefs.UserPreferences
import com.example.sensor.HardwareCapabilities
import com.example.sensor.ThermalReader
import com.example.sensor.ThermalSnapshot
import kotlinx.coroutines.flow.Flow

class TemperatureRepository(
  private val sessionDao: SessionDao,
  private val readingDao: ReadingDao,
  val preferences: PreferencesRepository,
  private val thermalReader: ThermalReader,
) {

  val preferencesFlow: Flow<UserPreferences> = preferences.preferencesFlow
  val sessionsWithStatsFlow: Flow<List<SessionWithStats>> = sessionDao.observeSessionsWithStats()
  val activeSessionFlow: Flow<RecordingSession?> = sessionDao.observeActiveSession()
  val latestReadingFlow: Flow<TemperatureReading?> = readingDao.observeLatestReading()
  val totalReadingCountFlow: Flow<Int> = readingDao.observeTotalReadingCount()

  fun observeReadingsSince(sinceMs: Long): Flow<List<TemperatureReading>> =
    readingDao.observeReadingsSince(sinceMs)

  fun observeReadingsForSession(sessionId: Long): Flow<List<TemperatureReading>> =
    readingDao.observeReadingsForSession(sessionId)

  fun probeCapabilities(): HardwareCapabilities = thermalReader.probeCapabilities()

  suspend fun readLiveSnapshot(): ThermalSnapshot = thermalReader.readSnapshot()

  suspend fun getReadingsForSessionOnce(sessionId: Long): List<TemperatureReading> =
    readingDao.getReadingsForSessionOnce(sessionId)

  suspend fun getReadingsSinceOnce(sinceMs: Long): List<TemperatureReading> =
    readingDao.getReadingsSinceOnce(sinceMs)

  suspend fun getAllReadingsOnce(): List<TemperatureReading> = readingDao.getAllReadingsOnce()

  suspend fun getLatestReadingOnce(): TemperatureReading? = readingDao.getLatestReadingOnce()

  suspend fun getActiveSessionOnce(): RecordingSession? = sessionDao.getActiveSessionOnce()

  suspend fun getSessionById(id: Long): RecordingSession? = sessionDao.getSessionById(id)

  suspend fun insertSession(session: RecordingSession): Long = sessionDao.insertSession(session)

  suspend fun updateSession(session: RecordingSession) = sessionDao.updateSession(session)

  suspend fun insertReading(reading: TemperatureReading): Long = readingDao.insertReading(reading)

  suspend fun deleteSession(sessionId: Long) = sessionDao.deleteSessionById(sessionId)

  suspend fun clearAllHistory() = sessionDao.deleteAllSessions()
}
