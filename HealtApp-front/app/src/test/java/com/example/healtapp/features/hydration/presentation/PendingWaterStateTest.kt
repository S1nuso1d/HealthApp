package com.example.healtapp.features.hydration.presentation

import com.example.healtapp.data.network.offline.OfflineAction
import com.example.healtapp.data.network.offline.OfflineScope
import com.example.healtapp.data.network.offline.buildOfflineReplayRequest
import com.example.healtapp.data.preferences.PendingHydrationOp
import com.google.gson.Gson
import java.time.LocalDate
import okhttp3.Request
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Test

class PendingWaterStateTest {
    private val session = OfflineScope("https://fixture.invalid/", 21)
    private val date = LocalDate.of(2026, 12, 22)
    private val gson = Gson()
    private val queuedAt = 1_800_000_000_000L

    private fun action(id: String = "fixture-water-1", day: LocalDate = date) = OfflineAction(
        id = id,
        path = "hydration/",
        method = "POST",
        body = """{"amount_ml":250,"record_time":"${day}T08:30:00"}""",
        scope = session,
        timestamp = queuedAt,
    )

    @Test
    fun queuedWaterReappearsAfterRelaunchAndIsReplacedByConfirmedTotalAfterReplay() {
        val saved = listOf(action())
        val pending = pendingWaterForSession(saved, emptyList(), session, date, gson, nowMillis = queuedAt)
        assertEquals(PendingWaterState(queuedCount = 1, todayMl = 250), pending)
        assertEquals(0, HydrationUiState(pendingWater = pending).waterToday)
        assertEquals(500, HydrationUiState(confirmedWaterToday = 500, pendingWater = pending).waterToday)
        // If a server has accepted the write but its response was lost, never add it twice.
        assertEquals(750, HydrationUiState(confirmedWaterToday = 750, pendingWater = pending).waterToday)

        // The worker removes an item only on success and the next server snapshot includes it.
        val acknowledged = pendingWaterForSession(emptyList(), emptyList(), session, date, gson, nowMillis = queuedAt)
        assertEquals(PendingWaterState(), acknowledged)
        assertEquals(750, HydrationUiState(confirmedWaterToday = 750, pendingWater = acknowledged).waterToday)
    }

    @Test
    fun nutritionProjectionIgnoresOtherOwnersOriginsEditsAndPreviousDayVolume() {
        val saved = listOf(
            action(),
            action("previous", date.minusDays(1)),
            action("foreign-owner").copy(scope = session.copy(userId = 22)),
            action("foreign-server").copy(scope = session.copy(origin = "https://other.invalid/")),
            action("unsigned").copy(scope = null),
            action("edit").copy(method = "PUT"),
            action("other").copy(path = "meal/"),
            action("rejected").copy(rejectedHttpStatus = 422),
        )
        val legacy = listOf(
            PendingHydrationOp(250, "${date}T08:30:00", session, "fixture-water-1", enqueuedAtMillis = queuedAt),
            PendingHydrationOp(125, "${date}T09:30:00", session, "legacy-125", enqueuedAtMillis = queuedAt),
            PendingHydrationOp(999, "${date}T09:30:00", session, "unknown-age"),
        )
        assertEquals(
            PendingWaterState(queuedCount = 3, todayMl = 375, rejectedCount = 1, ageReviewCount = 1),
            pendingWaterForSession(saved, legacy, session, date, gson, nowMillis = queuedAt),
        )
        assertEquals(PendingWaterState(), pendingWaterForSession(saved, legacy, null, date, gson, nowMillis = queuedAt))
    }

    @Test
    fun reconnectRetriesReuseSameIdempotencyKeyAndRecordPayload() {
        val action = action()
        val first = buildOfflineReplayRequest(session, action)
        val retry = buildOfflineReplayRequest(session, action.copy())
        assertEquals("https://fixture.invalid/hydration/", first.url.toString())
        assertEquals("POST", first.method)
        assertEquals(action.id, first.header("Idempotency-Key"))
        assertEquals(first.header("Idempotency-Key"), retry.header("Idempotency-Key"))
        fun body(request: Request) = Buffer().also { request.body!!.writeTo(it) }.readUtf8()
        assertEquals(action.body, body(first))
        assertEquals(body(first), body(retry))
    }
}
