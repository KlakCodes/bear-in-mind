package com.example.bearinmind.ui

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
private val dayYearFormat = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())

fun Long.toLocalDateTime(): LocalDateTime =
    LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())

fun LocalDateTime.toEpochMillis(): Long =
    atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** "Today 09:00", "Tomorrow 09:00", "Thu 3 Dec, 09:00". */
fun formatDue(millis: Long): String {
    val dt = millis.toLocalDateTime()
    val today = LocalDate.now()
    val day = when (dt.toLocalDate()) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        today.minusDays(1) -> "Yesterday"
        else -> dt.format(if (dt.year == today.year) dayFormat else dayYearFormat) + ","
    }
    return "$day ${dt.format(timeFormat)}"
}

fun formatDate(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> date.format(if (date.year == today.year) dayFormat else dayYearFormat)
    }
}

fun formatTime(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)
