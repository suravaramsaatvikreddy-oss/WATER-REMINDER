package com.saatvik.water.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.saatvik.water.data.SettingsRepository
import com.saatvik.water.scheduler.ReminderScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Re-arms the alarm after reboot, app update, or when exact-alarm permission changes. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" -> {
                val prefs = runBlocking { SettingsRepository(context).prefs.first() }
                if (prefs.remindersEnabled) {
                    ReminderScheduler.scheduleNext(context, prefs)
                }
            }
        }
    }
}
