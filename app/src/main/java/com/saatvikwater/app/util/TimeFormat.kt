package com.saatvikwater.app.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val clockFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")

fun formatClock(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    if (millis <= 0L) return ""
    return clockFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))
}

fun formatMinutesLabel(minutes: Int): String {
    val wrapped = ((minutes % (24 * 60)) + (24 * 60)) % (24 * 60)
    val hour = wrapped / 60
    val minute = wrapped % 60
    val suffix = if (hour < 12) "AM" else "PM"
    val hour12 = if (hour % 12 == 0) 12 else hour % 12
    return "%d:%02d %s".format(hour12, minute, suffix)
}

fun formatDelta(fromMillis: Long, untilMillis: Long): String {
    val delta = untilMillis - fromMillis
    if (delta <= 0L) return "now"
    val totalMin = (delta + 59_999L) / 60_000L
    if (totalMin < 60) return "$totalMin min"
    val hours = totalMin / 60
    val minutes = totalMin % 60
    return if (minutes == 0L) "$hours h" else "$hours h $minutes min"
}
