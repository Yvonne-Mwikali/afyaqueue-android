package com.afyaqueue.app.data.firebase

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class WriteDiagTest {
    private fun appointment(doctorId: String?) = mapOf(
        "hospitalId" to "afyacare-hospital", "patientId" to "p1", "patientName" to "Jane Doe", "patientPhone" to "",
        "serviceId" to "general-care", "doctorId" to doctorId, "scheduledAt" to Timestamp(Date(1_800_000_000_000)),
        "durationMinutes" to 20, "visitType" to "in-clinic", "status" to "booked",
    )

    @Test fun `any-doctor writes doctorId null, a specific doctor a string`() {
        val any = WriteDiag.describe("appointments/a1", appointment(null))
        val specific = WriteDiag.describe("appointments/a1", appointment("peter-otieno"))
        assertTrue(any.contains("doctorId=null"))
        assertTrue(specific.contains("doctorId=string:\"peter-otieno\""))
        // The only difference between the two appointment payloads.
        assertEquals(any.replace("doctorId=null", "doctorId=string:\"peter-otieno\""), specific)
        assertTrue(specific.contains("durationMinutes=int:20"))
        assertTrue(specific.contains("scheduledAt=timestamp:1800000000000"))
    }

    @Test fun `personal text is never logged`() {
        val line = WriteDiag.describe("appointments/a1", appointment("d"))
        assertFalse(line.contains("Jane"))
        assertTrue(line.contains("patientName=string:set"))
        assertTrue(line.contains("patientPhone=string:empty"))
    }
}
