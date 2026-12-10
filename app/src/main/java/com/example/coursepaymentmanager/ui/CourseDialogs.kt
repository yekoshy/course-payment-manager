package com.example.coursepaymentmanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.coursepaymentmanager.data.Course
import com.example.coursepaymentmanager.data.PaymentType
import com.example.coursepaymentmanager.data.SessionRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCourseDialog(
    existingCourse: Course?,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit
) {
    var name by remember { mutableStateOf(existingCourse?.name ?: "") }
    var trainingDay by remember { mutableStateOf(existingCourse?.trainingDay ?: "") }
    var amountText by remember {
        mutableStateOf(
            if (existingCourse != null && existingCourse.amount > 0) existingCourse.amount.toString() else ""
        )
    }
    var currency by remember { mutableStateOf(existingCourse?.currency ?: "€") }
    var paymentType by remember { mutableStateOf(existingCourse?.paymentType ?: PaymentType.POST_PAID) }
    var contactName by remember { mutableStateOf(existingCourse?.contactName ?: "") }
    var contactPhone by remember { mutableStateOf(existingCourse?.contactPhone ?: "") }

    val initialDates = remember {
        mutableStateListOf<Long>().apply {
            if (existingCourse != null) {
                addAll(existingCourse.heldSessions.map { it.dateMillis })
            }
        }
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val dateFormatter = remember { SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existingCourse == null) "Add New Course" else "Edit Course",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text("Course Name (matches Calendar title)") },
                    placeholder = { Text("e.g. Piano Lesson") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = trainingDay,
                    onValueChange = { trainingDay = it },
                    label = { Text("Day & Time of Training") },
                    placeholder = { Text("e.g. Mondays at 18:00") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { if (it.length <= 3) currency = it },
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.weight(0.3f)
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; validationError = null },
                        label = { Text("Amount (4 sessions)") },
                        placeholder = { Text("120") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }

                Text("Payment Type", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentType.entries.forEach { type ->
                        FilterChip(
                            selected = paymentType == type,
                            onClick = { paymentType = type },
                            label = { Text(type.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = contactName,
                    onValueChange = { contactName = it },
                    label = { Text("WhatsApp Contact Name") },
                    placeholder = { Text("e.g. Coach Alex") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it },
                    label = { Text("WhatsApp Phone (with country code)") },
                    placeholder = { Text("e.g. 491701234567") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Text(
                    text = "Previous / Completed Dates (${initialDates.size}/4)",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "First time using? Add past session dates so your 1-to-4 count starts accurately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                initialDates.sorted().forEach { millis ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("• ${dateFormatter.format(Date(millis))}")
                        TextButton(onClick = { initialDates.remove(millis) }) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                if (initialDates.size < 4) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Add Previous Session Date")
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsedAmount = amountText.replace(",", ".").toDoubleOrNull()
                if (name.isBlank()) {
                    validationError = "Please enter a course name."
                    return@Button
                }
                if (parsedAmount == null || parsedAmount <= 0.0) {
                    validationError = "Please enter a valid payment amount."
                    return@Button
                }

                val cancelledPreserved = existingCourse?.currentCycleSessions?.filter { !it.held }.orEmpty()
                val newHeldRecords = initialDates.sorted().map {
                    SessionRecord(dateMillis = it, held = true, note = "Entered manually")
                }

                val saved = (existingCourse ?: Course(name = name.trim(), trainingDay = "", amount = parsedAmount))
                    .copy(
                        name = name.trim(),
                        trainingDay = trainingDay.trim().ifBlank { "Check calendar" },
                        amount = parsedAmount,
                        currency = currency.trim().ifBlank { "€" },
                        paymentType = paymentType,
                        contactName = contactName.trim(),
                        contactPhone = contactPhone.trim(),
                        currentCycleSessions = cancelledPreserved + newHeldRecords
                    )
                onSave(saved)
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selected = datePickerState.selectedDateMillis
                    if (selected != null && initialDates.size < 4) {
                        initialDates.add(selected)
                    }
                    showDatePicker = false
                }) {
                    Text("Add Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun CourseHistoryDialog(
    course: Course,
    onDismiss: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
    val cancelled = course.currentCycleSessions.filter { !it.held }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${course.name} — History", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Payment History", style = MaterialTheme.typography.titleSmall)
                if (course.paymentHistory.isEmpty()) {
                    Text(
                        "No completed 4-session payments recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    course.paymentHistory.forEach { payment ->
                        Text(
                            text = "Paid ${course.currency}${String.format(Locale.ENGLISH, "%.2f", payment.amount)} on ${dateFormat.format(Date(payment.paidAtMillis))}",
                            fontWeight = FontWeight.SemiBold
                        )
                        val sessionsStr = payment.sessionDates.joinToString(", ") {
                            dateFormat.format(Date(it))
                        }
                        if (sessionsStr.isNotEmpty()) {
                            Text(
                                "Sessions: $sessionsStr",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        HorizontalDivider()
                    }
                }

                if (cancelled.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Cancelled Dates (Current Cycle)", style = MaterialTheme.typography.titleSmall)
                    cancelled.forEach {
                        Text(
                            "• ${dateFormat.format(Date(it.dateMillis))} (${it.note.ifBlank { "Cancelled" }})",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
