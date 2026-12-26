package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

object MediaFormatters {
    private val hindiLocale = Locale("hi", "IN")

    fun dateSectionKey(timestampMillis: Long, todayLabel: String, yesterdayLabel: String, thisWeekLabel: String): String {
        val nowCal = Calendar.getInstance()
        val itemCal = Calendar.getInstance().apply { timeInMillis = timestampMillis }

        val nowYear = nowCal.get(Calendar.YEAR)
        val nowDay = nowCal.get(Calendar.DAY_OF_YEAR)
        val itemYear = itemCal.get(Calendar.YEAR)
        val itemDay = itemCal.get(Calendar.DAY_OF_YEAR)

        if (nowYear == itemYear && nowDay == itemDay) {
            return todayLabel
        }
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (yesterdayCal.get(Calendar.YEAR) == itemYear && yesterdayCal.get(Calendar.DAY_OF_YEAR) == itemDay) {
            return yesterdayLabel
        }
        val weekAgoMillis = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
        if (timestampMillis >= weekAgoMillis) {
            return thisWeekLabel
        }
        val pattern = if (nowYear == itemYear) "d MMMM" else "MMMM yyyy"
        return SimpleDateFormat(pattern, hindiLocale).format(Date(timestampMillis))
    }

    fun formatViewerTimestamp(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("d MMM yyyy • h:mm a", hindiLocale)
        return sdf.format(Date(timestampMillis))
    }

    fun formatFullDateTime(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("EEEE, d MMMM yyyy, h:mm a", hindiLocale)
        return sdf.format(Date(timestampMillis))
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatDuration(durationMillis: Long): String {
        val totalSeconds = (durationMillis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatResolution(width: Int, height: Int): String {
        return if (width > 0 && height > 0) "${width} × ${height}" else "—"
    }
}
