package com.saatvikwater.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.saatvikwater.app.data.GLASS_ML
import com.saatvikwater.app.data.PreferencesRepository
import com.saatvikwater.app.voice.VoiceService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext
        val action = intent?.action
        val fromSnooze = intent?.getBooleanExtra(ReminderContract.EXTRA_SNOOZE, false) == true
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (action) {
                    ReminderContract.ACTION_DRANK -> drank(app)
                    ReminderContract.ACTION_SNOOZE -> snooze(app)
                    else -> alarm(app, fromSnooze)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun alarm(context: Context, fromSnooze: Boolean) {
        val repo = PreferencesRepository.get(context)
        val settings = repo.snapshot()
        if (!settings.remindersEnabled && !fromSnooze) {
            ReminderScheduler.cancel(context)
            return
        }
        val now = System.currentTimeMillis()
        val insideHours = HydrationSchedule.isWithinActive(
            now,
            settings.activeStartMinutes,
            settings.activeEndMinutes,
        )
        if (!fromSnooze && !insideHours) {
            if (settings.remindersEnabled) ReminderScheduler.applySaved(context, reschedule = true)
            return
        }
        if (settings.remindersEnabled) {
            ReminderScheduler.applySaved(context, reschedule = true)
        }
        withContext(Dispatchers.Main) {
            VoiceService.start(context, settings.phraseOrDefault(), settings.repeatVoice)
            PopupLauncher.open(context)
        }
    }

    private suspend fun drank(context: Context) {
        PreferencesRepository.get(context).addIntake(GLASS_ML)
        withContext(Dispatchers.Main) {
            VoiceService.stop(context)
            closePopup(context)
        }
        ReminderScheduler.applySaved(context, reschedule = true)
    }

    private suspend fun snooze(context: Context) {
        withContext(Dispatchers.Main) {
            VoiceService.stop(context)
            closePopup(context)
        }
        ReminderScheduler.snooze(context, 10)
    }

    private fun closePopup(context: Context) {
        context.sendBroadcast(
            Intent(ReminderContract.ACTION_CLOSE_POPUP).setPackage(context.packageName),
        )
    }
}
