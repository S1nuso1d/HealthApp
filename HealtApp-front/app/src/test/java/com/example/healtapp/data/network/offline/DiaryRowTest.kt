package com.example.healtapp.data.network.offline

import com.google.gson.JsonObject
import org.junit.Assert.*
import org.junit.Test

class DiaryRowTest {
    private fun body(amount: Int) = JsonObject().apply { addProperty("amount_ml", amount) }

    @Test fun unsentCreateCanBeEditedThenCancelled() {
        val row = DiaryRow().stage(body(10))!!.stage(body(20))!!
        assertEquals(body(20), row.pending.single().body)
        assertNull(row.stage(null))
    }

    @Test fun lostResponsePreservesOriginalKeyBodyAndFollowUp() {
        val row = DiaryRow().stage(body(10))!!.attempt()
        val key = row.pending.single().key
        val edited = row.stage(body(20))!!.attempt()
        assertEquals(key, edited.pending.first().key)
        assertEquals(body(10), edited.pending.first().body)
        assertNotEquals(key, edited.pending.last().key)
        val ack = edited.acknowledge(key, server(8, 1))!!
        assertEquals(8, ack.serverId)
        assertEquals(1, ack.revision)
        assertEquals(body(20), ack.pending.single().body)
        assertEquals(body(20), ack.value)
        assertEquals(ack, ack.acknowledge(key, server(8, 1)))
    }

    @Test fun deleteAfterUncertainCreateWaitsForServerId() {
        val created = DiaryRow().stage(body(5))!!.attempt()
        val deleted = created.stage(null)!!
        assertNull(deleted.value)
        val row = deleted.acknowledge(created.pending.first().key, server(4, 3))!!
        assertEquals(4, row.serverId)
        assertNull(row.value)
        assertNull(row.acknowledge(row.pending.single().key, null))
    }

    @Test fun conflictIsRetainedUntilExplicitResolution() {
        val row = DiaryRow(7, 2, server(7, 2)).stage(body(33))!!.attempt()
        val conflict = row.reject(row.pending.first().key, 412)
        assertEquals(412, conflict.conflict)
        assertEquals(body(33), conflict.value)
        assertEquals(2, conflict.revision)
        assertFalse(conflict.ready)
    }

    @Test fun transientErrorsDoNotDiscardData() {
        for (code in listOf(401, 408, 425, 429, 500, 503)) assertTrue(retryDiary(code))
        for (code in listOf(400, 404, 409, 412, 422)) assertFalse(retryDiary(code))
    }

    private fun server(id: Int, revision: Int) = JsonObject().apply {
        addProperty("id", id)
        addProperty("revision", revision)
    }
}
