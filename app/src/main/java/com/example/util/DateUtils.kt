package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    fun formatNoteDate(timestamp: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestamp }

        val sameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)

        if (sameDay) {
            val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
            return "Today, ${timeFormat.format(Date(timestamp))}"
        }

        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val isYesterday = yesterday.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            yesterday.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
        if (isYesterday) {
            val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
            return "Yesterday, ${timeFormat.format(Date(timestamp))}"
        }

        val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
        val pattern = if (sameYear) "MMM d, h:mm a" else "MMM d, yyyy"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
    }

    fun formatCompactDate(timestamp: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestamp }

        val sameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)

        if (sameDay) {
            return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
        }
        val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
        val pattern = if (sameYear) "MMM d" else "MMM d, yy"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
    }
}
