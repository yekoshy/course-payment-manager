import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

fun showCourseCheckNotification(context: Context, courseId: Long, courseName: String) {
    val heldIntent = Intent(context, SessionActionReceiver::class.java).apply {
        action = "ACTION_HELD"
        putExtra("COURSE_ID", courseId)
    }
    val cancelIntent = Intent(context, SessionActionReceiver::class.java).apply {
        action = "ACTION_CANCELLED"
        putExtra("COURSE_ID", courseId)
    }

    val heldPending = PendingIntent.getBroadcast(
        context, courseId.toInt() * 10 + 1, heldIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val cancelPending = PendingIntent.getBroadcast(
        context, courseId.toInt() * 10 + 2, cancelIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notification = NotificationCompat.Builder(context, "COURSE_CHANNEL")
        .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
        .setContentTitle("Course Today: $courseName")
        .setContentText("Please confirm if today's session will be held.")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .addAction(0, "Held (Count +1)", heldPending)
        .addAction(0, "Cancelled", cancelPending)
        .build()

    NotificationManagerCompat.from(context).notify(courseId.toInt(), notification)
}
