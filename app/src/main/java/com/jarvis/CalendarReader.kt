package com.jarvis

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Reads today's calendar events through the documented CalendarContract provider.
 * Requires the READ_CALENDAR runtime permission; without it the reader returns an empty list
 * and the dashboard explains how to grant it.
 */
object CalendarReader {
    data class Event(val title: String, val beginMillis: Long, val endMillis: Long, val allDay: Boolean)

    const val MAX_EVENTS = 20

    fun hasPermission(context: Context): Boolean = try {
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) {
        false
    }

    /** Events for the current day, soonest first. Never throws. */
    fun today(context: Context, now: Long = System.currentTimeMillis()): List<Event> {
        if (!hasPermission(context)) return emptyList()
        val calendar = Calendar.getInstance().apply { timeInMillis = now }
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val start = calendar.timeInMillis
        calendar.add(Calendar.DAY_OF_YEAR, 1)
        val end = calendar.timeInMillis - 1
        return between(context, start, end)
    }

    fun between(context: Context, startMillis: Long, endMillis: Long): List<Event> {
        if (endMillis <= startMillis) return emptyList()
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startMillis)
        ContentUris.appendId(builder, endMillis)
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY
        )
        val events = ArrayList<Event>()
        try {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                CalendarContract.Instances.BEGIN + " ASC"
            )?.use { cursor ->
                val titleIndex = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val beginIndex = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endIndex = cursor.getColumnIndex(CalendarContract.Instances.END)
                val allDayIndex = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                while (cursor.moveToNext() && events.size < MAX_EVENTS) {
                    val title = if (titleIndex >= 0) cursor.getString(titleIndex) else null
                    events.add(
                        Event(
                            title = title?.takeIf { it.isNotBlank() } ?: "(no title)",
                            beginMillis = if (beginIndex >= 0) cursor.getLong(beginIndex) else 0L,
                            endMillis = if (endIndex >= 0) cursor.getLong(endIndex) else 0L,
                            allDay = allDayIndex >= 0 && cursor.getInt(allDayIndex) == 1
                        )
                    )
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return events
    }

    fun formatTime(millis: Long): String {
        if (millis <= 0L) return ""
        return try {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
        } catch (_: Exception) {
            ""
        }
    }

    fun describe(event: Event): String {
        val time = if (event.allDay) "All day" else formatTime(event.beginMillis)
        return if (time.isEmpty()) event.title else "$time • ${event.title}"
    }
}
