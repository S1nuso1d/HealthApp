package com.example.healtapp.data.repository

import kotlinx.coroutines.runBlocking
import okhttp3.Headers.Companion.headersOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class HistoryPagesTest {
    private data class Row(val id: Int, val user: Int = 1)

    @Test
    fun offsetCountsRawRowsAndOverlapIsShownOnce() = runBlocking {
        val offsets = mutableListOf<Int>()
        val result = historyPages(Row::id, Row::user) { _, offset ->
            offsets.add(offset)
            when (offset) {
                0 -> Response.success(listOf(Row(4), Row(3)), headersOf("X-Has-More", "true"))
                2 -> Response.success(listOf(Row(3), Row(2)), headersOf("X-Has-More", "true"))
                4 -> Response.success(listOf(Row(1)))
                else -> error("Unexpected offset")
            }
        }
        assertEquals(listOf(0, 2, 4), offsets)
        assertEquals(listOf(4, 3, 2, 1), result.getOrThrow().map { it.id })
    }

    @Test
    fun inconsistentPagesDoNotPublishPartialHistory() = runBlocking {
        for (second in listOf(Row(3), Row(2, 2))) {
            val result = historyPages(Row::id, Row::user) { _, offset ->
                val row = if (offset == 0) Row(3) else second
                Response.success(listOf(row), headersOf("X-Has-More", "true"))
            }
            assertTrue(result.isFailure)
        }
    }
}
