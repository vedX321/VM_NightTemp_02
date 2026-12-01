package com.example

import android.app.Application
import com.example.background.AlarmScheduler
import com.example.background.SessionCoordinator
import com.example.data.TemperatureRepository
import com.example.data.db.NightThermDatabase
import com.example.data.prefs.PreferencesRepository
import com.example.sensor.ThermalReader

class NightThermApplication : Application() {

  lateinit var repository: TemperatureRepository
    private set

  lateinit var alarmScheduler: AlarmScheduler
    private set

  lateinit var coordinator: SessionCoordinator
    private set

  override fun onCreate() {
    super.onCreate()
    val db = NightThermDatabase.getInstance(this)
    val prefs = PreferencesRepository(this)
    val thermalReader = ThermalReader(this)
    repository =
      TemperatureRepository(
        sessionDao = db.sessionDao(),
        readingDao = db.readingDao(),
        preferences = prefs,
        thermalReader = thermalReader,
      )
    alarmScheduler = AlarmScheduler(this)
    coordinator =
      SessionCoordinator(
        context = this,
        repository = repository,
        alarmScheduler = alarmScheduler,
      )
  }
}
