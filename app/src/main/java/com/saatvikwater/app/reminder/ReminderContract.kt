package com.saatvikwater.app.reminder

object ReminderContract {
    const val ACTION_ALARM = "com.saatvikwater.app.action.ALARM"
    const val ACTION_DRANK = "com.saatvikwater.app.action.DRANK"
    const val ACTION_SNOOZE = "com.saatvikwater.app.action.SNOOZE"
    const val ACTION_CLOSE_POPUP = "com.saatvikwater.app.action.CLOSE_POPUP"
    const val EXTRA_SNOOZE = "extra_snooze"

    const val REQ_ALARM = 1001
    const val REQ_POPUP = 2001
    const val REQ_DRANK = 3002
    const val REQ_SNOOZE = 3003
    const val NOTIF_ID = 42
    const val CHANNEL_ID = "saatvik_hydrate_alarm"
}
