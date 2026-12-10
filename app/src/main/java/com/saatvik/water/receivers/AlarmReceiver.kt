package com.saatvik.water.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.saatvik.water.data.SettingsRepository
import com.saatvik.water.scheduler.ReminderScheduler
import com.saatvik.water.service.VoiceService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_REMINDER) return

        val prefs = runBlocking { SettingsRepository(context).prefs.first() }
        if (!prefs.remindersEnabled) return

        // Keep the chain alive even if the user never answers this popup.
        ReminderScheduler.scheduleNext(context, prefs)

        // Never wake Saatvik up during quiet hours (e.g. a snooze that crossed the boundary).
        if (!ReminderScheduler.isNowWithinActiveHours(prefs)) return

        VoiceService.start(context)
    }
}
