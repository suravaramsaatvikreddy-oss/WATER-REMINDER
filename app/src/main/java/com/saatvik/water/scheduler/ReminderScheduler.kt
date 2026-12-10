package com.saatvik.water.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.saatvik.water.data.WaterPrefs
import com.saatvik.water.receivers.AlarmReceiver
import java.util.Calendar

object ReminderScheduler {

    const val ACTION_REMINDER = "com.saatvik.water.action.REMINDER"
    const val SNOOZE_MINUTES = 10
    private const val REQUEST_CODE = 4242

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).setAction(ACTION_REMINDER)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Schedules the next regular reminder (interval later, pushed into active hours). */
    fun scheduleNext(context: Context, prefs: WaterPrefs): Long {
        val trigger = computeNextTrigger(System.currentTimeMillis(), prefs)
        scheduleAt(context, trigger)
        return trigger
    }

    /** Re-triggers in [SNOOZE_MINUTES] minutes. Replaces any pending alarm. */
    fun scheduleSnooze(context: Context) {
        scheduleAt(context, System.currentTimeMillis() + SNOOZE_MINUTES * 60_000L)
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.cancel(pendingIntent(context))
    }

    private fun scheduleAt(context: Context, triggerAtMillis: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(context)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    fun computeNextTrigger(nowMillis: Long, prefs: WaterPrefs): Long {
        val candidate = nowMillis + prefs.intervalMinutes * 60_000L
        val cal = Calendar.getInstance().apply { timeInMillis = candidate }
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        if (isWithinActiveHours(minuteOfDay, prefs.activeStartMinutes, prefs.activeEndMinutes)) {
            return candidate
        }
        // Quiet hours: jump to the next time the active window opens.
        val start = Calendar.getInstance().apply {
            timeInMillis = candidate
            set(Calendar.HOUR_OF_DAY, prefs.activeStartMinutes / 60)
            set(Calendar.MINUTE, prefs.activeStartMinutes % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (start.timeInMillis <= candidate) start.add(Calendar.DAY_OF_YEAR, 1)
        return start.timeInMillis
    }

    /** Supports windows that cross midnight (e.g. 22:00 -> 06:00). */
    fun isWithinActiveHours(minuteOfDay: Int, start: Int, end: Int): Boolean = when {
        start == end -> true
        start < end -> minuteOfDay in start until end
        else -> minuteOfDay >= start || minuteOfDay < end
    }

    fun isNowWithinActiveHours(prefs: WaterPrefs): Boolean {
        val cal = Calendar.getInstance()
        val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return isWithinActiveHours(minute, prefs.activeStartMinutes, prefs.activeEndMinutes)
    }
}
