package com.example.coursepaymentmanager.data

import java.util.UUID

enum class PaymentType(val label: String) {
    PRE_PAID("Pre-paid"),
    POST_PAID("Post-paid")
}

data class SessionRecord(
    val id: String = UUID.randomUUID().toString(),
    val dateMillis: Long,
    val held: Boolean,
    val note: String = ""
)

data class PaymentRecord(
    val id: String = UUID.randomUUID().toString(),
    val paidAtMillis: Long,
    val amount: Double,
    val sessionDates: List<Long>
)

data class Course(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val trainingDay: String,
    val amount: Double,
    val currency: String = "€",
    val paymentType: PaymentType = PaymentType.POST_PAID,
    val contactName: String = "",
    val contactPhone: String = "",
    val currentCycleSessions: List<SessionRecord> = emptyList(),
    val paymentHistory: List<PaymentRecord> = emptyList(),
    val lastNotifiedEventStartMillis: Long? = null,
    val isPrePaidCycleFunded: Boolean = false
) {
    val heldSessions: List<SessionRecord>
        get() = currentCycleSessions.filter { it.held }.sortedBy { it.dateMillis }

    val heldCount: Int
        get() = heldSessions.size

    val isPaymentDue: Boolean
        get() = heldCount >= 4
}
