package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.db.TemperatureReading
import com.example.data.db.formatTempWithUnit
import com.example.data.db.toDisplayTemp
import com.example.ui.theme.LocalThermalPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun ThermalChart(
  readings: List<TemperatureReading>,
  useFahrenheit: Boolean,
  windowHours: Int?,
  modifier: Modifier = Modifier,
) {
  val thermalPalette = LocalThermalPalette.current
  val surfaceColor = MaterialTheme.colorScheme.surface
  val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
  val onSurface = MaterialTheme.colorScheme.onSurface
  val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

  var selectedIndex by remember(readings) { mutableStateOf<Int?>(null) }

  if (readings.isEmpty()) {
    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .height(210.dp)
          .background(surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
          .padding(20.dp)
          .testTag("thermal_chart_empty"),
      contentAlignment = Alignment.Center,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
          imageVector = Icons.Rounded.ShowChart,
          contentDescription = null,
          tint = onSurfaceVariant,
          modifier = Modifier.size(34.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text =
            if (windowHours != null) "No samples in the last $windowHours hours yet"
            else "No samples recorded in this session",
          style = MaterialTheme.typography.titleMedium,
          color = onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Tap Log Now or Start Overnight Log to start plotting your thermal curve.",
          style = MaterialTheme.typography.bodyMedium,
          color = onSurfaceVariant,
        )
      }
    }
    return
  }

  val nowMs = remember(readings) { maxOf(System.currentTimeMillis(), readings.last().timestampMs) }
  val startMs =
    if (windowHours != null) {
      nowMs - windowHours * 3_600_000L
    } else {
      readings.first().timestampMs
    }
  val endMs = if (windowHours != null) nowMs else maxOf(readings.last().timestampMs, startMs + 60_000L)
  val timeSpanMs = (endMs - startMs).coerceAtLeast(60_000L)

  val displayValues = remember(readings, useFahrenheit) {
    readings.map { it.calibratedTempC.toDisplayTemp(useFahrenheit) }
  }
  val rawMin = displayValues.minOrNull() ?: 20f
  val rawMax = displayValues.maxOrNull() ?: 25f
  val padding = ((rawMax - rawMin) * 0.18f).coerceAtLeast(0.8f)
  val minBound = rawMin - padding
  val maxBound = rawMax + padding
  val tempRange = (maxBound - minBound).coerceAtLeast(1.0f)

  val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
  val unitSuffix = if (useFahrenheit) "°F" else "°C"

  val inspectedReading = selectedIndex?.let { readings.getOrNull(it) }

  Column(modifier = modifier.fillMaxWidth()) {
    if (inspectedReading != null) {
      Surface(
        color = thermalPalette.elevatedCard,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text(
              text = timeFormat.format(Date(inspectedReading.timestampMs)),
              style = MaterialTheme.typography.labelMedium,
              color = onSurfaceVariant,
            )
            Text(
              text =
                "Raw ${inspectedReading.rawTempC.formatTempWithUnit(useFahrenheit)} · ${inspectedReading.thermalStatus}",
              style = MaterialTheme.typography.labelSmall,
              color = onSurfaceVariant,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (inspectedReading.isCharging) {
              Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = "Charging bias",
                tint = thermalPalette.chargingBand,
                modifier = Modifier.size(16.dp),
              )
            }
            Text(
              text = inspectedReading.calibratedTempC.formatTempWithUnit(useFahrenheit),
              style = MaterialTheme.typography.titleMedium,
              color = thermalPalette.warmCurve,
            )
          }
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth().height(190.dp)) {
      Column(
        modifier = Modifier.padding(end = 8.dp).height(190.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End,
      ) {
        Text(
          text = String.format(Locale.US, "%.1f%s", maxBound, unitSuffix),
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
        Text(
          text = String.format(Locale.US, "%.1f%s", (maxBound + minBound) / 2f, unitSuffix),
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
        Text(
          text = String.format(Locale.US, "%.1f%s", minBound, unitSuffix),
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
      }

      Box(
        modifier =
          Modifier.weight(1f)
            .height(190.dp)
            .background(surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .semantics {
              contentDescription =
                "Temperature chart showing ${readings.size} samples from ${rawMin.formatTempWithUnit(useFahrenheit)} to ${rawMax.formatTempWithUnit(useFahrenheit)}"
            }
            .testTag("thermal_chart_canvas"),
      ) {
        Canvas(
          modifier =
            Modifier.fillMaxSize()
              .padding(horizontal = 10.dp, vertical = 14.dp)
              .pointerInput(readings, startMs, timeSpanMs) {
                detectTapGestures { offset ->
                  val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                  val targetTs = startMs + (frac * timeSpanMs).toLong()
                  selectedIndex =
                    readings.indices.minByOrNull { idx -> abs(readings[idx].timestampMs - targetTs) }
                }
              }
              .pointerInput(readings, startMs, timeSpanMs) {
                detectDragGestures(
                  onDragStart = { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val targetTs = startMs + (frac * timeSpanMs).toLong()
                    selectedIndex =
                      readings.indices.minByOrNull { idx -> abs(readings[idx].timestampMs - targetTs) }
                  },
                  onDrag = { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val targetTs = startMs + (frac * timeSpanMs).toLong()
                    selectedIndex =
                      readings.indices.minByOrNull { idx -> abs(readings[idx].timestampMs - targetTs) }
                  },
                )
              }
        ) {
          val w = size.width
          val h = size.height
          if (w <= 0f || h <= 0f) return@Canvas

          val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
          for (step in 0..2) {
            val y = h * (step / 2f)
            drawLine(
              color = thermalPalette.gridLine.copy(alpha = 0.6f),
              start = Offset(0f, y),
              end = Offset(w, y),
              strokeWidth = 1.dp.toPx(),
              pathEffect = if (step == 1) dashEffect else null,
            )
          }

          fun xFor(ts: Long): Float =
            (((ts - startMs).toFloat() / timeSpanMs.toFloat()).coerceIn(0f, 1f)) * w

          fun yFor(tempDisplay: Float): Float {
            val norm = ((tempDisplay - minBound) / tempRange).coerceIn(0f, 1f)
            return h - norm * h
          }

          // Highlight charging intervals with subtle translucent coral bands.
          val bandHalfWidth = (w / 48f).coerceIn(4.dp.toPx(), 14.dp.toPx())
          readings.forEach { reading ->
            if (reading.isCharging) {
              val cx = xFor(reading.timestampMs)
              drawRoundRect(
                color = thermalPalette.chargingBand.copy(alpha = 0.14f),
                topLeft = Offset((cx - bandHalfWidth).coerceAtLeast(0f), 0f),
                size = Size((bandHalfWidth * 2f).coerceAtMost(w), h),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
              )
            }
          }

          val points =
            readings.mapIndexed { i, r ->
              Offset(xFor(r.timestampMs), yFor(displayValues[i]))
            }

          if (points.size >= 2) {
            val linePath = Path()
            val fillPath = Path()

            points.forEachIndexed { idx, pt ->
              if (idx == 0) {
                linePath.moveTo(pt.x, pt.y)
                fillPath.moveTo(pt.x, h)
                fillPath.lineTo(pt.x, pt.y)
              } else {
                val prev = points[idx - 1]
                val midX = (prev.x + pt.x) / 2f
                linePath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                fillPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
              }
              if (idx == points.lastIndex) {
                fillPath.lineTo(pt.x, h)
                fillPath.close()
              }
            }

            drawPath(
              path = fillPath,
              brush =
                Brush.verticalGradient(
                  colors =
                    listOf(
                      thermalPalette.warmCurve.copy(alpha = 0.30f),
                      thermalPalette.coolCurve.copy(alpha = 0.04f),
                    ),
                ),
            )

            drawPath(
              path = linePath,
              brush =
                Brush.horizontalGradient(
                  colors = listOf(thermalPalette.coolCurve, thermalPalette.warmCurve),
                ),
              style =
                Stroke(
                  width = 2.6.dp.toPx(),
                  cap = StrokeCap.Round,
                  join = StrokeJoin.Round,
                ),
            )
          }

          // Sample nodes (draw subtle dots when sparse, or highlight charging/selected).
          points.forEachIndexed { idx, pt ->
            val r = readings[idx]
            val isSelected = selectedIndex == idx
            if (isSelected) {
              drawLine(
                color = onSurface.copy(alpha = 0.45f),
                start = Offset(pt.x, 0f),
                end = Offset(pt.x, h),
                strokeWidth = 1.2.dp.toPx(),
              )
              drawCircle(
                color = surfaceColor,
                radius = 6.dp.toPx(),
                center = pt,
              )
              drawCircle(
                color = thermalPalette.warmCurve,
                radius = 4.dp.toPx(),
                center = pt,
              )
            } else if (r.isCharging) {
              drawCircle(
                color = thermalPalette.chargingBand,
                radius = 2.8.dp.toPx(),
                center = pt,
              )
            } else if (points.size <= 36 || idx == points.lastIndex) {
              drawCircle(
                color = thermalPalette.warmCurve,
                radius = if (idx == points.lastIndex) 4.dp.toPx() else 2.2.dp.toPx(),
                center = pt,
              )
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // X-axis clock ticks
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 48.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      if (windowHours != null) {
        Text(
          text = timeFormat.format(Date(startMs)),
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
        Text(
          text = "-${windowHours / 2}h",
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
        Text(
          text = "Now",
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
      } else {
        Text(
          text = timeFormat.format(Date(startMs)),
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
        Text(
          text = timeFormat.format(Date((startMs + endMs) / 2)),
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
        Text(
          text = timeFormat.format(Date(endMs)),
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Legend row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      LegendDot(color = thermalPalette.warmCurve, label = "Calibrated temp")
      LegendDot(color = thermalPalette.chargingBand, label = "Charging heat bias")
      Text(
        text = "Drag graph to inspect",
        style = MaterialTheme.typography.labelSmall,
        color = onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
