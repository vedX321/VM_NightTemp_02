package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.SessionWithStats
import com.example.data.db.formatTempWithUnit
import com.example.ui.SessionDetailState
import com.example.ui.components.ThermalChart
import com.example.ui.theme.LocalThermalPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
  sessions: List<SessionWithStats>,
  totalReadingCount: Int,
  estimatedStorageKb: Double,
  useFahrenheit: Boolean,
  chartFitAll: Boolean,
  inspectedDetail: SessionDetailState?,
  onOpenSession: (Long) -> Unit,
  onCloseSession: () -> Unit,
  onChartFitAllChange: (Boolean) -> Unit,
  onSaveSessionCsv: (Long) -> Unit,
  onShareSessionCsv: (Long) -> Unit,
  onDeleteSession: (Long) -> Unit,
  onSaveAllCsv: () -> Unit,
  onShareAllCsv: () -> Unit,
  onClearAllHistory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showClearConfirm by remember { mutableStateOf(false) }

  if (inspectedDetail != null) {
    BackHandler(onBack = onCloseSession)
    SessionDetailView(
      detail = inspectedDetail,
      useFahrenheit = useFahrenheit,
      chartFitAll = chartFitAll,
      onChartFitAllChange = onChartFitAllChange,
      onBack = onCloseSession,
      onSaveCsv = { onSaveSessionCsv(inspectedDetail.session.id) },
      onShareCsv = { onShareSessionCsv(inspectedDetail.session.id) },
      onDelete = { onDeleteSession(inspectedDetail.session.id) },
      modifier = modifier,
    )
    return
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text("Clear all overnight logs?") },
      text = {
        Text("This permanently deletes all saved sessions and $totalReadingCount temperature samples from local storage.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            showClearConfirm = false
            onClearAllHistory()
          }
        ) {
          Text("Clear All", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
      },
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Storage Footprint & Global CSV Export Card
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth().testTag("storage_footprint_card"),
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
                imageVector = Icons.Rounded.FolderZip,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
              )
              Text(
                text = "Local Storage",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(10.dp),
            ) {
              Text(
                text = String.format(Locale.US, "%.1f KB", estimatedStorageKb),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }

          Text(
            text = "${sessions.size} sessions · $totalReadingCount compact rows stored locally on device.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = onSaveAllCsv,
              enabled = totalReadingCount > 0,
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_all_csv_button"),
            ) {
              Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Export All CSV", style = MaterialTheme.typography.labelLarge)
            }

            FilledTonalButton(
              onClick = onShareAllCsv,
              enabled = totalReadingCount > 0,
              modifier = Modifier.heightIn(min = 48.dp).testTag("share_all_csv_button"),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = "Share all logs as CSV", modifier = Modifier.size(18.dp))
            }

            if (sessions.isNotEmpty()) {
              IconButton(
                onClick = { showClearConfirm = true },
                modifier = Modifier.size(48.dp).testTag("clear_all_history_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteOutline,
                  contentDescription = "Clear all history",
                  tint = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }
    }

    if (sessions.isEmpty()) {
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          shape = MaterialTheme.shapes.large,
          modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("history_empty_state"),
        ) {
          Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.NightsStay,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text = "No overnight logs yet",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Start a recording session on the Monitor tab or tap Log Now to save your first temperature log.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(sessions, key = { it.session.id }) { item ->
        SessionCard(
          item = item,
          useFahrenheit = useFahrenheit,
          onOpen = { onOpenSession(item.session.id) },
          onSaveCsv = { onSaveSessionCsv(item.session.id) },
          onShareCsv = { onShareSessionCsv(item.session.id) },
          onDelete = { onDeleteSession(item.session.id) },
        )
      }
    }
  }
}

@Composable
private fun SessionCard(
  item: SessionWithStats,
  useFahrenheit: Boolean,
  onOpen: () -> Unit,
  onSaveCsv: () -> Unit,
  onShareCsv: () -> Unit,
  onDelete: () -> Unit,
) {
  val thermalPalette = LocalThermalPalette.current
  val session = item.session
  val durationText =
    remember(session.startedAtMs, session.endedAtMs, session.isActive) {
      val end = session.endedAtMs ?: System.currentTimeMillis()
      val mins = ((end - session.startedAtMs) / 60_000L).coerceAtLeast(0L)
      val h = mins / 60
      val m = mins % 60
      if (session.isActive) "Active · ${h}h ${m}m"
      else if (h > 0) "${h}h ${m}m"
      else "${m}m"
    }

  Card(
    onClick = onOpen,
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
    modifier = Modifier.fillMaxWidth().testTag("session_card_${session.id}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = session.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${item.sampleCount} samples · $durationText · ${session.intervalMinutes}m cadence",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (session.isActive) {
          Surface(
            color = thermalPalette.liveIndicator.copy(alpha = 0.16f),
            shape = RoundedCornerShape(50),
          ) {
            Text(
              text = "LIVE",
              style = MaterialTheme.typography.labelSmall,
              color = thermalPalette.liveIndicator,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Min ${item.minTempC?.formatTempWithUnit(useFahrenheit) ?: "--"}",
          style = MaterialTheme.typography.labelMedium,
          color = thermalPalette.coolCurve,
        )
        Text(
          text = "Avg ${item.avgTempC?.formatTempWithUnit(useFahrenheit) ?: "--"}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Max ${item.maxTempC?.formatTempWithUnit(useFahrenheit) ?: "--"}",
          style = MaterialTheme.typography.labelMedium,
          color = thermalPalette.warmCurve,
        )
      }

      if (item.chargingSamples > 0) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Bolt,
            contentDescription = null,
            tint = thermalPalette.chargingBand,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "${item.chargingSamples} samples recorded while charging",
            style = MaterialTheme.typography.labelSmall,
            color = thermalPalette.chargingBand,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = onSaveCsv,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_session_csv_${session.id}"),
        ) {
          Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Save CSV", style = MaterialTheme.typography.labelLarge)
        }
        IconButton(
          onClick = onShareCsv,
          modifier = Modifier.size(48.dp).testTag("share_session_csv_${session.id}"),
        ) {
          Icon(Icons.Rounded.Share, contentDescription = "Share session CSV")
        }
        IconButton(
          onClick = onDelete,
          modifier = Modifier.size(48.dp).testTag("delete_session_${session.id}"),
        ) {
          Icon(
            Icons.Rounded.DeleteOutline,
            contentDescription = "Delete session",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }
}

@Composable
private fun SessionDetailView(
  detail: SessionDetailState,
  useFahrenheit: Boolean,
  chartFitAll: Boolean,
  onChartFitAllChange: (Boolean) -> Unit,
  onBack: () -> Unit,
  onSaveCsv: () -> Unit,
  onShareCsv: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val dateFormat = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("session_detail_back"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back to history",
            )
          }
          Column {
            Text(
              text = detail.session.title,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "${detail.readings.size} samples · ${detail.session.intervalMinutes}m cadence",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(
          onClick = onDelete,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete session",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    }

    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Session Thermal Curve",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              androidx.compose.material3.FilterChip(
                selected = !chartFitAll,
                onClick = { onChartFitAllChange(false) },
                label = { Text("Normal", style = MaterialTheme.typography.labelSmall) },
              )
              androidx.compose.material3.FilterChip(
                selected = chartFitAll,
                onClick = { onChartFitAllChange(true) },
                label = { Text("Fit All", style = MaterialTheme.typography.labelSmall) },
              )
            }
          }
          Spacer(modifier = Modifier.height(12.dp))
          ThermalChart(
            readings = detail.readings,
            useFahrenheit = useFahrenheit,
            windowHours = null,
            fitAll = chartFitAll,
          )
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onSaveCsv,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Save CSV")
        }
        FilledTonalButton(
          onClick = onShareCsv,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Share CSV")
        }
      }
    }

    items(detail.readings.asReversed(), key = { it.id }) { reading ->
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = dateFormat.format(Date(reading.timestampMs)),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                "${reading.source} · ${reading.batteryPercent}%${if (reading.isCharging) " · Charging" else ""}",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (reading.isCharging) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = reading.calibratedTempC.formatTempWithUnit(useFahrenheit),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}
