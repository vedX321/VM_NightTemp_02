package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.example.data.db.TemperatureReading
import com.example.data.db.formatTempWithUnit
import com.example.data.db.toDisplayTemp
import com.example.ui.theme.LocalThermalPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class CapsuleSample(
  val xFraction: Float,
  val displayTemp: Float,
  val isCharging: Boolean,
  val readingIndex: Int,
)

@Composable
fun ThermalChart(
  readings: List<TemperatureReading>,
  useFahrenheit: Boolean,
  windowHours: Int?,
  fitAll: Boolean,
  modifier: Modifier = Modifier,
) {
  val thermalPalette = LocalThermalPalette.current
  val surfaceColor = MaterialTheme.colorScheme.surface
  val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
  val onSurface = MaterialTheme.colorScheme.onSurface
  val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
  val labelSmallStyle = MaterialTheme.typography.labelSmall

  var selectedIndex by remember(readings) { mutableStateOf<Int?>(null) }

  if (readings.isEmpty()) {
    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .height(210.dp)
          .background(surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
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
  val fitStartMs =
    if (windowHours != null) nowMs - windowHours * 3_600_000L else readings.first().timestampMs
  val fitEndMs =
    if (windowHours != null) nowMs else maxOf(readings.last().timestampMs, fitStartMs + 60_000L)
  val fitSpanMs = (fitEndMs - fitStartMs).coerceAtLeast(60_000L)

  val displayValues =
    remember(readings, useFahrenheit) {
      readings.map { it.calibratedTempC.toDisplayTemp(useFahrenheit) }
    }
  val rawMin = displayValues.minOrNull() ?: 20f
  val rawMax = displayValues.maxOrNull() ?: 25f
  val minIdx = displayValues.indices.minByOrNull { displayValues[it] } ?: 0
  val maxIdx = displayValues.indices.maxByOrNull { displayValues[it] } ?: 0

  val spread = (rawMax - rawMin).coerceAtLeast(0.8f)
  val minBound = rawMin - spread * 0.24f
  val maxBound = rawMax + spread * 0.30f
  val tempRange = (maxBound - minBound).coerceAtLeast(1.0f)

  val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
  val shortTimeFormat = remember { SimpleDateFormat("h:mm", Locale.getDefault()) }
  val inspectedReading = selectedIndex?.let { readings.getOrNull(it) }

  val scrollState = rememberScrollState()
  val textMeasurer = rememberTextMeasurer()

  LaunchedEffect(readings.size, fitAll) {
    if (!fitAll && scrollState.maxValue > 0) {
      scrollState.animateScrollTo(scrollState.maxValue)
    }
  }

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
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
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

    BoxWithConstraints(
      modifier =
        Modifier.fillMaxWidth()
          .height(206.dp)
          .background(surfaceVariant.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
          .semantics {
            contentDescription =
              "Temperature chart showing ${readings.size} samples from ${rawMin.formatTempWithUnit(useFahrenheit)} to ${rawMax.formatTempWithUnit(useFahrenheit)}"
          }
          .testTag("thermal_chart_canvas"),
    ) {
      val viewportWidth = maxWidth
      val canvasWidth =
        if (fitAll) {
          viewportWidth
        } else {
          val desiredWidth = (readings.size * 34).dp + 28.dp
          max(viewportWidth, desiredWidth)
        }

      // Compute normalized X fractions for all readings
      val xFractions =
        remember(readings, fitAll, fitStartMs, fitSpanMs) {
          if (fitAll) {
            readings.map { r ->
              ((r.timestampMs - fitStartMs).toFloat() / fitSpanMs.toFloat()).coerceIn(0f, 1f)
            }
          } else {
            val n = readings.size
            if (n == 1) listOf(0.5f)
            else readings.indices.map { i -> i.toFloat() / (n - 1).toFloat() }
          }
        }

      // Build capsule columns (individual in Normal mode, bucketed when dense in Fit All mode)
      val capsules =
        remember(readings, displayValues, xFractions, fitAll) {
          if (!fitAll || readings.size <= 32) {
            readings.indices.map { i ->
              CapsuleSample(
                xFraction = xFractions[i],
                displayTemp = displayValues[i],
                isCharging = readings[i].isCharging,
                readingIndex = i,
              )
            }
          } else {
            val bucketCount = 28
            (0 until bucketCount).mapNotNull { b ->
              val lowF = b.toFloat() / bucketCount
              val highF = (b + 1).toFloat() / bucketCount
              val indicesInBucket =
                readings.indices.filter { idx ->
                  val f = xFractions[idx]
                  if (b == bucketCount - 1) f in lowF..1.0f else f >= lowF && f < highF
                }
              if (indicesInBucket.isEmpty()) null
              else {
                val avgTemp = indicesInBucket.map { displayValues[it] }.average().toFloat()
                val anyCharging = indicesInBucket.any { readings[it].isCharging }
                val repIndex = indicesInBucket[indicesInBucket.size / 2]
                CapsuleSample(
                  xFraction = (lowF + highF) / 2f,
                  displayTemp = avgTemp,
                  isCharging = anyCharging,
                  readingIndex = repIndex,
                )
              }
            }
          }
        }

      val scrollContainerModifier =
        if (fitAll) Modifier.fillMaxSize()
        else Modifier.fillMaxSize().horizontalScroll(scrollState)

      Box(modifier = scrollContainerModifier) {
        val gestureModifier =
          Modifier.width(canvasWidth)
            .fillMaxHeight()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .pointerInput(readings, xFractions) {
              detectTapGestures { offset ->
                val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                selectedIndex =
                  xFractions.indices.minByOrNull { idx -> abs(xFractions[idx] - frac) }
              }
            }
            .let { base ->
              if (fitAll) {
                base.pointerInput(readings, xFractions) {
                  detectDragGestures(
                    onDragStart = { offset ->
                      val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                      selectedIndex =
                        xFractions.indices.minByOrNull { idx -> abs(xFractions[idx] - frac) }
                    },
                    onDrag = { change, _ ->
                      change.consume()
                      val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                      selectedIndex =
                        xFractions.indices.minByOrNull { idx -> abs(xFractions[idx] - frac) }
                    },
                  )
                }
              } else base
            }

        Canvas(modifier = gestureModifier) {
          val w = size.width
          val topPad = 24.dp.toPx()
          val bottomPad = 20.dp.toPx()
          val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
          if (w <= 0f || plotH <= 0f) return@Canvas

          fun xForFraction(frac: Float): Float = frac.coerceIn(0f, 1f) * w

          fun yForTemp(tempDisplay: Float): Float {
            val norm = ((tempDisplay - minBound) / tempRange).coerceIn(0f, 1f)
            return topPad + plotH - norm * plotH
          }

          fun thermalColor(tempDisplay: Float, isCharging: Boolean): Color {
            val t = ((tempDisplay - rawMin) / (rawMax - rawMin).coerceAtLeast(0.4f)).coerceIn(0f, 1f)
            val base =
              if (t < 0.5f) {
                lerp(thermalPalette.coolCurve, thermalPalette.warmCurve, t * 2f)
              } else {
                lerp(thermalPalette.warmCurve, thermalPalette.chargingBand, (t - 0.5f) * 2f)
              }
            return if (isCharging) lerp(base, thermalPalette.chargingBand, 0.35f) else base
          }

          // 1. Subtle single horizon reference line (no boxy MATLAB grid)
          val midY = topPad + plotH * 0.5f
          drawLine(
            color = thermalPalette.gridLine.copy(alpha = 0.45f),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f),
          )

          // 2. Rounded temperature-colored capsule bars
          val capsuleWidth =
            if (!fitAll) 14.dp.toPx()
            else (w / (capsules.size.coerceAtLeast(6) * 1.85f)).coerceIn(5.dp.toPx(), 16.dp.toPx())
          val baselineY = topPad + plotH

          capsules.forEach { cap ->
            val cx = xForFraction(cap.xFraction)
            val cy = yForTemp(cap.displayTemp)
            val barTop = cy.coerceAtMost(baselineY - 8.dp.toPx())
            val barHeight = (baselineY - barTop).coerceAtLeast(8.dp.toPx())
            val tint = thermalColor(cap.displayTemp, cap.isCharging)
            val isFocused = selectedIndex == cap.readingIndex

            drawRoundRect(
              brush =
                Brush.verticalGradient(
                  colors =
                    listOf(
                      tint.copy(alpha = if (isFocused) 0.62f else 0.38f),
                      tint.copy(alpha = if (isFocused) 0.16f else 0.06f),
                    ),
                  startY = barTop,
                  endY = baselineY,
                ),
              topLeft = Offset((cx - capsuleWidth / 2f).coerceIn(0f, (w - capsuleWidth).coerceAtLeast(0f)), barTop),
              size = Size(capsuleWidth, barHeight),
              cornerRadius = CornerRadius(capsuleWidth / 2f, capsuleWidth / 2f),
            )

            if (cap.isCharging) {
              drawCircle(
                color = thermalPalette.chargingBand,
                radius = 2.6.dp.toPx(),
                center = Offset(cx, (barTop + 4.dp.toPx()).coerceAtMost(baselineY - 4.dp.toPx())),
              )
            }
          }

          // 3. Glowing smooth cubic thermal ribbon
          val points =
            readings.indices.map { idx ->
              Offset(xForFraction(xFractions[idx]), yForTemp(displayValues[idx]))
            }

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

            drawPath(
              path = fillPath,
              brush =
                Brush.verticalGradient(
                  colors =
                    listOf(
                      thermalPalette.warmCurve.copy(alpha = 0.18f),
                      Color.Transparent,
                    ),
                  startY = topPad,
                  endY = baselineY,
                ),
            )

            // Soft outer glow pass
            drawPath(
              path = linePath,
              brush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      thermalPalette.coolCurve.copy(alpha = 0.28f),
                      thermalPalette.warmCurve.copy(alpha = 0.34f),
                    ),
                ),
              style =
                Stroke(
                  width = 8.5.dp.toPx(),
                  cap = StrokeCap.Round,
                  join = StrokeJoin.Round,
                ),
            )

            // Crisp core ribbon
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

          // 4. Direct Peak (MAX) and Trough (MIN) badges
          val maxPoint = points[maxIdx]
          val minPoint = points[minIdx]

          drawExtremaBadge(
            textMeasurer = textMeasurer,
            label = "MAX ${readings[maxIdx].calibratedTempC.formatTempWithUnit(useFahrenheit)}",
            anchor = maxPoint,
            placeAbove = true,
            canvasWidth = w,
            canvasHeight = baselineY,
            badgeFill = surfaceColor.copy(alpha = 0.92f),
            accent = thermalPalette.warmCurve,
            textStyle = labelSmallStyle,
          )

          if (minIdx != maxIdx || readings.size > 1) {
            drawExtremaBadge(
              textMeasurer = textMeasurer,
              label = "MIN ${readings[minIdx].calibratedTempC.formatTempWithUnit(useFahrenheit)}",
              anchor = minPoint,
              placeAbove = false,
              canvasWidth = w,
              canvasHeight = baselineY,
              badgeFill = surfaceColor.copy(alpha = 0.92f),
              accent = thermalPalette.coolCurve,
              textStyle = labelSmallStyle,
            )
          }

          // 5. Latest live halo + selected scrub cursor
          val lastPt = points.last()
          drawCircle(
            color = thermalPalette.warmCurve.copy(alpha = 0.25f),
            radius = 7.dp.toPx(),
            center = lastPt,
          )
          drawCircle(
            color = thermalPalette.warmCurve,
            radius = 3.5.dp.toPx(),
            center = lastPt,
          )

          selectedIndex?.let { idx ->
            val selPt = points.getOrNull(idx) ?: return@let
            drawLine(
              color = onSurface.copy(alpha = 0.45f),
              start = Offset(selPt.x, topPad * 0.5f),
              end = Offset(selPt.x, baselineY),
              strokeWidth = 1.4.dp.toPx(),
            )
            drawCircle(color = surfaceColor, radius = 6.5.dp.toPx(), center = selPt)
            drawCircle(color = thermalPalette.warmCurve, radius = 4.dp.toPx(), center = selPt)
          }

          // 6. Clean inline timestamps along bottom edge
          val tickIndices =
            if (!fitAll) {
              if (readings.size <= 3) readings.indices.toList()
              else {
                val step = (readings.size / 4).coerceAtLeast(1)
                (0 until readings.size step step).toList().let { list ->
                  if (list.last() != readings.lastIndex) list + readings.lastIndex else list
                }
              }
            } else {
              emptyList()
            }

          tickIndices.forEach { idx ->
            val timeStr = shortTimeFormat.format(Date(readings[idx].timestampMs))
            val measured = textMeasurer.measure(timeStr, style = labelSmallStyle)
            val tx = (points[idx].x - measured.size.width / 2f).coerceIn(0f, (w - measured.size.width).coerceAtLeast(0f))
            drawText(
              textLayoutResult = measured,
              color = onSurfaceVariant,
              topLeft = Offset(tx, baselineY + 4.dp.toPx()),
            )
          }
        }
      }
    }

    if (fitAll) {
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = timeFormat.format(Date(fitStartMs)),
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
        Text(
          text =
            if (windowHours != null) "-${windowHours / 2}h"
            else timeFormat.format(Date((fitStartMs + fitEndMs) / 2)),
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
        Text(
          text = if (windowHours != null) "Now" else timeFormat.format(Date(fitEndMs)),
          style = MaterialTheme.typography.labelSmall,
          color = onSurfaceVariant,
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      LegendDot(color = thermalPalette.coolCurve, label = "Cool")
      LegendDot(color = thermalPalette.warmCurve, label = "Warm")
      LegendDot(color = thermalPalette.chargingBand, label = "Charging")
      Spacer(modifier = Modifier.weight(1f))
      Text(
        text = if (fitAll) "Drag to scrub" else "Swipe · Tap bar",
        style = MaterialTheme.typography.labelSmall,
        color = onSurfaceVariant,
      )
    }
  }
}

private fun DrawScope.drawExtremaBadge(
  textMeasurer: TextMeasurer,
  label: String,
  anchor: Offset,
  placeAbove: Boolean,
  canvasWidth: Float,
  canvasHeight: Float,
  badgeFill: Color,
  accent: Color,
  textStyle: TextStyle,
) {
  val measured = textMeasurer.measure(label, style = textStyle)
  val padH = 6.dp.toPx()
  val padV = 2.5.dp.toPx()
  val boxW = measured.size.width + padH * 2f
  val boxH = measured.size.height + padV * 2f

  val left = (anchor.x - boxW / 2f).coerceIn(0f, (canvasWidth - boxW).coerceAtLeast(0f))
  val desiredTop =
    if (placeAbove) anchor.y - boxH - 7.dp.toPx()
    else anchor.y + 7.dp.toPx()
  val top = desiredTop.coerceIn(0f, (canvasHeight - boxH).coerceAtLeast(0f))

  drawRoundRect(
    color = badgeFill,
    topLeft = Offset(left, top),
    size = Size(boxW, boxH),
    cornerRadius = CornerRadius(boxH / 2f, boxH / 2f),
  )
  drawRoundRect(
    color = accent.copy(alpha = 0.55f),
    topLeft = Offset(left, top),
    size = Size(boxW, boxH),
    cornerRadius = CornerRadius(boxH / 2f, boxH / 2f),
    style = Stroke(width = 1.dp.toPx()),
  )
  drawText(
    textLayoutResult = measured,
    color = accent,
    topLeft = Offset(left + padH, top + padV),
  )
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
