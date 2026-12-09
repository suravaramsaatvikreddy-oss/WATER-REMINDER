package com.saatvikwater.app.voice

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.saatvikwater.app.R
import com.saatvikwater.app.data.DEFAULT_PHRASE
import com.saatvikwater.app.reminder.AlarmReceiver
import com.saatvikwater.app.reminder.ReminderContract
import com.saatvikwater.app.reminder.ReminderPopupActivity
import java.util.Locale

class VoiceService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var ready = false
    private var stopped = false
    private var looping = false
    private var phrase = DEFAULT_PHRASE
    private var repeat = true
    private var ttsToken = 0
    private var focusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val repeatRunnable = object : Runnable {
        override fun run() {
            if (stopped) return
            speakOnce()
            if (repeat && !stopped) handler.postDelayed(this, REPEAT_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val stopRequested = intent == null || intent.action == ACTION_STOP
        intent?.getStringExtra(EXTRA_PHRASE)?.trim()?.takeIf { it.isNotEmpty() }?.let { phrase = it }
        if (intent?.hasExtra(EXTRA_REPEAT) == true) {
            repeat = intent.getBooleanExtra(EXTRA_REPEAT, true)
        }
        NotificationChannels.ensure(this)
        startInForeground(buildNotification())
        if (stopRequested) {
            cleanupVoice()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        stopped = false
        acquireWake()
        if (engine == null) {
            val token = ++ttsToken
            engine = TextToSpeech(this) { status ->
                if (token != ttsToken || stopped) return@TextToSpeech
                if (status != TextToSpeech.SUCCESS) return@TextToSpeech
                val current = engine ?: return@TextToSpeech
                ready = true
                val language = current.setLanguage(Locale.US)
                if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
                    current.language = Locale.getDefault()
                }
                current.setAudioAttributes(speechAttributes())
                if (!looping) {
                    looping = true
                    handler.post(repeatRunnable)
                }
            }
        } else if (ready && !looping) {
            looping = true
            handler.post(repeatRunnable)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        cleanupVoice()
        super.onDestroy()
    }

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                ReminderContract.NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(ReminderContract.NOTIF_ID, notification)
        }
    }

    private fun speakOnce() {
        if (stopped) return
        val audio = getSystemService(AudioManager::class.java) ?: return
        if (audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION) return
        requestFocus(audio)
        engine?.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "saatvik-water")
    }

    private fun requestFocus(audio: AudioManager) {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(speechAttributes())
            .setOnAudioFocusChangeListener { }
            .build()
        focusRequest = request
        audio.requestAudioFocus(request)
    }

    private fun abandonFocus() {
        val audio = getSystemService(AudioManager::class.java) ?: return
        focusRequest?.let { audio.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private fun speechAttributes(): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    private fun acquireWake() {
        if (wakeLock?.isHeld == true) return
        val power = getSystemService(PowerManager::class.java) ?: return
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "saatvikwater:voice").apply {
            setReferenceCounted(false)
            acquire(10 * 60 * 1000L)
        }
    }

    private fun releaseWake() {
        if (wakeLock?.isHeld == true) wakeLock?.release()
        wakeLock = null
    }

    private fun cleanupVoice() {
        stopped = true
        looping = false
        ttsToken += 1
        handler.removeCallbacksAndMessages(null)
        engine?.stop()
        engine?.shutdown()
        engine = null
        ready = false
        abandonFocus()
        releaseWake()
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, ReminderContract.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_drop)
            .setContentTitle(getString(R.string.popup_title))
            .setContentText(phrase)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSound(null)
            .setFullScreenIntent(popupIntent(), true)
            .setContentIntent(popupIntent())
            .addAction(R.drawable.ic_stat_drop, getString(R.string.action_drank), actionIntent(ReminderContract.ACTION_DRANK, ReminderContract.REQ_DRANK))
            .addAction(R.drawable.ic_stat_drop, getString(R.string.action_snooze), actionIntent(ReminderContract.ACTION_SNOOZE, ReminderContract.REQ_SNOOZE))
            .build()
    }

    private fun popupIntent(): PendingIntent {
        val intent = Intent(this, ReminderPopupActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            ReminderContract.REQ_POPUP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun actionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, AlarmReceiver::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_STOP = "com.saatvikwater.app.action.STOP_VOICE"
        const val EXTRA_PHRASE = "extra_phrase"
        const val EXTRA_REPEAT = "extra_repeat"
        private const val REPEAT_MS = 5_000L

        fun start(context: Context, phrase: String, repeat: Boolean) {
            val intent = Intent(context, VoiceService::class.java).apply {
                putExtra(EXTRA_PHRASE, phrase)
                putExtra(EXTRA_REPEAT, repeat)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // The popup activity retries once it is in the foreground.
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, VoiceService::class.java).apply { action = ACTION_STOP }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                context.stopService(intent)
            }
        }
    }
}
