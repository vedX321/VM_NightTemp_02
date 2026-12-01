package com.example

import com.example.data.db.TemperatureReading
import com.example.data.db.formatTempWithUnit
import com.example.data.db.toDisplayTemp
import com.example.export.CsvExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun temperature_conversion_and_formatting_are_accurate() {
    assertEquals(77.0f, 25.0f.toDisplayTemp(useFahrenheit = true), 0.01f)
    assertEquals("25.0 °C", 25.0f.formatTempWithUnit(useFahrenheit = false))
    assertEquals("77.0 °F", 25.0f.formatTempWithUnit(useFahrenheit = true))
  }

  @Test
  fun csv_exporter_formats_headers_and_rows() {
    val t0 = 1_700_000_000_000L
    val readings =
      listOf(
        TemperatureReading(
          id = 1L,
          sessionId = 10L,
          timestampMs = t0,
          rawTempC = 24.5f,
          calibratedTempC = 23.5f,
          source = "BATTERY",
          isCharging = false,
          batteryPercent = 82,
          thermalStatus = "Nominal",
        ),
        TemperatureReading(
          id = 2L,
          sessionId = 10L,
          timestampMs = t0 + 300_000L,
          rawTempC = 24.0f,
          calibratedTempC = 23.0f,
          source = "BATTERY",
          isCharging = true,
          batteryPercent = 85,
          thermalStatus = "Light Warmth",
        ),
      )

    val csv = CsvExporter.formatCsv(readings)
    val lines = csv.trim().lines()
    assertEquals(3, lines.size)
    assertTrue(lines[0].startsWith("timestamp_iso,epoch_ms,session_id,elapsed_minutes"))
    assertTrue(lines[1].contains(",10,0.0,24.50,23.50,74.30,BATTERY,false,82,Nominal"))
    assertTrue(lines[2].contains(",10,5.0,24.00,23.00,73.40,BATTERY,true,85,Light Warmth"))
  }
}
