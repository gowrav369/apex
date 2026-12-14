package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    private val dateKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        isLenient = false
    }
    private val displayDateFormat = SimpleDateFormat("EEE, MMM d", Locale.US)
    private val fullDateFormat = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US)
    private val shortDayFormat = SimpleDateFormat("EEE", Locale.US)
    private val monthDayFormat = SimpleDateFormat("MMM d", Locale.US)
    private val time12hFormat = SimpleDateFormat("h:mm a", Locale.US)

    private val dateKeyRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val time24hRegex = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

    fun todayKey(nowMillis: Long = System.currentTimeMillis()): String {
        return synchronized(dateKeyFormat) {
            dateKeyFormat.format(Date(nowMillis))
        }
    }

    fun dateKeyDaysAgo(daysAgo: Int, baseMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = baseMillis
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return synchronized(dateKeyFormat) {
            dateKeyFormat.format(cal.time)
        }
    }

    fun dateKeyDaysFromNow(daysAhead: Int, baseMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = baseMillis
        cal.add(Calendar.DAY_OF_YEAR, daysAhead)
        return synchronized(dateKeyFormat) {
            dateKeyFormat.format(cal.time)
        }
    }

    /**
     * Computes a yyyy-MM-dd key [daysAgo] days before [baseDateKey], timezone-safe and deterministic.
     */
    fun dateKeyDaysBefore(baseDateKey: String, daysAgo: Int): String {
        return try {
            val parsed = synchronized(dateKeyFormat) { dateKeyFormat.parse(baseDateKey) }
                ?: return dateKeyDaysAgo(daysAgo)
            val cal = Calendar.getInstance()
            cal.time = parsed
            cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
            synchronized(dateKeyFormat) { dateKeyFormat.format(cal.time) }
        } catch (_: Exception) {
            dateKeyDaysAgo(daysAgo)
        }
    }

    /**
     * Computes a yyyy-MM-dd key [daysAhead] days after [baseDateKey].
     */
    fun dateKeyDaysAfter(baseDateKey: String, daysAhead: Int): String {
        return dateKeyDaysBefore(baseDateKey, -daysAhead)
    }

    /**
     * Validates a yyyy-MM-dd date string and returns [fallback] if invalid.
     */
    fun normalizeDateKey(input: String?, fallback: String = todayKey()): String {
        val trimmed = input?.trim().orEmpty()
        if (!dateKeyRegex.matches(trimmed)) return fallback
        return try {
            val parsed = synchronized(dateKeyFormat) { dateKeyFormat.parse(trimmed) }
            if (parsed != null) synchronized(dateKeyFormat) { dateKeyFormat.format(parsed) } else fallback
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Validates an H:mm or HH:mm 24-hour time string, zero-padding to HH:mm, or returns [fallback] if invalid.
     */
    fun normalizeTimeString(input: String?, fallback: String = "17:00"): String {
        val trimmed = input?.trim().orEmpty()
        val parts = trimmed.split(":")
        if (parts.size != 2) return fallback
        val h = parts[0].toIntOrNull() ?: return fallback
        val m = parts[1].toIntOrNull() ?: return fallback
        if (h !in 0..23 || m !in 0..59 || parts[1].length != 2) return fallback
        return "%02d:%02d".format(Locale.US, h, m)
    }

    /**
     * Parses H:mm or HH:mm to minutes since midnight (0..1439), or null if malformed.
     */
    fun parseTimeToMinutesOfDay(timeStr: String?): Int? {
        val trimmed = timeStr?.trim().orEmpty()
        val parts = trimmed.split(":")
        if (parts.size != 2 || parts[1].length != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun currentMinutesOfDay(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun formatFullDate(nowMillis: Long = System.currentTimeMillis()): String {
        return synchronized(fullDateFormat) {
            fullDateFormat.format(Date(nowMillis))
        }
    }

    fun formatShortDateKey(dateKey: String): String {
        return try {
            val parsed = synchronized(dateKeyFormat) { dateKeyFormat.parse(dateKey) }
            if (parsed != null) {
                synchronized(monthDayFormat) { monthDayFormat.format(parsed) }
            } else dateKey
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatDayOfWeek(dateKey: String): String {
        return try {
            val parsed = synchronized(dateKeyFormat) { dateKeyFormat.parse(dateKey) }
            if (parsed != null) {
                synchronized(shortDayFormat) { shortDayFormat.format(parsed) }
            } else dateKey.takeLast(2)
        } catch (_: Exception) {
            dateKey.takeLast(2)
        }
    }

    fun formatTimestampTime(millis: Long): String {
        return synchronized(time12hFormat) {
            time12hFormat.format(Date(millis))
        }
    }

    fun formatTimestampDateTime(millis: Long): String {
        val d = Date(millis)
        val datePart = synchronized(displayDateFormat) { displayDateFormat.format(d) }
        val timePart = synchronized(time12hFormat) { time12hFormat.format(d) }
        return "$datePart • $timePart"
    }

    fun currentHour(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun greetingForHour(hour: Int = currentHour()): String {
        return when (hour) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Late night grind"
        }
    }

    fun isDateKeyBefore(dateKey: String, referenceKey: String = todayKey()): Boolean {
        val validDate = dateKeyRegex.matches(dateKey)
        return validDate && dateKey < referenceKey
    }

    fun daysBetween(startKey: String, endKey: String): Int {
        return try {
            val s = synchronized(dateKeyFormat) { dateKeyFormat.parse(startKey) } ?: return 0
            val e = synchronized(dateKeyFormat) { dateKeyFormat.parse(endKey) } ?: return 0
            val diff = e.time - s.time
            (diff / (1000L * 60 * 60 * 24)).toInt()
        } catch (_: Exception) {
            0
        }
    }

    fun lastNDaysKeys(days: Int, endMillis: Long = System.currentTimeMillis()): List<String> {
        return (days - 1 downTo 0).map { dateKeyDaysAgo(it, endMillis) }
    }

    fun lastNDaysKeysEndingAt(days: Int, endDateKey: String): List<String> {
        return (days - 1 downTo 0).map { dateKeyDaysBefore(endDateKey, it) }
    }
}
