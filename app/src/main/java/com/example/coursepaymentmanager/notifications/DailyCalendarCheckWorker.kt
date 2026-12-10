package com.example.coursepaymentmanager.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.coursepaymentmanager.calendar.CalendarReader
import com.example.coursepaymentmanager.data.CourseRepository
import java.util.concurrent.TimeUnit

class DailyCalendarCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        checkTodayAndNotify(applicationContext)
        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "daily_course_calendar_check"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyCalendarCheckWorker>(
                2, TimeUnit.HOURS
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun runImmediateCheck(context: Context) {
            val request = OneTimeWorkRequestBuilder<DailyCalendarCheckWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }

        fun checkTodayAndNotify(context: Context) {
            NotificationHelper.createNotificationChannels(context)
            val repo = CourseRepository(context)
            val courses = repo.getCourses()
            if (courses.isEmpty()) return

            val todaysMatches = CalendarReader.getTodaysMatchedEvents(context, courses)
            for (match in todaysMatches) {
                val course = repo.getCourseById(match.courseId) ?: continue
                val alreadyNotified = course.lastNotifiedEventStartMillis == match.startMillis
                val alreadyRecordedToday = repo.hasSessionOnDate(course, match.startMillis)

                if (!alreadyNotified && !alreadyRecordedToday && !course.isPaymentDue) {
                    NotificationHelper.showDailyCoursePopup(
                        context = context,
                        course = course,
                        eventStartMillis = match.startMillis,
                        calendarTitle = match.calendarTitle
                    )
                    repo.markEventNotified(course.id, match.startMillis)
                }
            }
        }
    }
}
