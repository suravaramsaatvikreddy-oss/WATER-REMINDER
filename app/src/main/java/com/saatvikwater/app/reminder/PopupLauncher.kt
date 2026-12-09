package com.saatvikwater.app.reminder

import android.content.Context
import android.content.Intent

object PopupLauncher {
    fun open(context: Context) {
        val launch = Intent(context, ReminderPopupActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        try {
            context.startActivity(launch)
        } catch (_: Exception) {
            // Full-screen intent on the voice notification is the fallback.
        }
    }
}
