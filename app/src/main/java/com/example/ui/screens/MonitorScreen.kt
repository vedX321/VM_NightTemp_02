package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.RecordingSession
import com.example.data.db.TemperatureReading
import com.example.data.db.formatTempValue
import com.example.data.db.formatTempWithUnit
import com.example.data.prefs.UserPreferences
import com.example.sensor.HardwareCapabilities
import com.example.sensor.SensorSource
import com.example.sensor.ThermalSnapshot
import com.example.ui.components.ThermalChart
import com.example.ui.theme.LocalThermalPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonitorScreen(
  preferences: UserPreferences,
  capabilities: HardwareCapabilities,
  liveSnapshot: ThermalSnapshot?,
  activeSession: RecordingSession?,
  nextSampleAtMs: Long?,
  windowReadings: List<TemperatureReading>,
  canScheduleExactAlarms: Boolean,
  onStartSession: () -> Unit,
  onStopSession: () -> Unit,
  onLogNow: () -> Unit,
  onRefreshSnapshot: () -> Unit,
  onIntervalChange: (Int) -> Unit,
  onWindowHoursChange: (Int) -> Unit,
  onChartFitAllChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val thermalPalette = LocalThermalPalette.current
  val isRecording = activeSession != null

  val calibratedC = (liveSnapshot?.rawTempC ?: 24.0f) + preferences.calibrationOffsetC
  val unitLabel = if (preferences.useFahrenheit) "°F" else "°C"

  val minTemp = windowReadings.minOfOrNull { it.calibratedTempC }
  val maxTemp = windowReadings.maxOfOrNull { it.calibratedTempC }
  val avgTemp =
    if (windowReadings.isNotEmpty()) {
      windowReadings.map { it.calibratedTempC }.average().toFloat()
    } else null

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // 1. Live Thermal Hero Card
    item {
      HeroMonitorCard(
        calibratedTempText =
          if (liveSnapshot != null) calibratedC.formatTempValue(preferences.useFahrenheit) else "--.-",
        unitLabel = unitLabel,
        liveSnapshot = liveSnapshot,
        capabilities = capabilities,
        calibrationOffsetC = preferences.calibrationOffsetC,
        activeSession = activeSession,
        nextSampleAtMs = nextSampleAtMs,
        isRecording = isRecording,
        onRefreshSnapshot = onRefreshSnapshot,
        onStartSession = onStartSession,
        onStopSession = onStopSession,
        onLogNow = onLogNow,
      )
    }

    // 2. Last 7+ Hours Interactive Thermal Trend Card
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth().testTag("trend_card"),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "Last ${preferences.chartWindowHours} Hours",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${windowReadings.size} logged samples",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf(7, 12, 24).forEach { hours ->
                FilterChip(
                  selected = preferences.chartWindowHours == hours,
                  onClick = { onWindowHoursChange(hours) },
                  label = { Text("${hours}h", style = MaterialTheme.typography.labelMedium) },
                  modifier = Modifier.testTag("window_${hours}h"),
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Scale:",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilterChip(
              selected = !preferences.chartFitAll,
              onClick = { onChartFitAllChange(false) },
              label = { Text("Normal", style = MaterialTheme.typography.labelMedium) },
              modifier = Modifier.testTag("chart_mode_normal"),
            )
            FilterChip(
              selected = preferences.chartFitAll,
              onClick = { onChartFitAllChange(true) },
              label = { Text("Fit All", style = MaterialTheme.typography.labelMedium) },
              modifier = Modifier.testTag("chart_mode_fit_all"),
            )
          }

          if (minTemp != null && maxTemp != null && avgTemp != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              StatPill(
                label = "MIN",
                value = minTemp.formatTempWithUnit(preferences.useFahrenheit),
                accentColor = thermalPalette.coolCurve,
                modifier = Modifier.weight(1f),
              )
              StatPill(
                label = "AVG",
                value = avgTemp.formatTempWithUnit(preferences.useFahrenheit),
                accentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              StatPill(
                label = "MAX",
                value = maxTemp.formatTempWithUnit(preferences.useFahrenheit),
                accentColor = thermalPalette.warmCurve,
                modifier = Modifier.weight(1f),
              )
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          ThermalChart(
            readings = windowReadings,
            useFahrenheit = preferences.useFahrenheit,
            windowHours = preferences.chartWindowHours,
            fitAll = preferences.chartFitAll,
          )
        }
      }
    }

    // 3. Editable Sampling Interval Card
    item {
      IntervalSelectorCard(
        intervalMinutes = preferences.intervalMinutes,
        canScheduleExactAlarms = canScheduleExactAlarms,
        useExactAlarms = preferences.useExactAlarmsIfPermitted,
        onIntervalChange = onIntervalChange,
      )
    }

    // 4. Hardware Transparency Note
    item {
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Rounded.Sensors,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text =
                if (capabilities.hasAmbientSensor) {
                  "Ambient thermometer detected (${capabilities.ambientSensorName ?: "Hardware"})"
                } else {
                  "Using internal battery thermal sensor"
                },
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                if (capabilities.hasAmbientSensor) {
                  "Your device exposes a dedicated ambient temperature sensor. Leave the phone resting untouched overnight for accurate room readings."
                } else {
                  "This phone has no ambient room sensor, so NightTherm logs the internal battery thermometer at sleep-friendly wakeups. Unplugged idle readings track room temperature within ~1–3 °C; charging intervals are flagged in coral."
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HeroMonitorCard(
  calibratedTempText: String,
  unitLabel: String,
  liveSnapshot: ThermalSnapshot?,
  capabilities: HardwareCapabilities,
  calibrationOffsetC: Float,
  activeSession: RecordingSession?,
  nextSampleAtMs: Long?,
  isRecording: Boolean,
  onRefreshSnapshot: () -> Unit,
  onStartSession: () -> Unit,
  onStopSession: () -> Unit,
  onLogNow: () -> Unit,
) {
  val thermalPalette = LocalThermalPalette.current
  val borderColor by
    animateColorAsState(
      targetValue =
        if (isRecording) thermalPalette.liveIndicator.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
      label = "hero_border",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "pulse")
  val pulseScale by
    infiniteTransition.animateFloat(
      initialValue = 0.9f,
      targetValue = 1.25f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1200),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_scale",
    )

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.2.dp, borderColor),
    modifier = Modifier.fillMaxWidth().testTag("hero_monitor_card"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            Brush.verticalGradient(
              colors =
                listOf(
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                  MaterialTheme.colorScheme.surface,
                ),
            )
          )
          .padding(18.dp)
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Top status strip
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            color =
              if (isRecording) thermalPalette.liveIndicator.copy(alpha = 0.16f)
              else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(50),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(9.dp)
                    .scale(if (isRecording) pulseScale else 1f)
                    .background(
                      color =
                        if (isRecording) thermalPalette.liveIndicator
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      shape = CircleShape,
                    )
              )
              Text(
                text =
                  if (isRecording) "OVERNIGHT ACTIVE · ${activeSession?.intervalMinutes ?: 5}m"
                  else "READY TO LOG",
                style = MaterialTheme.typography.labelMedium,
                color =
                  if (isRecording) thermalPalette.liveIndicator
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          IconButton(
            onClick = onRefreshSnapshot,
            modifier = Modifier.size(48.dp).testTag("refresh_sensor_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "Refresh live sensor reading",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Big temperature readout
        Row(
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = calibratedTempText,
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("live_temp_readout"),
          )
          Text(
            text = unitLabel,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
          )
          Spacer(modifier = Modifier.weight(1f))
          Column(horizontalAlignment = Alignment.End) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Thermostat,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text =
                  liveSnapshot?.source?.displayName
                    ?: if (capabilities.hasAmbientSensor) SensorSource.AMBIENT.displayName
                    else SensorSource.BATTERY.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            if (calibrationOffsetC != 0.0f) {
              Text(
                text =
                  String.format(Locale.US, "Offset %+.1f°C", calibrationOffsetC),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Telemetry status pills
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val isCharging = liveSnapshot?.isCharging == true
          Surface(
            color =
              if (isCharging) MaterialTheme.colorScheme.errorContainer
              else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector =
                  if (isCharging) Icons.Rounded.Bolt else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint =
                  if (isCharging) MaterialTheme.colorScheme.error
                  else thermalPalette.liveIndicator,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = if (isCharging) "Charging heat bias" else "Unplugged · Clean",
                style = MaterialTheme.typography.labelMedium,
                color =
                  if (isCharging) MaterialTheme.colorScheme.onErrorContainer
                  else MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.BatteryChargingFull,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text =
                  "${liveSnapshot?.batteryPercent ?: "--"}% · ${liveSnapshot?.thermalLevel?.label ?: "Nominal"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        if (activeSession != null) {
          val startedText =
            remember(activeSession.startedAtMs) {
              SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(activeSession.startedAtMs))
            }
          val nextText =
            if (nextSampleAtMs != null) {
              SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(nextSampleAtMs))
            } else {
              "Scheduled"
            }
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.NightsStay,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "Started $startedText",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
              Text(
                text = "Next sample: $nextText",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }

        // Primary actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (isRecording) {
            Button(
              onClick = onStopSession,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.error,
                  contentColor = MaterialTheme.colorScheme.onError,
                ),
              modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("stop_session_button"),
            ) {
              Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Stop & Save", style = MaterialTheme.typography.labelLarge)
            }
          } else {
            Button(
              onClick = onStartSession,
              modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("start_session_button"),
            ) {
              Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text("Start Overnight Log", style = MaterialTheme.typography.labelLarge)
            }
          }

          FilledTonalButton(
            onClick = onLogNow,
            modifier = Modifier.heightIn(min = 50.dp).testTag("log_now_button"),
          ) {
            Text("Log Now", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntervalSelectorCard(
  intervalMinutes: Int,
  canScheduleExactAlarms: Boolean,
  useExactAlarms: Boolean,
  onIntervalChange: (Int) -> Unit,
) {
  var sliderValue by remember(intervalMinutes) { mutableFloatStateOf(intervalMinutes.toFloat()) }

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
    modifier = Modifier.fillMaxWidth().testTag("interval_selector_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Timer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "Sampling Interval",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(10.dp),
        ) {
          Text(
            text = "Every $intervalMinutes min",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).testTag("interval_badge"),
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(1, 5, 10, 15, 30, 60).forEach { preset ->
          FilterChip(
            selected = intervalMinutes == preset,
            onClick = { onIntervalChange(preset) },
            label = { Text("${preset}m", style = MaterialTheme.typography.labelMedium) },
            modifier = Modifier.testTag("interval_preset_${preset}m"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilledTonalIconButton(
          onClick = { if (intervalMinutes > 1) onIntervalChange(intervalMinutes - 1) },
          enabled = intervalMinutes > 1,
          modifier = Modifier.size(48.dp).testTag("interval_minus_button"),
        ) {
          Icon(Icons.Rounded.Remove, contentDescription = "Decrease sampling interval")
        }

        Slider(
          value = sliderValue,
          onValueChange = { sliderValue = it },
          onValueChangeFinished = {
            onIntervalChange(sliderValue.roundToInt().coerceIn(1, 60))
          },
          valueRange = 1f..60f,
          modifier = Modifier.weight(1f).testTag("interval_slider"),
        )

        FilledTonalIconButton(
          onClick = { if (intervalMinutes < 60) onIntervalChange(intervalMinutes + 1) },
          enabled = intervalMinutes < 60,
          modifier = Modifier.size(48.dp).testTag("interval_plus_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = "Increase sampling interval")
        }
      }

      Text(
        text =
          if (intervalMinutes < 10 && (!useExactAlarms || !canScheduleExactAlarms)) {
            "Uses zero-permission Doze-aware wakeups. During deep overnight sleep, Android may batch alarms under 9m unless Exact Alarms are enabled in Settings."
          } else {
            "Wakes briefly only to log 1 compact row (~96 bytes), refreshes your widget, and returns immediately to sleep."
          },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun StatPill(
  label: String,
  value: String,
  accentColor: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    shape = RoundedCornerShape(12.dp),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.Start,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelLarge,
        color = accentColor,
      )
    }
  }
}
