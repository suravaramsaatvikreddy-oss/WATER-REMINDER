package com.saatvikwater.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.saatvikwater.app.R
import com.saatvikwater.app.data.DEFAULT_PHRASE
import com.saatvikwater.app.data.GLASS_ML
import com.saatvikwater.app.data.PreferencesRepository
import com.saatvikwater.app.ui.theme.Amber
import com.saatvikwater.app.ui.theme.AmberInk
import com.saatvikwater.app.ui.theme.Ink
import com.saatvikwater.app.ui.theme.Muted
import com.saatvikwater.app.ui.theme.Paper
import com.saatvikwater.app.ui.theme.SaatvikWaterTheme
import com.saatvikwater.app.ui.theme.TideDeep
import com.saatvikwater.app.voice.VoiceService
import kotlinx.coroutines.launch

class ReminderPopupActivity : ComponentActivity() {
    private val closeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!isFinishing) finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        val insets = WindowCompat.getInsetsController(window, window.decorView)
        insets.isAppearanceLightStatusBars = false
        insets.isAppearanceLightNavigationBars = false
        if (savedInstanceState == null) buzz()
        setContent {
            SaatvikWaterTheme {
                val scope = rememberCoroutineScope()
                var busy by remember { mutableStateOf(false) }
                var phrase by remember { mutableStateOf(DEFAULT_PHRASE) }
                var repeat by remember { mutableStateOf(true) }
                LaunchedEffect(Unit) {
                    val settings = PreferencesRepository.get(this@ReminderPopupActivity).snapshot()
                    phrase = settings.phraseOrDefault()
                    repeat = settings.repeatVoice
                    VoiceService.start(this@ReminderPopupActivity, phrase, repeat)
                }
                BackHandler(enabled = !busy) {
                    busy = true
                    VoiceService.stop(this@ReminderPopupActivity)
                    finish()
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Ink)
                        .safeDrawingPadding()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Paper, RoundedCornerShape(28.dp))
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (repeat) {
                                stringResource(R.string.speaking_repeat)
                            } else {
                                stringResource(R.string.speaking_once)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = TideDeep,
                        )
                        Text(
                            text = stringResource(R.string.popup_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Ink,
                        )
                        Text(
                            text = "“$phrase”",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Muted,
                        )
                        Button(
                            onClick = {
                                if (busy) return@Button
                                busy = true
                                scope.launch {
                                    PreferencesRepository.get(this@ReminderPopupActivity).addIntake(GLASS_ML)
                                    VoiceService.stop(this@ReminderPopupActivity)
                                    ReminderScheduler.applySaved(this@ReminderPopupActivity, reschedule = true)
                                    finish()
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TideDeep,
                                contentColor = Paper,
                            ),
                        ) {
                            Text(stringResource(R.string.action_drank))
                        }
                        Button(
                            onClick = {
                                if (busy) return@Button
                                busy = true
                                scope.launch {
                                    VoiceService.stop(this@ReminderPopupActivity)
                                    ReminderScheduler.snooze(this@ReminderPopupActivity, 10)
                                    finish()
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Amber,
                                contentColor = AmberInk,
                            ),
                        ) {
                            Text(stringResource(R.string.action_snooze))
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this,
            closeReceiver,
            IntentFilter(ReminderContract.ACTION_CLOSE_POPUP),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStop() {
        unregisterReceiver(closeReceiver)
        super.onStop()
    }

    private fun buzz() {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        } ?: return
        if (!vibrator.hasVibrator()) return
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 180, 90, 180), -1))
    }
}
