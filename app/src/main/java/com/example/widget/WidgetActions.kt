package com.example.widget

import android.content.Context
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import com.example.NightThermApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object NightThermWidgetUpdater {
  val KEY_REVISION = intPreferencesKey("widget_revision")

  suspend fun refreshAll(context: Context) {
    withContext(Dispatchers.Main.immediate) {
      val appContext = context.applicationContext
      val manager = GlanceAppWidgetManager(appContext)
      val widget = NightThermWidget()
      val ids = manager.getGlanceIds(NightThermWidget::class.java)
      for (glanceId in ids) {
        updateAppWidgetState(appContext, glanceId) { prefs ->
          prefs[KEY_REVISION] = (prefs[KEY_REVISION] ?: 0) + 1
        }
        widget.update(appContext, glanceId)
      }
    }
  }
}

class LogNowWidgetAction : ActionCallback {
  override suspend fun onAction(
    context: Context,
    glanceId: GlanceId,
    parameters: ActionParameters,
  ) {
    val app = context.applicationContext as NightThermApplication
    withContext(Dispatchers.IO) {
      app.coordinator.captureManualSample()
    }
  }
}

class ToggleSessionWidgetAction : ActionCallback {
  override suspend fun onAction(
    context: Context,
    glanceId: GlanceId,
    parameters: ActionParameters,
  ) {
    val app = context.applicationContext as NightThermApplication
    withContext(Dispatchers.IO) {
      app.coordinator.toggleActiveSession()
    }
  }
}

class ToggleWidgetChartModeAction : ActionCallback {
  override suspend fun onAction(
    context: Context,
    glanceId: GlanceId,
    parameters: ActionParameters,
  ) {
    val app = context.applicationContext as NightThermApplication
    withContext(Dispatchers.IO) {
      val current = app.repository.preferences.getOnce()
      app.repository.preferences.setChartFitAll(!current.chartFitAll)
      NightThermWidgetUpdater.refreshAll(context)
    }
  }
}
