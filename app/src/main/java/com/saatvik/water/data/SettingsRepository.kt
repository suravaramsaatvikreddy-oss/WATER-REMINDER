package com.saatvik.water.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.io.IOException
import java.time.LocalDate

const val DEFAULT_VOICE_TEXT = "SAATVIK, drink water!"

private val Context.waterDataStore: DataStore<Preferences> by preferencesDataStore(name = "saatvik_water")

data class WaterPrefs(
    val remindersEnabled: Boolean = false,
    val intervalMinutes: Int = 60,
    val activeStartMinutes: Int = 8 * 60,   // 8:00 AM
    val activeEndMinutes: Int = 22 * 60,    // 10:00 PM
    val voiceText: String = DEFAULT_VOICE_TEXT,
    val repeatVoice: Boolean = true,
    val goalMl: Int = 2000,
    val consumedMl: Int = 0                 // already reset to 0 if the stored day is not today
)

class SettingsRepository(context: Context) {

    private val store = context.applicationContext.waterDataStore

    private object Keys {
        val ENABLED = booleanPreferencesKey("enabled")
        val INTERVAL = intPreferencesKey("interval_min")
        val START = intPreferencesKey("active_start_min")
        val END = intPreferencesKey("active_end_min")
        val VOICE_TEXT = stringPreferencesKey("voice_text")
        val REPEAT = booleanPreferencesKey("repeat_voice")
        val GOAL = intPreferencesKey("goal_ml")
        val CONSUMED = intPreferencesKey("consumed_ml")
        val DATE = stringPreferencesKey("consumed_date")
    }

    private fun today(): String = LocalDate.now().toString()

    /** Emits on every change, and once a minute so the daily reset shows up after midnight. */
    private fun minuteTicker(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(60_000L)
        }
    }

    val prefs: Flow<WaterPrefs> = combine(
        store.data.catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        },
        minuteTicker()
    ) { p, _ ->
        val defaults = WaterPrefs()
        val storedDate = p[Keys.DATE]
        WaterPrefs(
            remindersEnabled = p[Keys.ENABLED] ?: defaults.remindersEnabled,
            intervalMinutes = p[Keys.INTERVAL] ?: defaults.intervalMinutes,
            activeStartMinutes = p[Keys.START] ?: defaults.activeStartMinutes,
            activeEndMinutes = p[Keys.END] ?: defaults.activeEndMinutes,
            voiceText = p[Keys.VOICE_TEXT] ?: defaults.voiceText,
            repeatVoice = p[Keys.REPEAT] ?: defaults.repeatVoice,
            goalMl = p[Keys.GOAL] ?: defaults.goalMl,
            consumedMl = if (storedDate == today()) (p[Keys.CONSUMED] ?: 0) else 0
        )
    }.distinctUntilChanged()

    suspend fun setEnabled(value: Boolean) {
        store.edit { it[Keys.ENABLED] = value }
    }

    suspend fun setInterval(minutes: Int) {
        store.edit { it[Keys.INTERVAL] = minutes }
    }

    suspend fun setActiveStart(minutesFromMidnight: Int) {
        store.edit { it[Keys.START] = minutesFromMidnight }
    }

    suspend fun setActiveEnd(minutesFromMidnight: Int) {
        store.edit { it[Keys.END] = minutesFromMidnight }
    }

    suspend fun setVoiceText(text: String) {
        store.edit { it[Keys.VOICE_TEXT] = text }
    }

    suspend fun setRepeatVoice(value: Boolean) {
        store.edit { it[Keys.REPEAT] = value }
    }

    suspend fun setGoal(ml: Int) {
        store.edit { it[Keys.GOAL] = ml }
    }

    suspend fun addWater(ml: Int) {
        store.edit { p ->
            val t = today()
            val current = if (p[Keys.DATE] == t) (p[Keys.CONSUMED] ?: 0) else 0
            p[Keys.DATE] = t
            p[Keys.CONSUMED] = current + ml
        }
    }

    suspend fun resetToday() {
        store.edit { p ->
            p[Keys.DATE] = today()
            p[Keys.CONSUMED] = 0
        }
    }
}
