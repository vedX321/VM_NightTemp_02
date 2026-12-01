package com.example.background

import android.content.Context
import com.example.data.TemperatureRepository
import com.example.data.db.RecordingSession
import com.example.data.db.TemperatureReading
import com.example.widget.NightThermWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SessionCoordinator(
  private val context: Context,
  private val repository: TemperatureRepository,
  private val alarmScheduler: AlarmScheduler,
) {
  private val mutex = Mutex()

  private val _nextSampleAtMs = MutableStateFlow<Long?>(null)
  val nextSampleAtMs: StateFlow<Long?> = _nextSampleAtMs.asStateFlow()

  suspend fun startOvernightSession(customTitle: String? = null): RecordingSession =
    mutex.withLock {
      val prefs = repository.preferences.getOnce()
      val existing = repository.getActiveSessionOnce()
      val now = System.currentTimeMillis()
      if (existing != null) {
        repository.updateSession(existing.copy(isActive = false, endedAtMs = now))
      }

      val snapshot = repository.readLiveSnapshot()
      val label =
        customTitle?.takeIf { it.isNotBlank() }
          ?: SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()).format(Date(now))

      val session =
        RecordingSession(
          title = label,
          startedAtMs = now,
          endedAtMs = null,
          intervalMinutes = prefs.intervalMinutes,
          sensorSource = snapshot.source.code,
          calibrationOffsetC = prefs.calibrationOffsetC,
          isActive = true,
        )
      val sessionId = repository.insertSession(session)
      val savedSession = session.copy(id = sessionId)

      repository.insertReading(
        TemperatureReading(
          sessionId = sessionId,
          timestampMs = snapshot.timestampMs,
          rawTempC = snapshot.rawTempC,
          calibratedTempC = snapshot.rawTempC + prefs.calibrationOffsetC,
          source = snapshot.source.code,
          isCharging = snapshot.isCharging,
          batteryPercent = snapshot.batteryPercent,
          thermalStatus = snapshot.thermalLevel.label,
        )
      )

      _nextSampleAtMs.value =
        alarmScheduler.scheduleNextSample(
          intervalMinutes = prefs.intervalMinutes,
          preferExact = prefs.useExactAlarmsIfPermitted,
        )
      NightThermWidgetUpdater.refreshAll(context)
      savedSession
    }

  suspend fun stopActiveSession() =
    mutex.withLock {
      val active = repository.getActiveSessionOnce()
      if (active != null) {
        repository.updateSession(active.copy(isActive = false, endedAtMs = System.currentTimeMillis()))
      }
      alarmScheduler.cancelScheduledSample()
      _nextSampleAtMs.value = null
      NightThermWidgetUpdater.refreshAll(context)
    }

  suspend fun toggleActiveSession(): Boolean {
    val active = repository.getActiveSessionOnce()
    return if (active != null) {
      stopActiveSession()
      false
    } else {
      startOvernightSession()
      true
    }
  }

  suspend fun captureManualSample(): TemperatureReading =
    mutex.withLock {
      val prefs = repository.preferences.getOnce()
      val snapshot = repository.readLiveSnapshot()
      val active = repository.getActiveSessionOnce()

      val sessionId =
        if (active != null) {
          active.id
        } else {
          val manualSession =
            RecordingSession(
              title = "Manual Snapshots • ${SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(snapshot.timestampMs))}",
              startedAtMs = snapshot.timestampMs,
              endedAtMs = snapshot.timestampMs,
              intervalMinutes = prefs.intervalMinutes,
              sensorSource = snapshot.source.code,
              calibrationOffsetC = prefs.calibrationOffsetC,
              isActive = false,
            )
          repository.insertSession(manualSession)
        }

      val reading =
        TemperatureReading(
          sessionId = sessionId,
          timestampMs = snapshot.timestampMs,
          rawTempC = snapshot.rawTempC,
          calibratedTempC = snapshot.rawTempC + prefs.calibrationOffsetC,
          source = snapshot.source.code,
          isCharging = snapshot.isCharging,
          batteryPercent = snapshot.batteryPercent,
          thermalStatus = snapshot.thermalLevel.label,
        )
      val id = repository.insertReading(reading)
      NightThermWidgetUpdater.refreshAll(context)
      reading.copy(id = id)
    }

  suspend fun captureScheduledAlarmSample() =
    mutex.withLock {
      val active = repository.getActiveSessionOnce()
      if (active == null) {
        alarmScheduler.cancelScheduledSample()
        _nextSampleAtMs.value = null
        NightThermWidgetUpdater.refreshAll(context)
        return@withLock
      }

      val prefs = repository.preferences.getOnce()
      val snapshot = repository.readLiveSnapshot()
      repository.insertReading(
        TemperatureReading(
          sessionId = active.id,
          timestampMs = snapshot.timestampMs,
          rawTempC = snapshot.rawTempC,
          calibratedTempC = snapshot.rawTempC + prefs.calibrationOffsetC,
          source = snapshot.source.code,
          isCharging = snapshot.isCharging,
          batteryPercent = snapshot.batteryPercent,
          thermalStatus = snapshot.thermalLevel.label,
        )
      )

      _nextSampleAtMs.value =
        alarmScheduler.scheduleNextSample(
          intervalMinutes = prefs.intervalMinutes,
          preferExact = prefs.useExactAlarmsIfPermitted,
        )
      NightThermWidgetUpdater.refreshAll(context)
    }

  suspend fun updateIntervalMinutes(newMinutes: Int) =
    mutex.withLock {
      val clamped = newMinutes.coerceIn(1, 60)
      repository.preferences.setIntervalMinutes(clamped)
      val active = repository.getActiveSessionOnce()
      if (active != null) {
        repository.updateSession(active.copy(intervalMinutes = clamped))
        val prefs = repository.preferences.getOnce()
        _nextSampleAtMs.value =
          alarmScheduler.scheduleNextSample(
            intervalMinutes = clamped,
            preferExact = prefs.useExactAlarmsIfPermitted,
          )
      }
      NightThermWidgetUpdater.refreshAll(context)
    }

  suspend fun restoreAlarmIfSessionActive() =
    mutex.withLock {
      val active = repository.getActiveSessionOnce()
      if (active != null) {
        val prefs = repository.preferences.getOnce()
        _nextSampleAtMs.value =
          alarmScheduler.scheduleNextSample(
            intervalMinutes = prefs.intervalMinutes,
            preferExact = prefs.useExactAlarmsIfPermitted,
          )
      } else {
        alarmScheduler.cancelScheduledSample()
        _nextSampleAtMs.value = null
      }
    }
}
