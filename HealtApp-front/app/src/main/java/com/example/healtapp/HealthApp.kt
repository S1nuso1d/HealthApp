package com.example.healtapp

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.healtapp.core.telemetry.CrashReporting
import com.example.healtapp.notifications.HealthNotificationChannels
import com.example.healtapp.notifications.PillReminderRestoreWorker
import com.example.healtapp.notifications.PillReminderScheduler
import com.example.healtapp.notifications.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import com.example.healtapp.data.preferences.TokenStorage
import com.example.healtapp.widget.refreshAllWidgets
import com.example.healtapp.wear.WearSnapshotSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltAndroidApp
class HealthApp : Application(), Configuration.Provider {
    
    @Inject
    lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var widgetTokens: TokenStorage
    private val widgetSessionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Inject
    lateinit var connectivitySyncCoordinator: com.example.healtapp.data.network.offline.ConnectivitySyncCoordinator
    
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
            
    override fun onCreate() {
        super.onCreate()
        CrashReporting.init(this)
        HealthNotificationChannels.createAll(this)
        ReminderScheduler.rescheduleAll(this)
        // Будильники таблеток: сразу из локального кэша, затем sync с API.
        PillReminderScheduler.restoreFromLocal(this)
        PillReminderRestoreWorker.enqueue(this)
        WorkManager.getInstance(this).cancelUniqueWork("HealthConnectSyncWork")
        scheduleSocialSync()
        scheduleOfflineSync()
        connectivitySyncCoordinator.start()
        // Clear rendered launcher / wearable cache when the account or login generation changes.
        // Event-driven only, no periodic network work.
        widgetSessionScope.launch {
            widgetTokens.healthConnectConsentFlow().map { it.account }.distinctUntilChanged().collect {
                refreshAllWidgets(this@HealthApp)
                WearSnapshotSync.clear(this@HealthApp)
            }
        }
    }

    private fun scheduleOfflineSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val offlineSyncRequest = PeriodicWorkRequestBuilder<com.example.healtapp.data.network.offline.OfflineSyncWorker>(
            15, TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "OfflineSyncWork",
            ExistingPeriodicWorkPolicy.KEEP,
            offlineSyncRequest
        )
    }

    private fun scheduleSocialSync() {
        val constraints = Constraints.Builder()
        // Require network to fetch pending friends
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncWorkRequest = PeriodicWorkRequestBuilder<com.example.healtapp.notifications.SocialSyncWorker>(
            15, TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "SocialSyncWork",
            ExistingPeriodicWorkPolicy.KEEP,
            syncWorkRequest
        )
    }
}
