package com.example.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.db.TemperatureReading
import com.example.data.db.formatTempValue
import com.example.data.db.toDisplayTemp
import kotlin.math.roundToInt

object SparklineBitmapRenderer {

  private data class WidgetPoint(
    val x: Float,
    val y: Float,
    val displayTemp: Float,
    val isCharging: Boolean,
  )

  fun render7HourSparkline(
    readings: List<TemperatureReading>,
    nowMs: Long,
    useFahrenheit: Boolean,
    isDarkMode: Boolean,
    fitAll: Boolean,
    widthPx: Int = 280,
    heightPx: Int = 80,
  ): Bitmap {
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val coolColor = if (isDarkMode) 0xFF56CCF2.toInt() else 0xFF1E4E79.toInt()
    val warmColor = if (isDarkMode) 0xFFF5A623.toInt() else 0xFFD97706.toInt()
    val hotColor = if (isDarkMode) 0xFFF27474.toInt() else 0xFFDC2626.toInt()
    val gridColor = if (isDarkMode) 0x2AE6EDF5 else 0x22121A24
    val badgeBg = if (isDarkMode) 0xE60E141B.toInt() else 0xEBFFFFFF.toInt()

    val padX = 8f
    val topPad = 17f
    val bottomPad = 14f
    val plotW = (widthPx - padX * 2f).coerceAtLeast(1f)
    val plotH = (heightPx - topPad - bottomPad).coerceAtLeast(1f)
    val baselineY = topPad + plotH

    val gridPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gridColor
        strokeWidth = 1.2f
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(6f, 6f), 0f)
      }
    canvas.drawLine(padX, topPad + plotH * 0.5f, padX + plotW, topPad + plotH * 0.5f, gridPaint)

    if (readings.isEmpty()) {
      return bitmap
    }

    val framedReadings =
      if (!fitAll && readings.size > 18) readings.takeLast(18) else readings

    val windowMs = 7L * 3_600_000L
    val startMs = nowMs - windowMs

    val values = framedReadings.map { it.calibratedTempC.toDisplayTemp(useFahrenheit) }
    val rawMin = values.minOrNull() ?: 20f
    val rawMax = values.maxOrNull() ?: 25f
    val spread = (rawMax - rawMin).coerceAtLeast(0.8f)
    val minV = rawMin - spread * 0.22f
    val maxV = rawMax + spread * 0.28f
    val range = (maxV - minV).coerceAtLeast(0.5f)

    fun xForIndexOrTime(index: Int, ts: Long): Float {
      val frac =
        if (fitAll) {
          ((ts - startMs).toFloat() / windowMs.toFloat()).coerceIn(0f, 1f)
        } else {
          val n = framedReadings.size
          if (n == 1) 0.5f else index.toFloat() / (n - 1).toFloat()
        }
      return padX + frac * plotW
    }

    fun yFor(temp: Float): Float {
      val norm = ((temp - minV) / range).coerceIn(0f, 1f)
      return baselineY - norm * plotH
    }

    fun blendThermalColor(temp: Float, isCharging: Boolean): Int {
      val t = ((temp - rawMin) / (rawMax - rawMin).coerceAtLeast(0.4f)).coerceIn(0f, 1f)
      val base =
        if (t < 0.5f) lerpColor(coolColor, warmColor, t * 2f)
        else lerpColor(warmColor, hotColor, (t - 0.5f) * 2f)
      return if (isCharging) lerpColor(base, hotColor, 0.35f) else base
    }

    val points =
      framedReadings.mapIndexed { idx, r ->
        val dv = values[idx]
        WidgetPoint(
          x = xForIndexOrTime(idx, r.timestampMs),
          y = yFor(dv),
          displayTemp = dv,
          isCharging = r.isCharging,
        )
      }

    // 1. Rounded thermal capsules (bucketed in Fit All when dense)
    val capsulePoints =
      if (!fitAll || points.size <= 22) {
        points
      } else {
        val bucketCount = 20
        (0 until bucketCount).mapNotNull { b ->
          val lowX = padX + (b.toFloat() / bucketCount) * plotW
          val highX = padX + ((b + 1).toFloat() / bucketCount) * plotW
          val bucket =
            points.filter { pt ->
              if (b == bucketCount - 1) pt.x in lowX..padX + plotW else pt.x >= lowX && pt.x < highX
            }
          if (bucket.isEmpty()) null
          else {
            val avgTemp = bucket.map { it.displayTemp }.average().toFloat()
            WidgetPoint(
              x = (lowX + highX) / 2f,
              y = yFor(avgTemp),
              displayTemp = avgTemp,
              isCharging = bucket.any { it.isCharging },
            )
          }
        }
      }

    val capsuleW =
      if (!fitAll) (plotW / (capsulePoints.size.coerceAtLeast(5) * 1.9f)).coerceIn(5f, 14f)
      else (plotW / (capsulePoints.size.coerceAtLeast(8) * 1.85f)).coerceIn(4f, 11f)

    val capsulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val chargePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = hotColor
        style = Paint.Style.FILL
      }

    capsulePoints.forEach { pt ->
      val tint = blendThermalColor(pt.displayTemp, pt.isCharging)
      val barTop = pt.y.coerceAtMost(baselineY - 6f)
      val rect =
        RectF(
          (pt.x - capsuleW / 2f).coerceIn(padX, widthPx - padX - capsuleW),
          barTop,
          (pt.x + capsuleW / 2f).coerceIn(padX + capsuleW, widthPx - padX),
          baselineY,
        )
      capsulePaint.shader =
        LinearGradient(
          0f,
          barTop,
          0f,
          baselineY,
          withAlpha(tint, 0x72),
          withAlpha(tint, 0x14),
          Shader.TileMode.CLAMP,
        )
      canvas.drawRoundRect(rect, capsuleW / 2f, capsuleW / 2f, capsulePaint)
      if (pt.isCharging) {
        canvas.drawCircle(rect.centerX(), (barTop + 3.2f).coerceAtMost(baselineY - 3f), 2.4f, chargePaint)
      }
    }

    // 2. Glowing dual-pass cubic thermal ribbon
    if (points.size >= 2) {
      val linePath = Path()
      val fillPath = Path()
      points.forEachIndexed { idx, pt ->
        if (idx == 0) {
          linePath.moveTo(pt.x, pt.y)
          fillPath.moveTo(pt.x, baselineY)
          fillPath.lineTo(pt.x, pt.y)
        } else {
          val prev = points[idx - 1]
          val midX = (prev.x + pt.x) / 2f
          linePath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
          fillPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
        }
        if (idx == points.lastIndex) {
          fillPath.lineTo(pt.x, baselineY)
          fillPath.close()
        }
      }

      val fillPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          shader =
            LinearGradient(
              0f,
              topPad,
              0f,
              baselineY,
              withAlpha(warmColor, 0x30),
              0x00000000,
              Shader.TileMode.CLAMP,
            )
        }
      canvas.drawPath(fillPath, fillPaint)

      val glowPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = 7.5f
          strokeCap = Paint.Cap.ROUND
          strokeJoin = Paint.Join.ROUND
          shader =
            LinearGradient(
              padX,
              0f,
              padX + plotW,
              0f,
              withAlpha(coolColor, 0x48),
              withAlpha(warmColor, 0x55),
              Shader.TileMode.CLAMP,
            )
        }
      canvas.drawPath(linePath, glowPaint)

      val corePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = 2.6f
          strokeCap = Paint.Cap.ROUND
          strokeJoin = Paint.Join.ROUND
          shader =
            LinearGradient(
              padX,
              0f,
              padX + plotW,
              0f,
              coolColor,
              warmColor,
              Shader.TileMode.CLAMP,
            )
        }
      canvas.drawPath(linePath, corePaint)
    }

    // 3. Direct Peak (MAX) and Trough (MIN) micro-badges
    val maxIdx = values.indices.maxByOrNull { values[it] } ?: 0
    val minIdx = values.indices.minByOrNull { values[it] } ?: 0
    val unitSuffix = if (useFahrenheit) "°F" else "°C"

    drawMicroBadge(
      canvas = canvas,
      text = "H ${framedReadings[maxIdx].calibratedTempC.formatTempValue(useFahrenheit)}$unitSuffix",
      anchorX = points[maxIdx].x,
      anchorY = points[maxIdx].y,
      placeAbove = true,
      widthPx = widthPx,
      baselineY = baselineY,
      bgColor = badgeBg,
      accentColor = warmColor,
    )

    if (minIdx != maxIdx) {
      drawMicroBadge(
        canvas = canvas,
        text = "L ${framedReadings[minIdx].calibratedTempC.formatTempValue(useFahrenheit)}$unitSuffix",
        anchorX = points[minIdx].x,
        anchorY = points[minIdx].y,
        placeAbove = false,
        widthPx = widthPx,
        baselineY = baselineY,
        bgColor = badgeBg,
        accentColor = coolColor,
      )
    }

    // Latest live dot
    val last = points.last()
    val haloPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = withAlpha(warmColor, 0x48)
        style = Paint.Style.FILL
      }
    val dotPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = warmColor
        style = Paint.Style.FILL
      }
    canvas.drawCircle(last.x, last.y, 5.2f, haloPaint)
    canvas.drawCircle(last.x, last.y, 2.8f, dotPaint)

    return bitmap
  }

  private fun drawMicroBadge(
    canvas: Canvas,
    text: String,
    anchorX: Float,
    anchorY: Float,
    placeAbove: Boolean,
    widthPx: Int,
    baselineY: Float,
    bgColor: Int,
    accentColor: Int,
  ) {
    val textPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textSize = 10.5f
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
      }
    val textWidth = textPaint.measureText(text)
    val fm = textPaint.fontMetrics
    val textH = fm.descent - fm.ascent
    val padH = 5f
    val padV = 2f
    val boxW = textWidth + padH * 2f
    val boxH = textH + padV * 2f

    val left = (anchorX - boxW / 2f).coerceIn(2f, (widthPx - boxW - 2f).coerceAtLeast(2f))
    val desiredTop = if (placeAbove) anchorY - boxH - 4f else anchorY + 4f
    val top = desiredTop.coerceIn(1f, (baselineY + 10f - boxH).coerceAtLeast(1f))

    val rect = RectF(left, top, left + boxW, top + boxH)
    val bgPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgColor
        style = Paint.Style.FILL
      }
    val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = withAlpha(accentColor, 0x88)
        style = Paint.Style.STROKE
        strokeWidth = 1f
      }
    canvas.drawRoundRect(rect, boxH / 2f, boxH / 2f, bgPaint)
    canvas.drawRoundRect(rect, boxH / 2f, boxH / 2f, borderPaint)
    canvas.drawText(text, left + padH, top + padV - fm.ascent, textPaint)
  }

  private fun withAlpha(color: Int, alpha: Int): Int =
    (color and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)

  private fun lerpColor(c1: Int, c2: Int, t: Float): Int {
    val clamped = t.coerceIn(0f, 1f)
    val a = (Color.alpha(c1) + (Color.alpha(c2) - Color.alpha(c1)) * clamped).roundToInt()
    val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * clamped).roundToInt()
    val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * clamped).roundToInt()
    val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * clamped).roundToInt()
    return Color.argb(a, r, g, b)
  }
}
