package com.md.gallery.util

import com.md.gallery.data.settings.DateStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

fun formatDate(ms: Long, style: DateStyle, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    val d = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    val loc = Locale.getDefault()
    return when (style) {
        DateStyle.ISO -> d.toString()
        DateStyle.US -> d.format(DateTimeFormatter.ofPattern("MMM d, yyyy", loc))
        DateStyle.EU -> d.format(DateTimeFormatter.ofPattern("d MMM yyyy", loc))
        DateStyle.RELATIVE -> when (val days = ChronoUnit.DAYS.between(d, today)) {
            0L -> "Today"
            1L -> "Yesterday"
            in 2..6 -> d.format(DateTimeFormatter.ofPattern("EEEE", loc))
            else -> if (days < 0) d.toString() else d.format(DateTimeFormatter.ofPattern("MMM d, yyyy", loc))
        }
    }
}

fun formatSize(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format(Locale.US, "%.1f GB", bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> String.format(Locale.US, "%.1f MB", bytes / (1L shl 20).toDouble())
    bytes >= 1L shl 10 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
