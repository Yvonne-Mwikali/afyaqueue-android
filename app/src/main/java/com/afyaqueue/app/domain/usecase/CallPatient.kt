package com.afyaqueue.app.domain.usecase

/**
 * "Call patient": opens the phone's dialer (ACTION_DIAL) with the patient's
 * callback number. A phone call, not a queue action: it never changes queue
 * status. Each attempt is recorded in callLogs; a record means the dialer
 * opened, never that the call connected (reference: call-patient.ts).
 */
data class CallTarget(
    val appointmentId: String,
    /** Null before check-in. */
    val queueEntryId: String?,
    val queueNumber: Int?,
    val patientId: String,
    val patientName: String,
    /** "" when the patient gave no number. */
    val patientPhone: String,
)

object CallRules {
    /** Dialable "tel:" number for a stored phone, or null when it can't be dialled (7–15 digits). */
    fun dialNumber(phone: String): String? {
        val trimmed = phone.trim()
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 7 || digits.length > 15) return null
        return (if (trimmed.startsWith("+")) "+" else "") + digits
    }
}
