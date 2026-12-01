package com.example.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.NightThermApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

    val pendingResult = goAsync()
    val app = context.applicationContext as NightThermApplication
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        app.coordinator.restoreAlarmIfSessionActive()
      } finally {
        pendingResult.finish()
      }
    }
  }
}
