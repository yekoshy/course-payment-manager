package com.example.coursepaymentmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.example.coursepaymentmanager.notifications.DailyCalendarCheckWorker
import com.example.coursepaymentmanager.notifications.NotificationHelper
import com.example.coursepaymentmanager.ui.CourseManagerApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        NotificationHelper.createNotificationChannels(this)
        DailyCalendarCheckWorker.schedulePeriodic(this)

        setContent {
            MaterialTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    CourseManagerApp()
                }
            }
        }
    }
}
