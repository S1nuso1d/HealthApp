package com.example.healtapp.features.hydration.presentation

import com.example.healtapp.data.network.dto.hydration.CreateHydrationRequestDto
import com.example.healtapp.data.network.offline.OfflineAction
import com.example.healtapp.data.network.offline.OfflineScope
import com.example.healtapp.data.network.offline.canReplayOffline
import com.example.healtapp.data.preferences.PendingHydrationOp
import com.google.gson.Gson
import java.time.LocalDate
import java.time.LocalDateTime

data class PendingWaterState(
    val queuedCount: Int = 0,
    val todayMl: Int = 0,
    val rejectedCount: Int = 0,
)

internal fun pendingWaterForSession(
    actions: List<OfflineAction>,
    legacy: List<PendingHydrationOp>,
    session: OfflineScope?,
    today: LocalDate,
    gson: Gson,
): PendingWaterState {
    var count = 0
    var ml = 0
    var rejected = 0
    val seen = mutableSetOf<String>()

    fun add(id: String, amount: Int, recordTime: String?, rejectedStatus: Int?) {
        val date = recordTime?.let { runCatching { LocalDateTime.parse(it).toLocalDate() }.getOrNull() }
        if (amount <= 0 || date == null || !seen.add(id)) return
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
            if (request != null) add(action.id, request.amount_ml, request.record_time, action.rejectedHttpStatus)
        }
    legacy.filter { canReplayOffline(it.scope, session) }.forEach { op ->
        op.id?.let { add(it, op.amountMl, op.recordTime, null) }
    }
    return PendingWaterState(queuedCount = count, todayMl = ml, rejectedCount = rejected)
}
