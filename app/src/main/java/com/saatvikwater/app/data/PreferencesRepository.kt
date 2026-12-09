package com.saatvikwater.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId

val Context.hydrationDataStore: DataStore<Preferences> by preferencesDataStore(name = "saatvik_water")

private val KEY_ENABLED = booleanPreferencesKey("enabled")
private val KEY_INTERVAL = intPreferencesKey("interval")
private val KEY_START = intPreferencesKey("start_min")
private val KEY_END = intPreferencesKey("end_min")
private val KEY_PHRASE = stringPreferencesKey("phrase")
private val KEY_REPEAT = booleanPreferencesKey("repeat_voice")
private val KEY_GOAL = intPreferencesKey("goal_ml")
private val KEY_INTAKE = intPreferencesKey("intake_ml")
private val KEY_DAY = stringPreferencesKey("intake_day")
private val KEY_NEXT = longPreferencesKey("next_at")
private val KEY_SNOOZE = booleanPreferencesKey("next_snooze")

fun todayKey(zone: ZoneId = ZoneId.systemDefault()): String = LocalDate.now(zone).toString()

class PreferencesRepository private constructor(private val context: Context) {
    val settings: Flow<HydrationSettings> = context.hydrationDataStore.data.map { it.toSettings() }

    suspend fun snapshot(): HydrationSettings = context.hydrationDataStore.data.first().toSettings()

    suspend fun setEnabled(value: Boolean) = mutate { it[KEY_ENABLED] = value }

    suspend fun setInterval(minutes: Int) = mutate { it[KEY_INTERVAL] = minutes }

    suspend fun setActiveHours(start: Int, end: Int) = mutate {
        it[KEY_START] = start
        it[KEY_END] = end
    }

    suspend fun setPhrase(phrase: String) = mutate { it[KEY_PHRASE] = phrase.take(160) }

    suspend fun setRepeatVoice(value: Boolean) = mutate { it[KEY_REPEAT] = value }

    suspend fun setGoal(ml: Int) = mutate { it[KEY_GOAL] = ml }

    suspend fun setNext(millis: Long, snooze: Boolean) = mutate {
        it[KEY_NEXT] = millis
        it[KEY_SNOOZE] = snooze
    }

    suspend fun ensureToday() {
        val today = todayKey()
        context.hydrationDataStore.edit { prefs ->
            if (prefs[KEY_DAY] != today) {
                prefs[KEY_DAY] = today
                prefs[KEY_INTAKE] = 0
            }
        }
    }

    suspend fun addIntake(ml: Int) {
        val today = todayKey()
        context.hydrationDataStore.edit { prefs ->
            val current = if (prefs[KEY_DAY] == today) prefs[KEY_INTAKE] ?: 0 else 0
            prefs[KEY_DAY] = today
            prefs[KEY_INTAKE] = (current + ml).coerceAtLeast(0)
        }
    }

    private suspend fun mutate(block: (MutablePreferences) -> Unit) {
        context.hydrationDataStore.edit { block(it) }
    }

    private fun Preferences.toSettings(): HydrationSettings {
        val today = todayKey()
        val storedDay = this[KEY_DAY] ?: ""
        val intake = if (storedDay == today) this[KEY_INTAKE] ?: 0 else 0
        return HydrationSettings(
            remindersEnabled = this[KEY_ENABLED] ?: false,
            intervalMinutes = (this[KEY_INTERVAL] ?: 60).coerceIn(15, 240),
            activeStartMinutes = (this[KEY_START] ?: (8 * 60)).mod(24 * 60),
            activeEndMinutes = (this[KEY_END] ?: (22 * 60)).mod(24 * 60),
            voicePhrase = this[KEY_PHRASE] ?: DEFAULT_PHRASE,
            repeatVoice = this[KEY_REPEAT] ?: true,
            dailyGoalMl = (this[KEY_GOAL] ?: 2000).coerceAtLeast(250),
            intakeMl = intake,
            intakeDay = today,
            nextAtMillis = this[KEY_NEXT] ?: 0L,
            nextIsSnooze = this[KEY_SNOOZE] ?: false,
        )
    }

    companion object {
        @Volatile
        private var instance: PreferencesRepository? = null

        fun get(context: Context): PreferencesRepository {
            return instance ?: synchronized(this) {
                instance ?: PreferencesRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
