package com.chargelink.app.util

import android.os.Build
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFormatter {

    private val timeFmt: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    private val dateFmt: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())

    fun formatTime(timestamp: Long): String =
        Instant.ofEpochMilli(timestamp)
            .atZone(ZoneId.systemDefault())
            .format(timeFmt)

    fun formatDate(timestamp: Long): String =
        Instant.ofEpochMilli(timestamp)
            .atZone(ZoneId.systemDefault())
            .format(dateFmt)

    fun formatDateUpper(timestamp: Long): String =
        formatDate(timestamp).uppercase(Locale.getDefault())

    fun formatDuration(fromMillis: Long, toMillis: Long): String {
        val d = Duration.ofMillis((toMillis - fromMillis).coerceAtLeast(0))
        val hours = d.toHours()
        val minutes = d.toMinutesPart()
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            else -> "${minutes}m"
        }
    }
}
