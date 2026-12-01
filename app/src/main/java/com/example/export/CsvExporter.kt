package com.example.export

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.db.TemperatureReading
import com.example.data.db.toDisplayTemp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CsvExporter {

  private const val HEADER =
    "timestamp_iso,epoch_ms,session_id,elapsed_minutes,raw_temp_c,calibrated_temp_c,calibrated_temp_f,sensor_source,is_charging,battery_percent,thermal_status"

  fun formatCsv(readings: List<TemperatureReading>): String {
    val isoFormat =
      SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply {
        timeZone = TimeZone.getDefault()
      }
    val startMs = readings.firstOrNull()?.timestampMs ?: 0L
    val sb = StringBuilder(HEADER.length + readings.size * 72)
    sb.append(HEADER).append('\n')

    for (r in readings) {
      val elapsedMin =
        if (startMs > 0L) String.format(Locale.US, "%.1f", (r.timestampMs - startMs) / 60_000.0)
        else "0.0"
      val tempF = String.format(Locale.US, "%.2f", r.calibratedTempC.toDisplayTemp(useFahrenheit = true))
      sb.append(escapeCsv(isoFormat.format(Date(r.timestampMs)))).append(',')
      sb.append(r.timestampMs).append(',')
      sb.append(r.sessionId).append(',')
      sb.append(elapsedMin).append(',')
      sb.append(String.format(Locale.US, "%.2f", r.rawTempC)).append(',')
      sb.append(String.format(Locale.US, "%.2f", r.calibratedTempC)).append(',')
      sb.append(tempF).append(',')
      sb.append(escapeCsv(r.source)).append(',')
      sb.append(r.isCharging).append(',')
      sb.append(r.batteryPercent).append(',')
      sb.append(escapeCsv(r.thermalStatus)).append('\n')
    }
    return sb.toString()
  }

  fun writeToUri(
    contentResolver: ContentResolver,
    uri: Uri,
    readings: List<TemperatureReading>,
  ) {
    val csv = formatCsv(readings)
    contentResolver.openOutputStream(uri)?.use { stream ->
      stream.write(csv.toByteArray(Charsets.UTF_8))
      stream.flush()
    } ?: error("Unable to open output stream for CSV export.")
  }

  fun writeTempShareFile(
    context: Context,
    fileName: String,
    readings: List<TemperatureReading>,
  ): Uri {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    val targetFile = File(exportDir, safeName)
    targetFile.writeText(formatCsv(readings), Charsets.UTF_8)
    return FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      targetFile,
    )
  }

  private fun escapeCsv(value: String): String {
    return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
      "\"${value.replace("\"", "\"\"")}\""
    } else {
      value
    }
  }
}
