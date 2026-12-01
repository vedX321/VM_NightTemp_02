package com.example.sensor

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

enum class SensorSource(val code: String, val displayName: String) {
  AMBIENT("AMBIENT", "Ambient Sensor"),
  BATTERY("BATTERY", "Battery Sensor"),
}

enum class ThermalLevel(val label: String) {
  NOMINAL("Nominal"),
  LIGHT("Light Warmth"),
  MODERATE("Moderate"),
  SEVERE("Elevated"),
  CRITICAL("Critical"),
  UNKNOWN("N/A"),
}

data class HardwareCapabilities(
  val hasAmbientSensor: Boolean,
  val ambientSensorName: String?,
  val hasBatterySensor: Boolean,
  val supportsThermalStatus: Boolean,
)

data class ThermalSnapshot(
  val rawTempC: Float,
  val source: SensorSource,
  val isCharging: Boolean,
  val batteryPercent: Int,
  val thermalLevel: ThermalLevel,
  val timestampMs: Long,
)

class ThermalReader(private val context: Context) {

  private val sensorManager: SensorManager? =
    context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

  private val powerManager: PowerManager? =
    context.getSystemService(Context.POWER_SERVICE) as? PowerManager

  fun probeCapabilities(): HardwareCapabilities {
    val ambientSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_AMBIENT_TEMPERATURE)
    val batteryIntent = readStickyBatteryIntent()
    val hasBattery =
      batteryIntent != null &&
        batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) != Int.MIN_VALUE
    return HardwareCapabilities(
      hasAmbientSensor = ambientSensor != null,
      ambientSensorName = ambientSensor?.name,
      hasBatterySensor = hasBattery,
      supportsThermalStatus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
    )
  }

  suspend fun readSnapshot(): ThermalSnapshot {
    val now = System.currentTimeMillis()
    val ambientTemp = readSingleAmbientSampleOrNull()
    val batteryIntent = readStickyBatteryIntent()

    val batteryTempDeciC = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 250) ?: 250
    val batteryTempC = batteryTempDeciC / 10f

    val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val status =
      batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        ?: BatteryManager.BATTERY_STATUS_UNKNOWN
    val isCharging =
      plugged != 0 || status == BatteryManager.BATTERY_STATUS_CHARGING

    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val batteryPct =
      if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0

    val thermalLevel = readThermalLevel()

    val useAmbient = ambientTemp != null && ambientTemp in -40f..85f
    return ThermalSnapshot(
      rawTempC = if (useAmbient) ambientTemp!! else batteryTempC,
      source = if (useAmbient) SensorSource.AMBIENT else SensorSource.BATTERY,
      isCharging = isCharging,
      batteryPercent = batteryPct,
      thermalLevel = thermalLevel,
      timestampMs = now,
    )
  }

  private fun readStickyBatteryIntent(): Intent? =
    try {
      context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    } catch (_: Exception) {
      null
    }

  private fun readThermalLevel(): ThermalLevel {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || powerManager == null) {
      return ThermalLevel.UNKNOWN
    }
    return when (powerManager.currentThermalStatus) {
      PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NOMINAL
      PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
      PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
      PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
      PowerManager.THERMAL_STATUS_CRITICAL,
      PowerManager.THERMAL_STATUS_EMERGENCY,
      PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalLevel.CRITICAL
      else -> ThermalLevel.UNKNOWN
    }
  }

  private suspend fun readSingleAmbientSampleOrNull(): Float? {
    val manager = sensorManager ?: return null
    val sensor = manager.getDefaultSensor(Sensor.TYPE_AMBIENT_TEMPERATURE) ?: return null

    return withTimeoutOrNull(350L) {
      suspendCancellableCoroutine { continuation ->
        val listener =
          object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
              val value = event?.values?.firstOrNull()
              manager.unregisterListener(this)
              if (continuation.isActive) {
                continuation.resume(value)
              }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
          }
        val registered = manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        if (!registered && continuation.isActive) {
          continuation.resume(null)
        }
        continuation.invokeOnCancellation { manager.unregisterListener(listener) }
      }
    }
  }
}
