package com.example.healtapp.data.healthconnect

import com.example.healtapp.data.network.dto.dataimport.ImportBatchResponseDto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HealthConnectFeedTest {
    @Test fun tokenPrecedesSnapshotAndFailedPageReplays() = runBlocking {
        var saved: FeedCursor? = null
        val order = mutableListOf<String>()
        suspend fun run(fail: Boolean) = drainFeed(saved,
            begin = { order += "token"; FeedCursor("t0", scanEnd = "cut") },
            read = {
                order += it.scanEnd ?: it.token
                if (it.scanEnd != null) FeedPage(FeedCursor(it.token), true)
                else FeedPage(FeedCursor("t1"), false)
            },
            deliver = { if (fail && !it.more) error("network") },
            save = { saved = it },
        )
        assertTrue(runCatching { run(true) }.isFailure)
        assertEquals(FeedCursor("t0"), saved)
        run(false)
        assertEquals(listOf("token", "cut", "t0", "t0"), order)
        assertEquals("t1", saved?.token)
    }

    @Test fun expiredTokenBootstrapsOnceAndRepeatedExpiryStops() = runBlocking {
        var renewals = 0
        val failure = runCatching {
            drainFeed(FeedCursor("expired"), begin = { renewals++; FeedCursor("new") },
                read = { null }, deliver = { fail() }, save = {})
        }
        assertTrue(failure.isFailure)
        assertEquals(1, renewals)
    }

    @Test fun legacyPartialAndFailedAcknowledgementsNeverAdvance() {
        assertFalse(ImportBatchResponseDto().acknowledges(1))
        assertFalse(ImportBatchResponseDto(applied = 1).acknowledges(2))
        assertFalse(ImportBatchResponseDto(applied = 1, errors = listOf("invalid")).acknowledges(1))
        assertTrue(ImportBatchResponseDto(applied = 1).acknowledges(1))
    }
}
