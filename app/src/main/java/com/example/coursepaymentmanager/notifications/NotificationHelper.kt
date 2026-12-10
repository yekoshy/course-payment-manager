package com.example.coursepaymentmanager.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.coursepaymentmanager.MainActivity
import com.example.coursepaymentmanager.data.Course
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NotificationHelper {

    const val CHANNEL_DAILY_CHECK = "course_daily_check"
    const val CHANNEL_PAYMENT_DUE = "course_payment_due"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun createNotificationChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val dailyChannel = NotificationChannel(
            CHANNEL_DAILY_CHECK,
            "Daily Course Check",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Popup reminder on course days to confirm session was held"
        }

        val paymentChannel = NotificationChannel(
            CHANNEL_PAYMENT_DUE,
            "4-Session Payment Ready",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alert after 4 sessions to share payment on WhatsApp"
        }

        manager.createNotificationChannel(dailyChannel)
        manager.createNotificationChannel(paymentChannel)
    }

    fun showDailyCoursePopup(
        context: Context,
        course: Course,
        eventStartMillis: Long,
        calendarTitle: String
    ) {
        if (!hasNotificationPermission(context)) return

        val timeText = SimpleDateFormat("HH:mm", Locale.ENGLISH).format(Date(eventStartMillis))
        val notifId = course.id.hashCode() and 0x7FFFFFFF

        val heldIntent = Intent(context, SessionActionReceiver::class.java).apply {
            action = SessionActionReceiver.ACTION_HELD
            putExtra(SessionActionReceiver.EXTRA_COURSE_ID, course.id)
            putExtra(SessionActionReceiver.EXTRA_EVENT_MILLIS, eventStartMillis)
            putExtra(SessionActionReceiver.EXTRA_NOTIF_ID, notifId)
        }
        val cancelIntent = Intent(context, SessionActionReceiver::class.java).apply {
            action = SessionActionReceiver.ACTION_CANCELLED
            putExtra(SessionActionReceiver.EXTRA_COURSE_ID, course.id)
            putExtra(SessionActionReceiver.EXTRA_EVENT_MILLIS, eventStartMillis)
            putExtra(SessionActionReceiver.EXTRA_NOTIF_ID, notifId)
        }
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val heldPending = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 1,
            heldIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelPending = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 2,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPending = PendingIntent.getActivity(
            context,
            notifId * 10 + 3,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY_CHECK)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle("Course Today: ${course.name}")
            .setContentText("$calendarTitle at $timeText — Confirm session (${course.heldCount}/4)")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "\"$calendarTitle\" is on your calendar today at $timeText. " +
                        "Please confirm if the session will be held (currently ${course.heldCount} of 4)."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .addAction(0, "Held (+1)", heldPending)
            .addAction(0, "Cancelled", cancelPending)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    fun showPaymentDueNotification(context: Context, course: Course) {
        if (!hasNotificationPermission(context)) return

        val notifId = (course.id.hashCode() and 0x0FFFFFFF) + 50000

        val shareIntent = Intent(context, SessionActionReceiver::class.java).apply {
            action = SessionActionReceiver.ACTION_SHARE_WHATSAPP
            putExtra(SessionActionReceiver.EXTRA_COURSE_ID, course.id)
            putExtra(SessionActionReceiver.EXTRA_NOTIF_ID, notifId)
        }
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val sharePending = PendingIntent.getBroadcast(
            context,
            notifId + 1,
            shareIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPending = PendingIntent.getActivity(
            context,
            notifId + 2,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_PAYMENT_DUE)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("4 Sessions Completed: ${course.name}")
            .setContentText("Tap to share payment (${course.currency}${course.amount}) on WhatsApp.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(sharePending)
            .setAutoCancel(true)
            .addAction(0, "Share on WhatsApp", sharePending)
            .addAction(0, "Open App", openPending)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }
}
