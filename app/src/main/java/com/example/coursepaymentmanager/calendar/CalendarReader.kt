package com.example.coursepaymentmanager.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.example.coursepaymentmanager.data.Course
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class MatchedCalendarEvent(
    val courseId: String,
    val courseName: String,
    val calendarTitle: String,
    val startMillis: Long,
    val endMillis: Long,
    val isAllDay: Boolean
)

object CalendarReader {

    fun hasCalendarPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getTodaysMatchedEvents(context: Context, courses: List<Course>): List<MatchedCalendarEvent> {
        val today = LocalDate.now()
        return getMatchedEventsInRange(context, courses, today, today)
    }

    fun getUpcomingMatchedEvents(
        context: Context,
        courses: List<Course>,
        daysAhead: Long = 14
    ): List<MatchedCalendarEvent> {
        val today = LocalDate.now()
        return getMatchedEventsInRange(context, courses, today, today.plusDays(daysAhead))
    }

    private fun getMatchedEventsInRange(
        context: Context,
        courses: List<Course>,
        fromDate: LocalDate,
        toDate: LocalDate
    ): List<MatchedCalendarEvent> {
        if (!hasCalendarPermission(context) || courses.isEmpty()) return emptyList()

        val zone = ZoneId.systemDefault()
        // Query slightly wider window to safely catch UTC all-day events
        val queryStart = fromDate.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val queryEnd = toDate.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, queryStart)
        ContentUris.appendId(builder, queryEnd)

        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY
        )

        val matches = mutableListOf<MatchedCalendarEvent>()

        try {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val title = cursor.getString(0)?.trim().orEmpty()
                    if (title.isEmpty()) continue

                    val begin = cursor.getLong(1)
                    val end = cursor.getLong(2)
                    val allDay = cursor.getInt(3) == 1

                    val eventDate = if (allDay) {
                        Instant.ofEpochMilli(begin).atZone(ZoneOffset.UTC).toLocalDate()
                    } else {
                        Instant.ofEpochMilli(begin).atZone(zone).toLocalDate()
                    }

                    if (eventDate.isBefore(fromDate) || eventDate.isAfter(toDate)) continue

                    for (course in courses) {
                        val courseKey = course.name.trim()
                        if (courseKey.isNotEmpty() && title.contains(courseKey, ignoreCase = true)) {
                            val normalizedStart = if (allDay) {
                                eventDate.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
                            } else {
                                begin
                            }
                            matches.add(
                                MatchedCalendarEvent(
                                    courseId = course.id,
                                    courseName = course.name,
                                    calendarTitle = title,
                                    startMillis = normalizedStart,
                                    endMillis = end,
                                    isAllDay = allDay
                                )
                            )
                        }
                    }
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        }

        return matches
    }
}
