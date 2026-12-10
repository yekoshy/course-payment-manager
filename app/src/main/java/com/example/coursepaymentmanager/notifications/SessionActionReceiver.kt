package com.example.coursepaymentmanager.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.coursepaymentmanager.data.CourseRepository
import com.example.coursepaymentmanager.whatsapp.WhatsAppHelper

class SessionActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val courseId = intent.getStringExtra(EXTRA_COURSE_ID) ?: return
        val eventMillis = intent.getLongExtra(EXTRA_EVENT_MILLIS, System.currentTimeMillis())
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1)

        if (notifId != -1) {
            NotificationManagerCompat.from(context).cancel(notifId)
        }

        val repo = CourseRepository(context)

        when (intent.action) {
            ACTION_HELD -> {
                val updated = repo.recordSessionOutcome(
                    courseId = courseId,
                    dateMillis = eventMillis,
                    held = true,
                    note = "Confirmed from notification"
                )
                if (updated != null && updated.isPaymentDue) {
                    NotificationHelper.showPaymentDueNotification(context, updated)
                }
            }

            ACTION_CANCELLED -> {
                repo.recordSessionOutcome(
                    courseId = courseId,
                    dateMillis = eventMillis,
                    held = false,
                    note = "Cancelled"
                )
            }

            ACTION_SHARE_WHATSAPP -> {
                val course = repo.getCourseById(courseId) ?: return
                WhatsAppHelper.sharePaymentOnWhatsApp(context, course)
            }
        }
    }

    companion object {
        const val ACTION_HELD = "com.example.coursepaymentmanager.ACTION_HELD"
        const val ACTION_CANCELLED = "com.example.coursepaymentmanager.ACTION_CANCELLED"
        const val ACTION_SHARE_WHATSAPP = "com.example.coursepaymentmanager.ACTION_SHARE_WHATSAPP"

        const val EXTRA_COURSE_ID = "extra_course_id"
        const val EXTRA_EVENT_MILLIS = "extra_event_millis"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}
