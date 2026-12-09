package com.saatvikwater.app.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saatvikwater.app.data.GLASS_ML
import com.saatvikwater.app.data.HydrationSettings
import com.saatvikwater.app.data.PreferencesRepository
import com.saatvikwater.app.reminder.ReminderPopupActivity
import com.saatvikwater.app.reminder.ReminderScheduler
import com.saatvikwater.app.voice.VoiceService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DashboardViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = PreferencesRepository.get(app)

    val settings = repo.settings.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        HydrationSettings(),
    )

    init {
        viewModelScope.launch {
            repo.ensureToday()
            ReminderScheduler.applySaved(app, reschedule = false)
        }
    }

    fun setEnabled(enabled: Boolean) = save {
        repo.setEnabled(enabled)
        ReminderScheduler.applySaved(getApplication(), reschedule = true)
    }

    fun setInterval(minutes: Int) = save {
        repo.setInterval(minutes)
        ReminderScheduler.applySaved(getApplication(), reschedule = true)
    }

    fun setStart(minutes: Int) = save {
        val current = repo.snapshot()
        repo.setActiveHours(minutes, current.activeEndMinutes)
        ReminderScheduler.applySaved(getApplication(), reschedule = true)
    }

    fun setEnd(minutes: Int) = save {
        val current = repo.snapshot()
        repo.setActiveHours(current.activeStartMinutes, minutes)
        ReminderScheduler.applySaved(getApplication(), reschedule = true)
    }

    fun setPhrase(phrase: String) = save { repo.setPhrase(phrase) }

    fun setRepeat(repeat: Boolean) = save { repo.setRepeatVoice(repeat) }

    fun setGoal(ml: Int) = save { repo.setGoal(ml) }

    fun addGlass() = save { repo.addIntake(GLASS_ML) }

    fun undoGlass() = save { repo.addIntake(-GLASS_ML) }

    fun testNow() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val current = repo.snapshot()
            VoiceService.start(app, current.phraseOrDefault(), current.repeatVoice)
            app.startActivity(
                Intent(app, ReminderPopupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
