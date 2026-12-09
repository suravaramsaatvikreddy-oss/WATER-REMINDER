package com.saatvikwater.app.data

data class HydrationSettings(
    val remindersEnabled: Boolean = false,
    val intervalMinutes: Int = 60,
    val activeStartMinutes: Int = 8 * 60,
    val activeEndMinutes: Int = 22 * 60,
    val voicePhrase: String = DEFAULT_PHRASE,
    val repeatVoice: Boolean = true,
    val dailyGoalMl: Int = 2000,
    val intakeMl: Int = 0,
    val intakeDay: String = "",
    val nextAtMillis: Long = 0L,
    val nextIsSnooze: Boolean = false,
) {
    fun phraseOrDefault(): String = voicePhrase.trim().ifBlank { DEFAULT_PHRASE }
}

const val DEFAULT_PHRASE = "SAATVIK, drink water!"
const val GLASS_ML = 250
