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

fun formatTime(millis: Long): String = millis.toLocalDateTime().format(timeFormat)

/** "Today", "Tomorrow", "Yesterday" or "Thu 4 Dec", for row subtitles and the Next up card. */
fun formatDay(millis: Long): String {
    val date = millis.toLocalDateTime().toLocalDate()
    return if (date == LocalDate.now().minusDays(1)) "Yesterday" else formatDate(date)
}

private val shortDateFormat = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
private val weekdayFormat = DateTimeFormatter.ofPattern("EEEE", Locale.getDefault())

/** The editor's date card: a label ("Today", "Saturday", "Saturday 2027") and a big "6 Dec". */
fun dateCardText(date: LocalDate): Pair<String, String> {
    val today = LocalDate.now()
    val label = when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> date.format(weekdayFormat) + if (date.year != today.year) " ${date.year}" else ""
    }
    return label to date.format(shortDateFormat)
}

/** "now", "in 25 min", "in 3 h", "in 2 days". */
fun formatTimeUntil(dueAt: Long, now: Long): String {
    val minutes = (dueAt - now) / 60_000
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "in $minutes min"
        minutes < 48 * 60 -> "in ${minutes / 60} h"
        else -> "in ${minutes / (24 * 60)} days"
    }
}
