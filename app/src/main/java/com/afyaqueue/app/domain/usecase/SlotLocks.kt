package com.afyaqueue.app.domain.usecase

import java.time.Instant

/**
 * Slot locks keep booking conflict-free without server code (enforced by
 * firestore.rules): doctorSlots/{doctorId}_{blockStartMillis} per 15-minute
 * block (rule 8) and patientSlots/{patientId}_{startMillis} (rule 7).
 * Locks are create-only, so a taken slot fails the whole write.
 */
object SlotLocks {
    const val BLOCK_MINUTES = 15
    private const val BLOCK_MS = BLOCK_MINUTES * 60_000L

    fun isOnGrid(start: Instant): Boolean = start.toEpochMilli() % BLOCK_MS == 0L

    fun blockStarts(start: Instant, durationMinutes: Int): List<Long> {
        val count = (durationMinutes + BLOCK_MINUTES - 1) / BLOCK_MINUTES
        return List(count) { start.toEpochMilli() + it * BLOCK_MS }
    }

    fun doctorLockId(doctorId: String, blockMs: Long) = "${doctorId}_$blockMs"
    fun patientLockId(patientId: String, startMs: Long) = "${patientId}_$startMs"

    /** Reschedule: blocks to release and to take; blocks both times cover stay as they are. */
    fun doctorBlockChanges(from: Instant, to: Instant, durationMinutes: Int): Pair<List<Long>, List<Long>> {
        val before = blockStarts(from, durationMinutes)
        val after = blockStarts(to, durationMinutes)
        return before.filterNot { it in after } to after.filterNot { it in before }
    }
}
