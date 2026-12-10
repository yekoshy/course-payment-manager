import android.content.Context
import android.content.Intent
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun sharePaymentOnWhatsApp(context: Context, course: Course) {
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    val formattedDates = course.confirmedDates.joinToString("\n") { "• ${dateFormat.format(Date(it))}" }

    val label = if (course.paymentType == PaymentType.PRE_PAID) "upcoming" else "completed"
    val message = """
        Hello! 4 sessions have been completed for *${course.name}*.
        
        Sessions:
        $formattedDates
        
        Amount due ($label 4 sessions): ${course.currency}${course.amount}
        Please let me know once payment is done. Thank you!
    """.trimIndent()

    val cleanPhone = course.whatsappPhone.filter { it.isDigit() }
    val url = "https://wa.me/$cleanPhone?text=${Uri.encode(message)}"

    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    context.startActivity(intent)
}
