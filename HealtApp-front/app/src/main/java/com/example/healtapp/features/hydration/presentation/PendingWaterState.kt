package com.example.healtapp.features.hydration.presentation

import com.example.healtapp.data.network.dto.hydration.CreateHydrationRequestDto
import com.example.healtapp.data.network.offline.OfflineAction
import com.example.healtapp.data.network.offline.OfflineScope
import com.example.healtapp.data.network.offline.canReplayOffline
import com.example.healtapp.data.network.offline.requiresOfflineAgeReview
import com.example.healtapp.data.preferences.PendingHydrationOp
import com.google.gson.Gson
import java.time.LocalDate
import java.time.LocalDateTime

data class PendingWaterState(
    val queuedCount: Int = 0,
    val todayMl: Int = 0,
    val rejectedCount: Int = 0,
    val ageReviewCount: Int = 0,
)

internal fun pendingWaterForSession(
    actions: List<OfflineAction>,
    legacy: List<PendingHydrationOp>,
    session: OfflineScope?,
    today: LocalDate,
    gson: Gson,
    nowMillis: Long = System.currentTimeMillis(),
): PendingWaterState {
    var count = 0
    var ml = 0
    var rejected = 0
    var ageReview = 0
    val seen = mutableSetOf<String>()

    fun add(id: String, amount: Int, recordTime: String?, rejectedStatus: Int?, heldForAge: Boolean) {
        if (amount <= 0 || !seen.add(id)) return
        if (heldForAge) {
            ageReview++
            return
        }
        val date = recordTime?.let { runCatching { LocalDateTime.parse(it).toLocalDate() }.getOrNull() }
        if (date == null) return
        if (rejectedStatus != null) {
            rejected++
        } else {
            count++
            if (date == today) ml += amount
        }
    }

    actions.asSequence()
        .filter { it.method.equals("POST", ignoreCase = true) && it.path.trim('/') == "hydration" }
        .filter { canReplayOffline(it.scope, session) }
        .forEach { action ->
            val request = runCatching { gson.fromJson(action.body, CreateHydrationRequestDto::class.java) }.getOrNull()
            if (request != null) add(
                action.id, request.amount_ml, request.record_time, action.rejectedHttpStatus,
                requiresOfflineAgeReview(action.timestamp, action.ageReviewRequired, nowMillis),
            )
        }
    legacy.filter { canReplayOffline(it.scope, session) }.forEach { op ->
        op.id?.let {
            add(
                it, op.amountMl, op.recordTime, null,
                requiresOfflineAgeReview(op.enqueuedAtMillis, op.ageReviewRequired, nowMillis),
            )
        }
    }
    return PendingWaterState(queuedCount = count, todayMl = ml, rejectedCount = rejected, ageReviewCount = ageReview)
}
