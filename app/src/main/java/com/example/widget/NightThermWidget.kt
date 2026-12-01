package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.NightThermApplication
import com.example.data.db.TemperatureReading
import com.example.data.db.formatTempWithUnit
import com.example.sensor.SensorSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class WidgetUiData(
  val currentTempText: String,
  val range7hText: String,
  val sourceText: String,
  val statusText: String,
  val isRecording: Boolean,
  val isCharging: Boolean,
  val isDarkMode: Boolean,
  val chartFitAll: Boolean,
  val sparklineBitmap: Bitmap,
)

class NightThermWidget : GlanceAppWidget() {

  override val sizeMode: SizeMode = SizeMode.Single

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val uiData = loadWidgetData(context)

    provideContent {
      val prefs = currentState<Preferences>()
      val revision = prefs[NightThermWidgetUpdater.KEY_REVISION] ?: 0
      WidgetContent(data = uiData, revision = revision)
    }
  }

  private suspend fun loadWidgetData(context: Context): WidgetUiData =
    withContext(Dispatchers.IO) {
      val app = context.applicationContext as NightThermApplication
      val repo = app.repository
      val prefs = repo.preferences.getOnce()
      val activeSession = repo.getActiveSessionOnce()
      val now = System.currentTimeMillis()
      val readings7h: List<TemperatureReading> = repo.getReadingsSinceOnce(now - 7L * 3_600_000L)
      val latestReading = readings7h.lastOrNull() ?: repo.getLatestReadingOnce()

      val currentCalibratedC: Float
      val sourceCode: String
      val isCharging: Boolean

      if (latestReading != null && now - latestReading.timestampMs < 20 * 60_000L) {
        currentCalibratedC = latestReading.calibratedTempC
        sourceCode = latestReading.source
        isCharging = latestReading.isCharging
      } else {
        val snap = repo.readLiveSnapshot()
        currentCalibratedC = snap.rawTempC + prefs.calibrationOffsetC
        sourceCode = snap.source.code
        isCharging = snap.isCharging
      }

      val currentTempText = currentCalibratedC.formatTempWithUnit(prefs.useFahrenheit)
      val min7h = readings7h.minOfOrNull { it.calibratedTempC }
      val max7h = readings7h.maxOfOrNull { it.calibratedTempC }
      val range7hText =
        if (min7h != null && max7h != null) {
          val modeTag = if (prefs.chartFitAll) "7h Fit" else "Recent"
          "$modeTag: ${min7h.formatTempWithUnit(prefs.useFahrenheit)} – ${max7h.formatTempWithUnit(prefs.useFahrenheit)}"
        } else {
          "7h: No logged samples yet"
        }

      val sourceLabel =
        if (sourceCode == SensorSource.AMBIENT.code) "Ambient" else "Battery"
      val statusText =
        if (activeSession != null) {
          "LIVE · ${prefs.intervalMinutes}m"
        } else {
          "IDLE · ${prefs.intervalMinutes}m"
        }

      val sparkline =
        withContext(Dispatchers.Default) {
          SparklineBitmapRenderer.render7HourSparkline(
            readings = readings7h,
            nowMs = now,
            useFahrenheit = prefs.useFahrenheit,
            isDarkMode = prefs.isDarkMode,
            fitAll = prefs.chartFitAll,
          )
        }

      WidgetUiData(
        currentTempText = currentTempText,
        range7hText = range7hText,
        sourceText = sourceLabel,
        statusText = statusText,
        isRecording = activeSession != null,
        isCharging = isCharging,
        isDarkMode = prefs.isDarkMode,
        chartFitAll = prefs.chartFitAll,
        sparklineBitmap = sparkline,
      )
    }

  @Suppress("UNUSED_PARAMETER")
  @Composable
  private fun WidgetContent(data: WidgetUiData, revision: Int) {
    val bgColor = if (data.isDarkMode) Color(0xFF0E141B) else Color(0xFFF6F8FB)
    val cardColor = if (data.isDarkMode) Color(0xFF17212C) else Color(0xFFFFFFFF)
    val inkPrimary = if (data.isDarkMode) Color(0xFFE6EDF5) else Color(0xFF121A24)
    val inkMuted = if (data.isDarkMode) Color(0xFF93A4B8) else Color(0xFF54657A)
    val accent = if (data.isDarkMode) Color(0xFFF5A623) else Color(0xFF1E4E79)
    val coolAccent = if (data.isDarkMode) Color(0xFF56CCF2) else Color(0xFF1E4E79)
    val liveGreen = if (data.isDarkMode) Color(0xFF4ADE80) else Color(0xFF15803D)
    val chargeCoral = if (data.isDarkMode) Color(0xFFF27474) else Color(0xFFDC2626)

    val rootModifier =
      GlanceModifier.fillMaxSize()
        .background(ColorProvider(bgColor))
        .let { mod ->
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            mod.cornerRadius(android.R.dimen.system_app_widget_background_radius)
          } else {
            mod.cornerRadius(16.dp)
          }
        }
        .clickable(actionStartActivity<MainActivity>())
        .padding(12.dp)

    Column(modifier = rootModifier, verticalAlignment = Alignment.Vertical.Top) {
      Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically,
      ) {
        Text(
          text = "NightTherm V2",
          style = TextStyle(color = ColorProvider(inkPrimary), fontSize = 13.sp, fontWeight = FontWeight.Bold),
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        Box(
          modifier =
            GlanceModifier.background(ColorProvider(cardColor))
              .cornerRadius(8.dp)
              .clickable(actionRunCallback<ToggleWidgetChartModeAction>())
              .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
          Text(
            text = if (data.chartFitAll) "Fit All" else "Normal",
            style =
              TextStyle(
                color = ColorProvider(coolAccent),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
              ),
          )
        }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
          text = data.statusText,
          style =
            TextStyle(
              color = ColorProvider(if (data.isRecording) liveGreen else inkMuted),
              fontSize = 11.sp,
              fontWeight = FontWeight.Medium,
            ),
        )
      }

      Spacer(modifier = GlanceModifier.height(6.dp))

      Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically,
      ) {
        Column {
          Text(
            text = data.currentTempText,
            style = TextStyle(color = ColorProvider(accent), fontSize = 24.sp, fontWeight = FontWeight.Bold),
          )
          Text(
            text =
              if (data.isCharging) "${data.sourceText} · Charging bias"
              else "${data.sourceText} · Idle",
            style =
              TextStyle(
                color = ColorProvider(if (data.isCharging) chargeCoral else inkMuted),
                fontSize = 11.sp,
              ),
          )
        }
        Spacer(modifier = GlanceModifier.width(10.dp))
        Box(
          modifier =
            GlanceModifier.defaultWeight()
              .background(ColorProvider(cardColor))
              .cornerRadius(10.dp)
              .padding(horizontal = 6.dp, vertical = 4.dp),
          contentAlignment = Alignment.Center,
        ) {
          Image(
            provider = ImageProvider(data.sparklineBitmap),
            contentDescription = "Last 7 hours temperature sparkline",
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxWidth().height(46.dp),
          )
        }
      }

      Spacer(modifier = GlanceModifier.height(4.dp))

      Text(
        text = data.range7hText,
        style = TextStyle(color = ColorProvider(inkMuted), fontSize = 11.sp),
      )

      Spacer(modifier = GlanceModifier.height(6.dp))

      Row(modifier = GlanceModifier.fillMaxWidth()) {
        Button(
          text = "Log Now",
          onClick = actionRunCallback<LogNowWidgetAction>(),
          colors =
            ButtonDefaults.buttonColors(
              backgroundColor = ColorProvider(cardColor),
              contentColor = ColorProvider(inkPrimary),
            ),
          modifier = GlanceModifier.defaultWeight().height(34.dp),
        )
        Spacer(modifier = GlanceModifier.width(8.dp))
        Button(
          text = if (data.isRecording) "Stop" else "Start",
          onClick = actionRunCallback<ToggleSessionWidgetAction>(),
          colors =
            ButtonDefaults.buttonColors(
              backgroundColor = ColorProvider(accent),
              contentColor = ColorProvider(if (data.isDarkMode) Color(0xFF0B0F14) else Color.White),
            ),
          modifier = GlanceModifier.defaultWeight().height(34.dp),
        )
      }
    }
  }
}
