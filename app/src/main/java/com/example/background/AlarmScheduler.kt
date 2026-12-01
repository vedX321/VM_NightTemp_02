package com.example.background

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock

class AlarmScheduler(private val context: Context) {

  private val alarmManager: AlarmManager? =
    context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

  fun canUseExactAlarms(): Boolean {
    val mgr = alarmManager ?: return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      mgr.canScheduleExactAlarms()
    } else {
      true
    }
  }

  fun scheduleNextSample(intervalMinutes: Int, preferExact: Boolean): Long {
    val mgr = alarmManager ?: return 0L
    val clampedMinutes = intervalMinutes.coerceIn(1, 60)
    val delayMs = clampedMinutes * 60_000L
    val triggerElapsed = SystemClock.elapsedRealtime() + delayMs
    val pendingIntent = buildSamplePendingIntent()

    mgr.cancel(pendingIntent)

    if (preferExact && canUseExactAlarms()) {
      try {
        mgr.setExactAndAllowWhileIdle(
          AlarmManager.ELAPSED_REALTIME_WAKEUP,
          triggerElapsed,
          pendingIntent,
        )
      } catch (_: SecurityException) {
        mgr.setAndAllowWhileIdle(
          AlarmManager.ELAPSED_REALTIME_WAKEUP,
          triggerElapsed,
          pendingIntent,
        )
      }
    } else {
      mgr.setAndAllowWhileIdle(
        AlarmManager.ELAPSED_REALTIME_WAKEUP,
        triggerElapsed,
        pendingIntent,
      )
    }

    setBootReceiverEnabled(true)
    return System.currentTimeMillis() + delayMs
  }

  fun cancelScheduledSample() {
    alarmManager?.cancel(buildSamplePendingIntent())
    setBootReceiverEnabled(false)
  }

  private fun buildSamplePendingIntent(): PendingIntent {
    val intent =
      Intent(context, SampleAlarmReceiver::class.java).apply {
        action = ACTION_SAMPLE_TEMPERATURE
      }
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    return PendingIntent.getBroadcast(context, REQUEST_CODE_SAMPLE, intent, flags)
  }

  private fun setBootReceiverEnabled(enabled: Boolean) {
    val receiver = ComponentName(context, BootReceiver::class.java)
    val state =
      if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
      else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    context.packageManager.setComponentEnabledSetting(
      receiver,
      state,
      PackageManager.DONT_KILL_APP,
    )
  }

  companion object {
    const val ACTION_SAMPLE_TEMPERATURE = "com.example.nighttherm.ACTION_SAMPLE_TEMPERATURE"
    private const val REQUEST_CODE_SAMPLE = 4107
  }
}
