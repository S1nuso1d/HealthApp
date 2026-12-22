package com.example.healtapp.data.sync

import com.example.healtapp.data.network.api.HydrationApi
import com.example.healtapp.data.network.api.MealApi
import com.example.healtapp.data.network.dto.hydration.CreateHydrationRequestDto
import com.example.healtapp.data.network.dto.meal.MealCreateRequestDto
import com.example.healtapp.data.network.offline.OfflineReplayGate
import com.example.healtapp.data.network.offline.OfflineScope
import com.example.healtapp.data.network.offline.canReplayOffline
import com.example.healtapp.data.network.offline.requiresOfflineAgeReview
import com.example.healtapp.data.preferences.PendingSyncStore
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PendingSyncFlusher @Inject constructor(
    private val store: PendingSyncStore,
    private val hydrationApi: HydrationApi,
    private val mealApi: MealApi,
    private val replayGate: OfflineReplayGate,
) {
    suspend fun flush(): Boolean = replayGate.withScope(::flushForScope) ?: false

    private suspend fun flushForScope(active: OfflineScope): Boolean {
        val queue = store.quarantineStale()
        var changed = false

        for (op in queue.hydration) {
            val id = op.id ?: continue
            if (op.ageReviewRequired || !canReplayOffline(op.scope, active)) continue
            val now = System.currentTimeMillis()
            if (requiresOfflineAgeReview(op.enqueuedAtMillis, false, now)) {
                store.quarantineStale(now)
                continue
            }
            val recordTime = op.recordTime ?: continue
            try {
                hydrationApi.addHydration(CreateHydrationRequestDto(amount_ml = op.amountMl, record_time = recordTime), id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                break
            }
            store.removeHydration(id)
            changed = true
        }

        for (op in queue.meals) {
            val id = op.id ?: continue
            if (op.ageReviewRequired || !canReplayOffline(op.scope, active)) continue
            val now = System.currentTimeMillis()
            if (requiresOfflineAgeReview(op.enqueuedAtMillis, false, now)) {
                store.quarantineStale(now)
                continue
            }
            val request = op.originalRequest ?: MealCreateRequestDto(
                meal_type = op.mealType,
                name = op.name,
                calories = op.calories,
                protein_g = op.proteinG,
                fat_g = op.fatG,
                carbs_g = op.carbsG,
                caffeine_mg = op.caffeineMg,
                meal_time = op.mealTime,
            )
            try {
                mealApi.createMeal(request, id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                break
            }
            store.removeMeal(id)
            changed = true
        }
        return changed
    }
}
