package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    private val dateKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val displayDateFormat = SimpleDateFormat("EEE, MMM d", Locale.US)
    private val fullDateFormat = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US)
    private val shortDayFormat = SimpleDateFormat("EEE", Locale.US)
    private val monthDayFormat = SimpleDateFormat("MMM d", Locale.US)
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.US)
    private val time12hFormat = SimpleDateFormat("h:mm a", Locale.US)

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
        } catch (e: Exception) {
            dateKey
        }
    }

    fun formatDayOfWeek(dateKey: String): String {
        return try {
            val parsed = synchronized(dateKeyFormat) { dateKeyFormat.parse(dateKey) }
            if (parsed != null) {
                synchronized(shortDayFormat) { shortDayFormat.format(parsed) }
            } else dateKey.takeLast(2)
        } catch (e: Exception) {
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
        return dateKey.isNotBlank() && dateKey < referenceKey
    }

    fun daysBetween(startKey: String, endKey: String): Int {
        return try {
            val s = synchronized(dateKeyFormat) { dateKeyFormat.parse(startKey) } ?: return 0
            val e = synchronized(dateKeyFormat) { dateKeyFormat.parse(endKey) } ?: return 0
            val diff = e.time - s.time
            (diff / (1000L * 60 * 60 * 24)).toInt()
        } catch (ex: Exception) {
            0
        }
    }

    fun lastNDaysKeys(days: Int, endMillis: Long = System.currentTimeMillis()): List<String> {
        return (days - 1 downTo 0).map { dateKeyDaysAgo(it, endMillis) }
    }
}
