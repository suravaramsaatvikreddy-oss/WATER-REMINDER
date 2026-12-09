package com.saatvikwater.app

import android.app.Application
import com.saatvikwater.app.voice.NotificationChannels

class SaatvikApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensure(this)
    }
}
