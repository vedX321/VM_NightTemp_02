package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.NightThermApplication
import com.example.data.db.RecordingSession
import com.example.data.db.SessionWithStats
import com.example.data.db.TemperatureReading
import com.example.data.prefs.UserPreferences
import com.example.export.CsvExporter
import com.example.sensor.HardwareCapabilities
import com.example.sensor.ThermalSnapshot
import com.example.widget.NightThermWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SessionDetailState(
  val session: RecordingSession,
  val readings: List<TemperatureReading>,
)

sealed interface UiEvent {
  data class ShowMessage(val message: String) : UiEvent
  data class LaunchShareIntent(val uri: Uri, val fileName: String) : UiEvent
  data class LaunchCreateCsvDocument(val suggestedFileName: String) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class NightThermViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as NightThermApplication
  private val repository = app.repository
  private val coordinator = app.coordinator
  private val alarmScheduler = app.alarmScheduler

  val capabilities: HardwareCapabilities = repository.probeCapabilities()

  val preferences: StateFlow<UserPreferences> =
    repository.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = UserPreferences(),
    )

  val activeSession: StateFlow<RecordingSession?> =
    repository.activeSessionFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = null,
    )

  val nextSampleAtMs: StateFlow<Long?> = coordinator.nextSampleAtMs

  private val _liveSnapshot = MutableStateFlow<ThermalSnapshot?>(null)
  val liveSnapshot: StateFlow<ThermalSnapshot?> = _liveSnapshot.asStateFlow()

  private val _canScheduleExactAlarms = MutableStateFlow(alarmScheduler.canUseExactAlarms())
  val canScheduleExactAlarms: StateFlow<Boolean> = _canScheduleExactAlarms.asStateFlow()

  private val chartClockTick = MutableStateFlow(System.currentTimeMillis())

  val windowReadings: StateFlow<List<TemperatureReading>> =
    combine(preferences, chartClockTick) { prefs, nowMs ->
      val hours = prefs.chartWindowHours.coerceAtLeast(7)
      nowMs - hours * 3_600_000L
    }
      .flatMapLatest { sinceMs -> repository.observeReadingsSince(sinceMs) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
      )

  val sessionsWithStats: StateFlow<List<SessionWithStats>> =
    repository.sessionsWithStatsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val totalReadingCount: StateFlow<Int> =
    repository.totalReadingCountFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = 0,
    )

  val estimatedStorageKb: StateFlow<Double> =
    totalReadingCount
      .map { count ->
        val dbFile = app.getDatabasePath("nighttherm.db")
        if (dbFile.exists() && dbFile.length() > 0) {
          dbFile.length() / 1024.0
        } else {
          (count * 96) / 1024.0
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0.0,
      )

  private val _inspectedSessionId = MutableStateFlow<Long?>(null)
  val inspectedSessionDetail: StateFlow<SessionDetailState?> =
    _inspectedSessionId
      .flatMapLatest { sessionId ->
        if (sessionId == null) {
          kotlinx.coroutines.flow.flowOf(null)
        } else {
          repository.observeReadingsForSession(sessionId).map { readings ->
            val session = repository.getSessionById(sessionId)
            if (session != null) SessionDetailState(session, readings) else null
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
      )

  private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
  val events = _events.asSharedFlow()

  private var pendingExportReadings: List<TemperatureReading> = emptyList()

  init {
    refreshLiveSnapshot()
    viewModelScope.launch {
      coordinator.restoreAlarmIfSessionActive()
    }
    // Lightweight foreground-only refresh every 15s while UI is active.
    viewModelScope.launch {
      while (isActive) {
        delay(15_000L)
        _liveSnapshot.value = repository.readLiveSnapshot()
        chartClockTick.value = System.currentTimeMillis()
      }
    }
  }

  fun refreshLiveSnapshot() {
    viewModelScope.launch {
      _liveSnapshot.value = repository.readLiveSnapshot()
      chartClockTick.value = System.currentTimeMillis()
      _canScheduleExactAlarms.value = alarmScheduler.canUseExactAlarms()
    }
  }

  fun refreshExactAlarmPermissionState() {
    _canScheduleExactAlarms.value = alarmScheduler.canUseExactAlarms()
  }

  fun showMessage(message: String) {
    _events.tryEmit(UiEvent.ShowMessage(message))
  }

  fun toggleDarkMode() {
    viewModelScope.launch {
      val next = !preferences.value.isDarkMode
      repository.preferences.setDarkMode(next)
      NightThermWidgetUpdater.refreshAll(app)
    }
  }

  fun setUseFahrenheit(enabled: Boolean) {
    viewModelScope.launch {
      repository.preferences.setUseFahrenheit(enabled)
      NightThermWidgetUpdater.refreshAll(app)
    }
  }

  fun setIntervalMinutes(minutes: Int) {
    viewModelScope.launch {
      coordinator.updateIntervalMinutes(minutes)
    }
  }

  fun setChartWindowHours(hours: Int) {
    viewModelScope.launch {
      repository.preferences.setChartWindowHours(hours.coerceAtLeast(7))
      chartClockTick.value = System.currentTimeMillis()
    }
  }

  fun setChartFitAll(fitAll: Boolean) {
    viewModelScope.launch {
      repository.preferences.setChartFitAll(fitAll)
      NightThermWidgetUpdater.refreshAll(app)
    }
  }

  fun setCalibrationOffsetC(offsetC: Float) {
    viewModelScope.launch {
      repository.preferences.setCalibrationOffsetC(offsetC)
      NightThermWidgetUpdater.refreshAll(app)
    }
  }

  fun setUseExactAlarms(enabled: Boolean) {
    viewModelScope.launch {
      repository.preferences.setUseExactAlarms(enabled)
      coordinator.restoreAlarmIfSessionActive()
    }
  }

  fun startOvernightSession() {
    viewModelScope.launch {
      coordinator.startOvernightSession()
      chartClockTick.value = System.currentTimeMillis()
      _liveSnapshot.value = repository.readLiveSnapshot()
      _events.tryEmit(
        UiEvent.ShowMessage("Overnight logging started (${preferences.value.intervalMinutes}m interval)")
      )
    }
  }

  fun stopActiveSession() {
    viewModelScope.launch {
      coordinator.stopActiveSession()
      _events.tryEmit(UiEvent.ShowMessage("Overnight session saved to history"))
    }
  }

  fun captureManualSample() {
    viewModelScope.launch {
      coordinator.captureManualSample()
      chartClockTick.value = System.currentTimeMillis()
      _liveSnapshot.value = repository.readLiveSnapshot()
      _events.tryEmit(UiEvent.ShowMessage("Temperature sample logged"))
    }
  }

  fun openSessionDetail(sessionId: Long) {
    _inspectedSessionId.value = sessionId
  }

  fun closeSessionDetail() {
    _inspectedSessionId.value = null
  }

  fun deleteSession(sessionId: Long) {
    viewModelScope.launch {
      if (_inspectedSessionId.value == sessionId) {
        _inspectedSessionId.value = null
      }
      repository.deleteSession(sessionId)
      NightThermWidgetUpdater.refreshAll(app)
      _events.tryEmit(UiEvent.ShowMessage("Session deleted"))
    }
  }

  fun clearAllHistory() {
    viewModelScope.launch {
      coordinator.stopActiveSession()
      repository.clearAllHistory()
      _inspectedSessionId.value = null
      NightThermWidgetUpdater.refreshAll(app)
      _events.tryEmit(UiEvent.ShowMessage("All temperature logs cleared"))
    }
  }

  fun requestSaveSessionCsv(sessionId: Long) {
    viewModelScope.launch {
      val readings = withContext(Dispatchers.IO) { repository.getReadingsForSessionOnce(sessionId) }
      if (readings.isEmpty()) {
        _events.tryEmit(UiEvent.ShowMessage("This session has no samples to export"))
        return@launch
      }
      pendingExportReadings = readings
      val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
      _events.tryEmit(UiEvent.LaunchCreateCsvDocument("nighttherm_session_$stamp.csv"))
    }
  }

  fun requestSaveAllCsv() {
    viewModelScope.launch {
      val readings = withContext(Dispatchers.IO) { repository.getAllReadingsOnce() }
      if (readings.isEmpty()) {
        _events.tryEmit(UiEvent.ShowMessage("No temperature readings available to export"))
        return@launch
      }
      pendingExportReadings = readings
      val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
      _events.tryEmit(UiEvent.LaunchCreateCsvDocument("nighttherm_all_logs_$stamp.csv"))
    }
  }

  fun writePendingCsvToUri(uri: Uri) {
    val snapshot = pendingExportReadings
    if (snapshot.isEmpty()) return
    viewModelScope.launch {
      val result =
        withContext(Dispatchers.IO) {
          runCatching { CsvExporter.writeToUri(app.contentResolver, uri, snapshot) }
        }
      result.fold(
        onSuccess = {
          _events.tryEmit(UiEvent.ShowMessage("Exported ${snapshot.size} samples to CSV"))
        },
        onFailure = { err ->
          _events.tryEmit(UiEvent.ShowMessage("CSV export failed: ${err.localizedMessage ?: "error"}"))
        },
      )
    }
  }

  fun shareSessionCsv(sessionId: Long) {
    viewModelScope.launch {
      val readings = withContext(Dispatchers.IO) { repository.getReadingsForSessionOnce(sessionId) }
      if (readings.isEmpty()) {
        _events.tryEmit(UiEvent.ShowMessage("This session has no samples to share"))
        return@launch
      }
      val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
      val fileName = "nighttherm_session_$stamp.csv"
      val uri =
        withContext(Dispatchers.IO) { CsvExporter.writeTempShareFile(app, fileName, readings) }
      _events.tryEmit(UiEvent.LaunchShareIntent(uri, fileName))
    }
  }

  fun shareAllCsv() {
    viewModelScope.launch {
      val readings = withContext(Dispatchers.IO) { repository.getAllReadingsOnce() }
      if (readings.isEmpty()) {
        _events.tryEmit(UiEvent.ShowMessage("No readings available to share"))
        return@launch
      }
      val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
      val fileName = "nighttherm_all_logs_$stamp.csv"
      val uri =
        withContext(Dispatchers.IO) { CsvExporter.writeTempShareFile(app, fileName, readings) }
      _events.tryEmit(UiEvent.LaunchShareIntent(uri, fileName))
    }
  }

  fun buildShareIntent(uri: Uri, fileName: String): Intent {
    return Intent(Intent.ACTION_SEND).apply {
      type = "text/csv"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, fileName)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }
}
