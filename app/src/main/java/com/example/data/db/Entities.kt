package com.example.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Locale

@Entity(tableName = "recording_sessions")
data class RecordingSession(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val startedAtMs: Long,
  val endedAtMs: Long? = null,
  val intervalMinutes: Int,
  val sensorSource: String,
  val calibrationOffsetC: Float,
  val isActive: Boolean = true,
)

@Entity(
  tableName = "temperature_readings",
  foreignKeys =
    [
      ForeignKey(
        entity = RecordingSession::class,
        parentColumns = ["id"],
        childColumns = ["sessionId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("sessionId"), Index("timestampMs")],
)
data class TemperatureReading(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val sessionId: Long,
  val timestampMs: Long,
  val rawTempC: Float,
  val calibratedTempC: Float,
  val source: String,
  val isCharging: Boolean,
  val batteryPercent: Int,
  val thermalStatus: String,
)

data class SessionWithStats(
  @Embedded val session: RecordingSession,
  val sampleCount: Int,
  val minTempC: Float?,
  val maxTempC: Float?,
  val avgTempC: Float?,
  val chargingSamples: Int,
)

fun Float.toDisplayTemp(useFahrenheit: Boolean): Float =
  if (useFahrenheit) this * 9f / 5f + 32f else this

fun Float.formatTempValue(useFahrenheit: Boolean): String =
  String.format(Locale.US, "%.1f", toDisplayTemp(useFahrenheit))

fun Float.formatTempWithUnit(useFahrenheit: Boolean): String {
  val unit = if (useFahrenheit) "°F" else "°C"
  return "${formatTempValue(useFahrenheit)} $unit"
}
