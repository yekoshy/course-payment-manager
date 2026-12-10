package com.example.coursepaymentmanager.whatsapp

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.coursepaymentmanager.data.Course
import com.example.coursepaymentmanager.data.PaymentType
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WhatsAppHelper {

    fun buildPaymentMessage(course: Course): String {
        val dateFormat = SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH)
        val datesText = course.heldSessions.mapIndexed { index, session ->
            "${index + 1}. ${dateFormat.format(Date(session.dateMillis))}"
        }.joinToString("\n")

        val amountFormatted = NumberFormat.getNumberInstance(Locale.ENGLISH).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }.format(course.amount)

        val cycleDescription = if (course.paymentType == PaymentType.PRE_PAID) {
            "4 sessions completed — payment for the next 4 sessions (Pre-paid)"
        } else {
            "4 sessions completed (Post-paid)"
        }

        val greeting = if (course.contactName.isNotBlank()) {
            "Hello ${course.contactName.trim()},"
        } else {
            "Hello,"
        }

        return """
            $greeting
            
            Here is the payment summary for *${course.name}*:
            $cycleDescription
            
            Confirmed session dates:
            $datesText
            
            *Total Amount Due:* ${course.currency}$amountFormatted
            
            Please let me know once the payment is completed. Thank you!
        """.trimIndent()
    }

    fun sharePaymentOnWhatsApp(context: Context, course: Course) {
        val message = buildPaymentMessage(course)
        val cleanPhone = course.contactPhone.filter { it.isDigit() }

        if (cleanPhone.isNotEmpty()) {
            val url = "https://wa.me/$cleanPhone?text=${Uri.encode(message)}"
            val directIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(directIntent)
                return
            } catch (_: ActivityNotFoundException) {
                // Fall back to standard share sheet below
            }
        }

        val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            context.startActivity(fallbackIntent)
        } catch (_: ActivityNotFoundException) {
            val genericChooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                },
                "Share payment details"
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(genericChooser)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "No messaging app found to share.", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
