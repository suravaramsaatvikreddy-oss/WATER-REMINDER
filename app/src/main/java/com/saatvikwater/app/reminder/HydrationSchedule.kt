package com.saatvikwater.app.reminder

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

object HydrationSchedule {
    fun isWithinActive(
        nowMillis: Long,
        startMin: Int,
        endMin: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        if (startMin == endMin) return true
        val minute = minuteOfDay(nowMillis, zone)
        return if (startMin < endMin) minute in startMin until endMin else minute >= startMin || minute < endMin
    }

    fun nextTriggerMillis(
        nowMillis: Long,
        intervalMinutes: Int,
        startMin: Int,
        endMin: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val candidate = now.plusMinutes(intervalMinutes.coerceAtLeast(1).toLong())
        val placed = align(candidate, startMin, endMin)
        if (!placed.isAfter(now)) {
            return align(placed.plusDays(1), startMin, endMin).toInstant().toEpochMilli()
        }
        return placed.toInstant().toEpochMilli()
    }

    private fun align(candidate: ZonedDateTime, startMin: Int, endMin: Int): ZonedDateTime {
        if (startMin == endMin) return candidate
        val minute = candidate.hour * 60 + candidate.minute
        if (startMin < endMin) {
            return when {
                minute in startMin until endMin -> candidate
                minute < startMin -> atMinutes(candidate, startMin)
                else -> atMinutes(candidate.plusDays(1), startMin)
            }
        }
        return if (minute >= startMin || minute < endMin) candidate else atMinutes(candidate, startMin)
    }

    private fun atMinutes(day: ZonedDateTime, minutes: Int): ZonedDateTime {
        val clamped = minutes.coerceIn(0, 24 * 60 - 1)
        return day.toLocalDate().atStartOfDay(day.zone).plusMinutes(clamped.toLong())
    }

    private fun minuteOfDay(nowMillis: Long, zone: ZoneId): Int {
        val time = Instant.ofEpochMilli(nowMillis).atZone(zone)
        return time.hour * 60 + time.minute
    }
}
