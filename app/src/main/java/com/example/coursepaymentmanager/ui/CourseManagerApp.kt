package com.example.coursepaymentmanager.ui

import android.Manifest
import android.content.SharedPreferences
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.coursepaymentmanager.calendar.CalendarReader
import com.example.coursepaymentmanager.calendar.MatchedCalendarEvent
import com.example.coursepaymentmanager.data.Course
import com.example.coursepaymentmanager.data.CourseRepository
import com.example.coursepaymentmanager.data.PaymentType
import com.example.coursepaymentmanager.notifications.DailyCalendarCheckWorker
import com.example.coursepaymentmanager.notifications.NotificationHelper
import com.example.coursepaymentmanager.whatsapp.WhatsAppHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseManagerApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val repo = remember { CourseRepository(context) }

    var courses by remember { mutableStateOf(repo.getCourses()) }
    var hasCalendarPerm by remember { mutableStateOf(CalendarReader.hasCalendarPermission(context)) }
    var hasNotifPerm by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    var upcomingEvents by remember { mutableStateOf<List<MatchedCalendarEvent>>(emptyList()) }

    var editingCourse by remember { mutableStateOf<Course?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var historyCourse by remember { mutableStateOf<Course?>(null) }
    var deletingCourse by remember { mutableStateOf<Course?>(null) }

    fun refreshAll() {
        hasCalendarPerm = CalendarReader.hasCalendarPermission(context)
        hasNotifPerm = NotificationHelper.hasNotificationPermission(context)
        val latest = repo.getCourses()
        courses = latest
        upcomingEvents = if (hasCalendarPerm) {
            CalendarReader.getUpcomingMatchedEvents(context, latest)
        } else {
            emptyList()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshAll()
        if (CalendarReader.hasCalendarPermission(context)) {
            DailyCalendarCheckWorker.checkTodayAndNotify(context)
        }
    }

    // Reload automatically when SharedPreferences change (e.g., from notification button)
    DisposableEffect(repo) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            refreshAll()
        }
        repo.registerListener(listener)
        onDispose { repo.unregisterListener(listener) }
    }

    // Reload when returning to foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Prompt for Calendar + Notifications on first launch if missing
    LaunchedEffect(Unit) {
        val needed = buildList {
            if (!CalendarReader.hasCalendarPermission(context)) {
                add(Manifest.permission.READ_CALENDAR)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !NotificationHelper.hasNotificationPermission(context)
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        } else {
            refreshAll()
            DailyCalendarCheckWorker.checkTodayAndNotify(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Course Payment Manager", fontWeight = FontWeight.Bold)
                        Text(
                            text = "${courses.size} / 3 courses active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    TextButton(onClick = {
                        refreshAll()
                        DailyCalendarCheckWorker.checkTodayAndNotify(context)
                        Toast.makeText(context, "Calendar synced", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Sync Calendar")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editingCourse = null
                showAddDialog = true
            }) {
                Text("+", style = MaterialTheme.typography.headlineSmall)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!hasCalendarPerm || !hasNotifPerm) {
                item {
                    PermissionBanner(
                        hasCalendarPerm = hasCalendarPerm,
                        hasNotifPerm = hasNotifPerm,
                        onGrantClick = {
                            val needed = buildList {
                                if (!hasCalendarPerm) add(Manifest.permission.READ_CALENDAR)
                                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
                        }
                    )
                }
            }

            if (courses.isEmpty()) {
                item {
                    EmptyCoursesCard(
                        onAddClick = {
                            editingCourse = null
                            showAddDialog = true
                        }
                    )
                }
            } else {
                items(courses, key = { it.id }) { course ->
                    val nextEvent = upcomingEvents.firstOrNull { it.courseId == course.id }
                    val todayEvent = upcomingEvents.firstOrNull {
                        it.courseId == course.id &&
                            isToday(it.startMillis) &&
                            !repo.hasSessionOnDate(course, it.startMillis)
                    }

                    CourseCard(
                        course = course,
                        nextCalendarEvent = nextEvent,
                        todayPendingEvent = todayEvent,
                        onConfirmHeld = { eventMillis ->
                            val updated = repo.recordSessionOutcome(
                                courseId = course.id,
                                dateMillis = eventMillis,
                                held = true,
                                note = "Confirmed in app"
                            )
                            refreshAll()
                            if (updated != null && updated.isPaymentDue) {
                                NotificationHelper.showPaymentDueNotification(context, updated)
                            }
                        },
                        onMarkCancelled = { eventMillis ->
                            repo.recordSessionOutcome(
                                courseId = course.id,
                                dateMillis = eventMillis,
                                held = false,
                                note = "Cancelled in app"
                            )
                            refreshAll()
                        },
                        onShareWhatsApp = {
                            WhatsAppHelper.sharePaymentOnWhatsApp(context, course)
                        },
                        onConfirmPayment = {
                            repo.confirmPaymentAndReset(course.id)
                            refreshAll()
                            Toast.makeText(
                                context,
                                "Payment confirmed! Counter reset to 0/4.",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onEdit = {
                            editingCourse = course
                            showAddDialog = true
                        },
                        onHistory = { historyCourse = course },
                        onDelete = { deletingCourse = course }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showAddDialog) {
        AddEditCourseDialog(
            existingCourse = editingCourse,
            onDismiss = { showAddDialog = false },
            onSave = { saved ->
                repo.upsertCourse(saved)
                showAddDialog = false
                refreshAll()
                DailyCalendarCheckWorker.checkTodayAndNotify(context)
            }
        )
    }

    if (historyCourse != null) {
        CourseHistoryDialog(
            course = historyCourse!!,
            onDismiss = { historyCourse = null }
        )
    }

    if (deletingCourse != null) {
        AlertDialog(
            onDismissRequest = { deletingCourse = null },
            title = { Text("Delete Course?") },
            text = { Text("Remove \"${deletingCourse!!.name}\" and its session history?") },
            confirmButton = {
                Button(
                    onClick = {
                        repo.deleteCourse(deletingCourse!!.id)
                        deletingCourse = null
                        refreshAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCourse = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PermissionBanner(
    hasCalendarPerm: Boolean,
    hasNotifPerm: Boolean,
    onGrantClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Permissions Needed",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            val missing = buildList {
                if (!hasCalendarPerm) add("Read Calendar (to detect your course days automatically)")
                if (!hasNotifPerm) add("Notifications (for daily session & 4-session payment alerts)")
            }.joinToString("\n• ", prefix = "• ")
            Text(missing, style = MaterialTheme.typography.bodySmall)
            Button(onClick = onGrantClick) {
                Text("Allow Permissions")
            }
        }
    }
}

@Composable
private fun EmptyCoursesCard(onAddClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("No Courses Added Yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Tap + to add your 3 courses. Make sure each Course Name matches the event title in your Android Calendar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onAddClick) {
                Text("Add First Course")
            }
        }
    }
}

@Composable
private fun CourseCard(
    course: Course,
    nextCalendarEvent: MatchedCalendarEvent?,
    todayPendingEvent: MatchedCalendarEvent?,
    onConfirmHeld: (Long) -> Unit,
    onMarkCancelled: (Long) -> Unit,
    onShareWhatsApp: () -> Unit,
    onConfirmPayment: () -> Unit,
    onEdit: () -> Unit,
    onHistory: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM", Locale.ENGLISH) }
    val fullDateFormat = remember { SimpleDateFormat("EEE, dd MMM 'at' HH:mm", Locale.ENGLISH) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Name + Payment Type Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = course.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = if (course.paymentType == PaymentType.PRE_PAID) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Text(
                        text = course.paymentType.label,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "${course.trainingDay}  •  ${course.currency}${String.format(Locale.ENGLISH, "%.2f", course.amount)} / 4 sessions",
                style = MaterialTheme.typography.bodyMedium
            )

            // Calendar detection status
            if (nextCalendarEvent != null) {
                Text(
                    text = "Calendar: ${nextCalendarEvent.calendarTitle} (${fullDateFormat.format(Date(nextCalendarEvent.startMillis))})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text(
                    text = "No upcoming event matching \"${course.name}\" found in next 14 days.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Today's popup reminder inline banner
            if (todayPendingEvent != null && !course.isPaymentDue) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Course scheduled today! Was this session held?",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onConfirmHeld(todayPendingEvent.startMillis) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Held (+1)")
                            }
                            OutlinedButton(
                                onClick = { onMarkCancelled(todayPendingEvent.startMillis) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancelled")
                            }
                        }
                    }
                }
            }

            // 1 to 4 Progress Display
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Session Count: ${course.heldCount} / 4",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                LinearProgressIndicator(
                    progress = { (course.heldCount / 4f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val heldList = course.heldSessions
                    for (slot in 1..4) {
                        val session = heldList.getOrNull(slot - 1)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (session != null) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (session != null) "✓" else "$slot",
                                    color = if (session != null) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (session != null) dateFormat.format(Date(session.dateMillis)) else "—",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            // Main Action Buttons
            if (!course.isPaymentDue) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onConfirmHeld(todayPendingEvent?.startMillis ?: System.currentTimeMillis())
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Mark Held (+1)")
                    }
                    OutlinedButton(
                        onClick = {
                            onMarkCancelled(todayPendingEvent?.startMillis ?: System.currentTimeMillis())
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancelled")
                    }
                }
            } else {
                Text(
                    text = "4 sessions reached! Share payment details on WhatsApp, then confirm payment to restart from 1 to 4.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onShareWhatsApp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Share WhatsApp")
                    }
                    OutlinedButton(
                        onClick = onConfirmPayment,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Confirm Paid")
                    }
                }
            }

            // Footer utility actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onHistory) { Text("History") }
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private fun isToday(millis: Long): Boolean {
    val fmt = SimpleDateFormat("yyyyMMdd", Locale.ENGLISH)
    return fmt.format(Date(millis)) == fmt.format(Date())
}
