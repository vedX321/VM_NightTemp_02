package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.formatTempWithUnit
import com.example.data.prefs.UserPreferences
import com.example.sensor.HardwareCapabilities
import com.example.sensor.ThermalSnapshot
import com.example.widget.NightThermWidgetReceiver
import java.util.Locale

@Composable
fun SettingsScreen(
  preferences: UserPreferences,
  capabilities: HardwareCapabilities,
  liveSnapshot: ThermalSnapshot?,
  canScheduleExactAlarms: Boolean,
  onToggleDarkMode: () -> Unit,
  onSetUseFahrenheit: (Boolean) -> Unit,
  onSetCalibrationOffsetC: (Float) -> Unit,
  onSetUseExactAlarms: (Boolean) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // 1. Appearance & Units
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Display & Units", style = MaterialTheme.typography.titleLarge)
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Bedside Dark Mode", style = MaterialTheme.typography.titleMedium)
              Text(
                text = if (preferences.isDarkMode) "Low-glare dark theme active" else "Daylight slate theme active",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = preferences.isDarkMode,
              onCheckedChange = { onToggleDarkMode() },
              modifier = Modifier.testTag("settings_dark_mode_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Use Fahrenheit (°F)", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Display temperatures in ${if (preferences.useFahrenheit) "°F" else "°C"} across charts and widget",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = preferences.useFahrenheit,
              onCheckedChange = onSetUseFahrenheit,
              modifier = Modifier.testTag("settings_fahrenheit_switch"),
            )
          }
        }
      }
    }

    // 2. Calibration Offset
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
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
              Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Text("Calibration Offset", style = MaterialTheme.typography.titleLarge)
            }
            if (preferences.calibrationOffsetC != 0.0f) {
              TextButton(onClick = { onSetCalibrationOffsetC(0.0f) }) { Text("Reset") }
            }
          }

          Text(
            text =
              "Apply a small offset (e.g., -1.5 °C) if you compare your idle phone's battery sensor against a bedside room thermometer.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilledTonalIconButton(
              onClick = { onSetCalibrationOffsetC(preferences.calibrationOffsetC - 0.1f) },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Rounded.Remove, contentDescription = "Decrease calibration offset")
            }

            Slider(
              value = preferences.calibrationOffsetC,
              onValueChange = onSetCalibrationOffsetC,
              valueRange = -5.0f..5.0f,
              modifier = Modifier.weight(1f).testTag("calibration_slider"),
            )

            FilledTonalIconButton(
              onClick = { onSetCalibrationOffsetC(preferences.calibrationOffsetC + 0.1f) },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Increase calibration offset")
            }
          }

          val raw = liveSnapshot?.rawTempC
          Text(
            text =
              if (raw != null) {
                String.format(
                  Locale.US,
                  "Offset %+.1f °C · Raw %s → Calibrated %s",
                  preferences.calibrationOffsetC,
                  raw.formatTempWithUnit(preferences.useFahrenheit),
                  (raw + preferences.calibrationOffsetC).formatTempWithUnit(preferences.useFahrenheit),
                )
              } else {
                String.format(Locale.US, "Offset %+.1f °C", preferences.calibrationOffsetC)
              },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    // 3. Home Screen Widget Card
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Home Screen Widget", style = MaterialTheme.typography.titleLarge)
          }

          Text(
            text =
              "Pin the NightTherm widget to see your latest temperature, 7-hour sparkline, and Start/Log Now buttons with zero extra background polling.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          FilledTonalButton(
            onClick = {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(AppWidgetManager::class.java)
                val provider = ComponentName(context, NightThermWidgetReceiver::class.java)
                if (mgr != null && mgr.isRequestPinAppWidgetSupported) {
                  mgr.requestPinAppWidget(provider, null, null)
                } else {
                  onShowMessage("Long-press your home screen and add NightTherm from Widgets")
                }
              } else {
                onShowMessage("Long-press your home screen and add NightTherm from Widgets")
              }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pin_widget_button"),
          ) {
            Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add Widget to Home Screen")
          }
        }
      }
    }

    // 4. Doze Timing & Hardware Diagnostics
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text("Overnight Timing & Hardware", style = MaterialTheme.typography.titleLarge)
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("High-Precision Doze Alarms", style = MaterialTheme.typography.titleMedium)
              Text(
                text =
                  if (canScheduleExactAlarms) "Permitted — exact interval wakeups in deep Doze"
                  else "Optional — falls back to low-power inexact Doze wakeups",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = preferences.useExactAlarmsIfPermitted,
              onCheckedChange = onSetUseExactAlarms,
              modifier = Modifier.testTag("settings_exact_alarm_switch"),
            )
          }

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canScheduleExactAlarms) {
            OutlinedButton(
              onClick = {
                val intent =
                  Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:${context.packageName}")
                  }
                runCatching { context.startActivity(intent) }.onFailure {
                  onShowMessage("Open System Settings → Apps → NightTherm → Alarms & reminders")
                }
              },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
              Text("Allow Exact Alarms in Settings")
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Memory,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text =
                "Ambient sensor: ${if (capabilities.hasAmbientSensor) "Yes" else "No"} · Battery sensor: ${if (capabilities.hasBatterySensor) "Active" else "Unavailable"} · Thermal API: ${if (capabilities.supportsThermalStatus) "Supported" else "Legacy"}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
