package com.mjt.pocketnotes.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object Dates {
    private fun fmt(pattern: String) = SimpleDateFormat(pattern, Locale.getDefault())

    fun full(millis: Long): String = fmt("MMM d, yyyy \u00B7 h:mm a").format(Date(millis))
    fun time(millis: Long): String = fmt("h:mm a").format(Date(millis))
    fun day(millis: Long): String = fmt("EEE, MMM d").format(Date(millis))

    /** "Just now", "12 min ago", "Today, 4:20 PM", "Yesterday", "Mar 3". */
    fun relative(millis: Long, now: Long = System.currentTimeMillis()): String {
        val delta = now - millis
        if (delta < TimeUnit.MINUTES.toMillis(1)) return "Just now"
        if (delta < TimeUnit.HOURS.toMillis(1)) {
            val m = TimeUnit.MILLISECONDS.toMinutes(delta)
            return if (m == 1L) "1 min ago" else "$m min ago"
        }
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return when {
            millis >= today -> "Today, ${time(millis)}"
            millis >= today - TimeUnit.DAYS.toMillis(1) -> "Yesterday"
            millis >= today - TimeUnit.DAYS.toMillis(6) -> day(millis)
            else -> fmt("MMM d").format(Date(millis))
        }
    }

    fun greeting(now: Long = System.currentTimeMillis()): String {
        val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Working late"
        }
    }

    fun dayKey(millis: Long): String = fmt("yyyyMMdd").format(Date(millis))
}
