package com.librarium.app.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Formatting helpers shared by the UI. Labels are passed in by callers for localization. */
object Formatters {

    fun localDate(isoDate: String?, locale: Locale = Locale.getDefault()): String? {
        val date = isoDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    }

    fun instantDate(epochMs: Long?, zone: ZoneId, locale: Locale = Locale.getDefault()): String? {
        if (epochMs == null) return null
        return Instant.ofEpochMilli(epochMs)
            .atZone(zone)
            .toLocalDate()
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    }

    fun monthLabel(yearMonth: java.time.YearMonth, locale: Locale = Locale.getDefault()): String =
        yearMonth.format(DateTimeFormatter.ofPattern("LLL", locale))

    fun monthShortWithYear(yearMonth: java.time.YearMonth, locale: Locale = Locale.getDefault()): String =
        yearMonth.format(DateTimeFormatter.ofPattern("LLL yy", locale))

    /** Builds "2 ч 05 мин" style text from an hour/minute label supplied by resources. */
    fun duration(seconds: Long, hourLabel: String, minuteLabel: String): String {
        val totalMinutes = seconds / 60
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "$hours $hourLabel $minutes $minuteLabel"
            hours > 0 -> "$hours $hourLabel"
            totalMinutes > 0 -> "$totalMinutes $minuteLabel"
            seconds > 0 -> "<1 $minuteLabel"
            else -> "0 $minuteLabel"
        }
    }

    fun minutes(seconds: Long, minuteLabel: String): String = "${seconds / 60} $minuteLabel"

    fun progress(completed: Int, total: Int): Float = if (total <= 0) 0f else completed.toFloat() / total

    fun isoToday(): String = LocalDate.now().toString()
}
