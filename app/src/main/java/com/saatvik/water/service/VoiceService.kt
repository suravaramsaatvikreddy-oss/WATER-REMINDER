package com.saatvik.water.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.saatvik.water.R
import com.saatvik.water.ReminderPopupActivity
import com.saatvik.water.SaatvikApp
import com.saatvik.water.data.DEFAULT_VOICE_TEXT
import com.saatvik.water.data.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Locale

/**
 * Foreground service (mediaPlayback) that:
 *  - shows the full-screen alarm notification + launches the popup activity,
 *  - speaks the reminder phrase with TextToSpeech (once, or repeating every 5 s),
 *  - skips speech during phone calls and ducks other audio while talking.
 */
class VoiceService : Service(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val handler = Handler(Looper.getMainLooper())
    private var focusRequest: AudioFocusRequest? = null
    private var voiceText = DEFAULT_VOICE_TEXT
    private var repeatVoice = true

    private val repeatRunnable = Runnable { speakNow() }
    private val autoStopRunnable = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = runBlocking { SettingsRepository(applicationContext).prefs.first() }
        voiceText = prefs.voiceText.ifBlank { DEFAULT_VOICE_TEXT }
        repeatVoice = prefs.repeatVoice

        goForeground()
        launchPopup()

        handler.removeCallbacks(repeatRunnable)
        handler.removeCallbacks(autoStopRunnable)
        handler.postDelayed(autoStopRunnable, AUTO_STOP_MS)

        if (tts == null) {
            tts = TextToSpeech(applicationContext, this)
        } else if (ttsReady) {
            speakNow()
        }
        return START_NOT_STICKY
    }

    // ---------------------------------------------------------------- notification / popup

    private fun popupIntent(): Intent =
        Intent(this, ReminderPopupActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    private fun buildNotification(): Notification {
        val popupPending = PendingIntent.getActivity(
            this,
            0,
            popupIntent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, SaatvikApp.CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_water)
            .setContentTitle(getString(R.string.popup_title))
            .setContentText(voiceText)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(popupPending)
            .setFullScreenIntent(popupPending, true)
            .build()
    }

    private fun goForeground() {
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not start foreground", e)
        }
    }

    private fun launchPopup() {
        try {
            startActivity(popupIntent())
        } catch (e: Exception) {
            // Falls back to the full-screen-intent notification.
            Log.w(TAG, "Direct popup launch blocked, relying on full-screen notification", e)
        }
    }

    // ---------------------------------------------------------------- text to speech

    override fun onInit(status: Int) {
        val engine = tts ?: return
        if (status != TextToSpeech.SUCCESS) {
            Log.w(TAG, "TextToSpeech init failed: $status")
            return
        }
        val result = engine.setLanguage(Locale.getDefault())
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
        engine.setAudioAttributes(speechAttributes())
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                handler.post { onSpeechFinished() }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handler.post { onSpeechFinished() }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handler.post { onSpeechFinished() }
            }
        })
        ttsReady = true
        speakNow()
    }

    private fun speechAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

    private fun isOnPhoneCall(): Boolean {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return am.mode == AudioManager.MODE_IN_CALL || am.mode == AudioManager.MODE_IN_COMMUNICATION
    }

    private fun speakNow() {
        val engine = tts ?: return
        if (!ttsReady) return

        if (isOnPhoneCall()) {
            // Skip speaking while on a call; try again later if repeating.
            if (repeatVoice) handler.postDelayed(repeatRunnable, REPEAT_DELAY_MS)
            return
        }

        requestFocus()
        engine.speak(voiceText, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
    }

    private fun onSpeechFinished() {
        abandonFocus()
        if (repeatVoice) {
            handler.removeCallbacks(repeatRunnable)
            handler.postDelayed(repeatRunnable, REPEAT_DELAY_MS)
        }
    }

    private fun requestFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(speechAttributes())
            .setOnAudioFocusChangeListener { }
            .build()
        focusRequest = request
        am.requestAudioFocus(request)
    }

    private fun abandonFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        focusRequest?.let { am.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
        abandonFocus()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "VoiceService"
        private const val UTTERANCE_ID = "saatvik_water_utterance"
        private const val NOTIFICATION_ID = 1001
        private const val REPEAT_DELAY_MS = 5_000L
        private const val AUTO_STOP_MS = 5 * 60_000L // safety: stop talking after 5 minutes

        fun start(context: Context) {
            val intent = Intent(context, VoiceService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, VoiceService::class.java))
        }
    }
}
