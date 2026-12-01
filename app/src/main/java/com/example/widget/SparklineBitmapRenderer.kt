package com.example.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.example.data.db.TemperatureReading
import com.example.data.db.toDisplayTemp

object SparklineBitmapRenderer {

  fun render7HourSparkline(
    readings: List<TemperatureReading>,
    nowMs: Long,
    useFahrenheit: Boolean,
    isDarkMode: Boolean,
    widthPx: Int = 260,
    heightPx: Int = 64,
  ): Bitmap {
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val lineColor = if (isDarkMode) 0xFFF5A623.toInt() else 0xFFD97706.toInt()
    val coolColor = if (isDarkMode) 0xFF56CCF2.toInt() else 0xFF1E4E79.toInt()
    val gridColor = if (isDarkMode) 0x26E6EDF5 else 0x22121A24
    val chargingDotColor = if (isDarkMode) 0xFFF27474.toInt() else 0xFFDC2626.toInt()

    val padX = 6f
    val padY = 8f
    val plotW = (widthPx - padX * 2f).coerceAtLeast(1f)
    val plotH = (heightPx - padY * 2f).coerceAtLeast(1f)

    val gridPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gridColor
        strokeWidth = 1.2f
        style = Paint.Style.STROKE
      }
    canvas.drawLine(padX, padY + plotH * 0.5f, padX + plotW, padY + plotH * 0.5f, gridPaint)

    if (readings.isEmpty()) {
      return bitmap
    }

    val windowMs = 7L * 3_600_000L
    val startMs = nowMs - windowMs

    val values = readings.map { it.calibratedTempC.toDisplayTemp(useFahrenheit) }
    val rawMin = values.minOrNull() ?: 20f
    val rawMax = values.maxOrNull() ?: 25f
    val span = (rawMax - rawMin).coerceAtLeast(1.0f)
    val minV = rawMin - span * 0.1f
    val maxV = rawMax + span * 0.1f
    val range = (maxV - minV).coerceAtLeast(0.5f)

    fun xFor(ts: Long): Float {
      val fraction = ((ts - startMs).toFloat() / windowMs.toFloat()).coerceIn(0f, 1f)
      return padX + fraction * plotW
    }

    fun yFor(temp: Float): Float {
      val norm = ((temp - minV) / range).coerceIn(0f, 1f)
      return padY + plotH - norm * plotH
    }

    val linePath = Path()
    val fillPath = Path()

    readings.forEachIndexed { index, r ->
      val x = xFor(r.timestampMs)
      val y = yFor(r.calibratedTempC.toDisplayTemp(useFahrenheit))
      if (index == 0) {
        linePath.moveTo(x, y)
        fillPath.moveTo(x, padY + plotH)
        fillPath.lineTo(x, y)
      } else {
        linePath.lineTo(x, y)
        fillPath.lineTo(x, y)
      }
      if (index == readings.lastIndex) {
        fillPath.lineTo(x, padY + plotH)
        fillPath.close()
      }
    }

    if (readings.size >= 2) {
      val fillPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          shader =
            LinearGradient(
              0f,
              padY,
              0f,
              padY + plotH,
              (lineColor and 0x00FFFFFF) or 0x44000000,
              (coolColor and 0x00FFFFFF) or 0x05000000,
              Shader.TileMode.CLAMP,
            )
        }
      canvas.drawPath(fillPath, fillPaint)

      val strokePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = lineColor
          strokeWidth = 3.0f
          style = Paint.Style.STROKE
          strokeCap = Paint.Cap.ROUND
          strokeJoin = Paint.Join.ROUND
        }
      canvas.drawPath(linePath, strokePaint)
    }

    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    readings.forEach { r ->
      if (r.isCharging) {
        dotPaint.color = chargingDotColor
        canvas.drawCircle(
          xFor(r.timestampMs),
          yFor(r.calibratedTempC.toDisplayTemp(useFahrenheit)),
          3.2f,
          dotPaint,
        )
      }
    }

    val last = readings.last()
    dotPaint.color = lineColor
    canvas.drawCircle(
      xFor(last.timestampMs),
      yFor(last.calibratedTempC.toDisplayTemp(useFahrenheit)),
      4.5f,
      dotPaint,
    )

    return bitmap
  }
}
