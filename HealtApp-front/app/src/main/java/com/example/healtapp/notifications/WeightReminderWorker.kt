package com.example.healtapp.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.healtapp.di.ReminderEntryPoint
import dagger.hilt.android.EntryPointAccessors

class WeightReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val entry = EntryPointAccessors.fromApplication(
            applicationContext,
            ReminderEntryPoint::class.java,
        )
        // «Мягкий режим»: о взвешивании не напоминаем
        if (com.example.healtapp.data.preferences.GentleMode.isEnabled(applicationContext)) return Result.success()
        if (!entry.notificationPrefs().current().goalAchievementNotifications) return Result.success()
        if (entry.tokenStorage().getToken() == null) {
            return Result.success()
        }
        if (!HealthNotificationHelper.canPost(applicationContext)) return Result.success()

        val store = entry.weightHistoryStore()
        if (store.shouldShowWeeklyReminder()) {
            HealthNotificationHelper.weightUpdateReminder(applicationContext)
            store.markWeeklyPromptShown()
        }
        return Result.success()
    }
}
