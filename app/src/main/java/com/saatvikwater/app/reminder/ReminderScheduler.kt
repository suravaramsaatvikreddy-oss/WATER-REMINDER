package com.saatvikwater.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.saatvikwater.app.data.PreferencesRepository

object ReminderScheduler {
    suspend fun applySaved(context: Context, reschedule: Boolean = false) {
        val app = context.applicationContext
        val settings = PreferencesRepository.get(app).snapshot()
        if (!settings.remindersEnabled) {
            cancel(app)
            return
        }
        val now = System.currentTimeMillis()
        if (!reschedule && settings.nextAtMillis > now + 5_000L) {
            setExact(app, settings.nextAtMillis, settings.nextIsSnooze)
            return
        }
        val triggerAt = HydrationSchedule.nextTriggerMillis(
            now,
            settings.intervalMinutes,
            settings.activeStartMinutes,
            settings.activeEndMinutes,
        )
        setExact(app, triggerAt, snooze = false)
    }

    suspend fun snooze(context: Context, minutes: Int = 10) {
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        setExact(context.applicationContext, triggerAt, snooze = true)
    }

    suspend fun cancel(context: Context) {
        val app = context.applicationContext
        val alarmManager = app.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(alarmPendingIntent(app, snooze = false))
        PreferencesRepository.get(app).setNext(0L, false)
    }

    private suspend fun setExact(context: Context, triggerAt: Long, snooze: Boolean) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = alarmPendingIntent(context, snooze)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
        PreferencesRepository.get(context).setNext(triggerAt, snooze)
    }

    private fun alarmPendingIntent(context: Context, snooze: Boolean): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ReminderContract.ACTION_ALARM
            putExtra(ReminderContract.EXTRA_SNOOZE, snooze)
        }
        return PendingIntent.getBroadcast(
            context,
            ReminderContract.REQ_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
