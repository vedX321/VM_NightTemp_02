package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nighttherm_prefs")

data class UserPreferences(
  val isDarkMode: Boolean = true,
  val useFahrenheit: Boolean = false,
  val intervalMinutes: Int = 5,
  val calibrationOffsetC: Float = 0.0f,
  val chartWindowHours: Int = 7,
  val chartFitAll: Boolean = false,
  val useExactAlarmsIfPermitted: Boolean = false,
)

class PreferencesRepository(private val context: Context) {

  private object Keys {
    val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
    val USE_FAHRENHEIT = booleanPreferencesKey("use_fahrenheit")
    val INTERVAL_MINUTES = intPreferencesKey("interval_minutes")
    val CALIBRATION_OFFSET_C = floatPreferencesKey("calibration_offset_c")
    val CHART_WINDOW_HOURS = intPreferencesKey("chart_window_hours")
    val CHART_FIT_ALL = booleanPreferencesKey("chart_fit_all")
    val USE_EXACT_ALARMS = booleanPreferencesKey("use_exact_alarms")
  }

  val preferencesFlow: Flow<UserPreferences> =
    context.dataStore.data.map { prefs ->
      UserPreferences(
        isDarkMode = prefs[Keys.IS_DARK_MODE] ?: true,
        useFahrenheit = prefs[Keys.USE_FAHRENHEIT] ?: false,
        intervalMinutes = (prefs[Keys.INTERVAL_MINUTES] ?: 5).coerceIn(1, 60),
        calibrationOffsetC = (prefs[Keys.CALIBRATION_OFFSET_C] ?: 0.0f).coerceIn(-5.0f, 5.0f),
        chartWindowHours = (prefs[Keys.CHART_WINDOW_HOURS] ?: 7).coerceAtLeast(7),
        chartFitAll = prefs[Keys.CHART_FIT_ALL] ?: false,
        useExactAlarmsIfPermitted = prefs[Keys.USE_EXACT_ALARMS] ?: false,
      )
    }

  suspend fun getOnce(): UserPreferences = preferencesFlow.first()

  suspend fun setDarkMode(enabled: Boolean) {
    context.dataStore.edit { it[Keys.IS_DARK_MODE] = enabled }
  }

  suspend fun setUseFahrenheit(enabled: Boolean) {
    context.dataStore.edit { it[Keys.USE_FAHRENHEIT] = enabled }
  }

  suspend fun setIntervalMinutes(minutes: Int) {
    context.dataStore.edit { it[Keys.INTERVAL_MINUTES] = minutes.coerceIn(1, 60) }
  }

  suspend fun setCalibrationOffsetC(offsetC: Float) {
    val rounded = kotlin.math.round(offsetC * 10f) / 10f
    context.dataStore.edit { it[Keys.CALIBRATION_OFFSET_C] = rounded.coerceIn(-5.0f, 5.0f) }
  }

  suspend fun setChartWindowHours(hours: Int) {
    context.dataStore.edit { it[Keys.CHART_WINDOW_HOURS] = hours.coerceAtLeast(7) }
  }

  suspend fun setChartFitAll(fitAll: Boolean) {
    context.dataStore.edit { it[Keys.CHART_FIT_ALL] = fitAll }
  }

  suspend fun setUseExactAlarms(enabled: Boolean) {
    context.dataStore.edit { it[Keys.USE_EXACT_ALARMS] = enabled }
  }
}
