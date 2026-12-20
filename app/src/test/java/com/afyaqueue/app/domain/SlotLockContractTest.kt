package com.afyaqueue.app.domain

import com.afyaqueue.app.domain.usecase.SlotLocks
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/**
 * The doctor/patient lock count the app writes must equal firestore.rules
 * blockCount(minutes) = (minutes + 14) / 15 (integer division) for every
 * duration a service may have (5..45). Before the 2026-11-16 rules fix the
 * rules computed math.ceil(minutes / 15) on ints, i.e. floor: a 20-minute
 * specific-doctor booking (2 locks) was refused.
 */
class SlotLockContractTest {
    private val start = Instant.ofEpochMilli(1_800_000_000_000 - 1_800_000_000_000 % 900_000)

    @Test fun `lock count matches the rules for every service duration`() {
        for (minutes in 5..45) {
            val rulesBlockCount = (minutes + 14) / 15
            assertEquals("duration $minutes", rulesBlockCount, SlotLocks.blockStarts(start, minutes).size)
        }
    }

    @Test fun `twenty minutes covers two blocks, fifteen minutes apart`() {
        val blocks = SlotLocks.blockStarts(start, 20)
        assertEquals(listOf(start.toEpochMilli(), start.toEpochMilli() + 900_000), blocks)
        assertEquals("peter-otieno_${start.toEpochMilli() + 900_000}", SlotLocks.doctorLockId("peter-otieno", blocks[1]))
    }
}
