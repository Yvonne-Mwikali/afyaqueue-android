package com.afyaqueue.app.domain.usecase

import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.model.StaffQueueEntry
import java.time.Instant

/**
 * Staff/doctor queue actions and the only transitions allowed (enforced
 * again by firestore.rules, reference: queue-actions.ts).
 */
enum class QueueAction(val id: String, val label: String, val from: QueueStatus, val to: QueueStatus) {
    Call("call", "Call", QueueStatus.Waiting, QueueStatus.Called),
    CallAgain("call-again", "Call Again", QueueStatus.Called, QueueStatus.Called),
    Hold("hold", "Put on Hold", QueueStatus.Called, QueueStatus.Held),
    Resume("resume", "Resume", QueueStatus.Held, QueueStatus.Waiting),
    Start("start", "Start Service", QueueStatus.Called, QueueStatus.InService),
    UndoStart("undo-start", "Undo Start", QueueStatus.InService, QueueStatus.Called),
    Complete("complete", "Complete", QueueStatus.InService, QueueStatus.Completed),
    NoShow("no-show", "No Show", QueueStatus.Called, QueueStatus.NoShow),
}

enum class HoldReason(val id: String, val label: String) {
    NotPresent("not-present", "Not present"),
    SteppedOut("stepped-out", "Stepped out"),
    Other("other", "Other"),
}

object QueueRules {
    const val UNDO_START_WINDOW_MS = 2 * 60_000L

    /** One primary action (on the row) and the rest in a menu. */
    fun actionsFor(entry: StaffQueueEntry, now: Instant = Instant.now()): Pair<QueueAction?, List<QueueAction>> =
        when (entry.status) {
            QueueStatus.Waiting -> QueueAction.Call to emptyList()
            QueueStatus.Called -> QueueAction.Start to listOf(QueueAction.CallAgain, QueueAction.Hold, QueueAction.NoShow)
            QueueStatus.Held -> QueueAction.Resume to emptyList()
            QueueStatus.InService -> {
                val started = entry.serviceStartedAt?.toEpochMilli() ?: 0
                QueueAction.Complete to if (now.toEpochMilli() - started < UNDO_START_WINDOW_MS) listOf(QueueAction.UndoStart) else emptyList()
            }
            else -> null to emptyList()
        }

    /**
     * Operational order (rules 10–11): on-time patients by scheduled time,
     * late arrivals by check-in time, one timeline; ties by queue number.
     */
    fun inOrder(entries: List<StaffQueueEntry>): List<StaffQueueEntry> = entries.sortedWith(
        compareBy<StaffQueueEntry> {
            (if (it.scheduledPriority) it.scheduledAt else it.checkedInAt)?.toEpochMilli() ?: Long.MAX_VALUE
        }.thenBy { it.queueNumber }
    )

    fun callOrder(entries: List<StaffQueueEntry>) = inOrder(entries.filter { it.status == QueueStatus.Waiting })

    fun active(entries: List<StaffQueueEntry>) =
        entries.filter { it.status != QueueStatus.Completed && it.status != QueueStatus.NoShow }

    /** Patient-facing notification for a queue action, or null when not told. */
    fun notice(action: QueueAction, queueNumber: Int, serviceName: String?, hospitalName: String?): Triple<String, String, String>? {
        val service = serviceName ?: "your service"
        val hospital = hospitalName ?: "The hospital"
        return when (action) {
            QueueAction.Call -> Triple("queue-called", "It's your turn", "Please head to $service. Queue #$queueNumber is being called.")
            QueueAction.CallAgain -> Triple("queue-called-again", "You're being called again", "$hospital has called you again. Please head to $service (Queue #$queueNumber).")
            QueueAction.Hold -> Triple("queue-held", "Your place is being held", "Your queue place is being held. Staff will call you again.")
            QueueAction.Resume -> Triple("queue-resumed", "You're back in the queue", "You're back in the $service queue as #$queueNumber. We'll let you know when it's your turn.")
            else -> null
        }
    }
}
