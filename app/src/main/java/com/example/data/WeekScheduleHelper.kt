package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object WeekScheduleHelper {

    val orderedDays: List<Pair<Int, String>> = listOf(
        Calendar.SUNDAY to "Sunday",
        Calendar.MONDAY to "Monday",
        Calendar.TUESDAY to "Tuesday",
        Calendar.WEDNESDAY to "Wednesday",
        Calendar.THURSDAY to "Thursday",
        Calendar.FRIDAY to "Friday",
        Calendar.SATURDAY to "Saturday"
    )

    fun dayName(dayOfWeek: Int): String =
        orderedDays.firstOrNull { it.first == dayOfWeek }?.second ?: "Sunday"

    fun dayShortName(dayOfWeek: Int): String = dayName(dayOfWeek).take(3)

    /**
     * Returns the most recent scheduled reset timestamp that is <= nowMillis.
     */
    fun computeMostRecentResetMillis(
        nowMillis: Long,
        resetDayOfWeek: Int,
        resetHour: Int,
        resetMinute: Int
    ): Long {
        val candidate = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_WEEK, resetDayOfWeek)
            set(Calendar.HOUR_OF_DAY, resetHour)
            set(Calendar.MINUTE, resetMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (candidate.timeInMillis > nowMillis) {
            candidate.add(Calendar.WEEK_OF_YEAR, -1)
        }
        return candidate.timeInMillis
    }

    /**
     * Returns the next upcoming scheduled reset timestamp strictly > nowMillis.
     */
    fun computeNextResetMillis(
        nowMillis: Long,
        resetDayOfWeek: Int,
        resetHour: Int,
        resetMinute: Int
    ): Long {
        val candidate = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_WEEK, resetDayOfWeek)
            set(Calendar.HOUR_OF_DAY, resetHour)
            set(Calendar.MINUTE, resetMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (candidate.timeInMillis <= nowMillis) {
            candidate.add(Calendar.WEEK_OF_YEAR, 1)
        }
        return candidate.timeInMillis
    }

    fun formatTime12Hour(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(cal.time)
    }

    fun formatCountdown(targetMillis: Long, nowMillis: Long): String {
        val diff = (targetMillis - nowMillis).coerceAtLeast(0L)
        val totalMinutes = diff / 60_000L
        val days = totalMinutes / (60L * 24L)
        val hours = (totalMinutes % (60L * 24L)) / 60L
        val minutes = totalMinutes % 60L
        return when {
            days > 0 -> "${days}d ${hours}h left"
            hours > 0 -> "${hours}h ${minutes}m left"
            minutes > 0 -> "${minutes}m left"
            else -> "Resetting soon"
        }
    }

    fun formatDateRange(startMillis: Long, endMillis: Long): String {
        val fmt = SimpleDateFormat("MMM d", Locale.getDefault())
        return "${fmt.format(Date(startMillis))} – ${fmt.format(Date(endMillis))}"
    }

    fun formatTimestampTime(millis: Long): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))

    fun dayBucketKey(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(millis))

    fun dayHeaderLabel(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val targetCal = Calendar.getInstance().apply { timeInMillis = millis }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isToday = targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
        val yesterdayCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val isYesterday = targetCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)
        return when {
            isToday -> "Today"
            isYesterday -> "Yesterday"
            else -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(millis))
        }
    }

    fun formatDuration(minutes: Int): String {
        if (minutes <= 0) return ""
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m} min"
        }
    }
}
