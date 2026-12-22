package com.example.healtapp.features.sync

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.AppPendingSyncBus
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.network.ApiServerConfig
import com.example.healtapp.data.network.LanReachability
import com.example.healtapp.data.network.offline.OfflineActionQueue
import com.example.healtapp.data.network.offline.OfflineReplayGate
import com.example.healtapp.data.network.offline.canReplayOffline
import com.example.healtapp.data.network.offline.requiresOfflineAgeReview
import kotlinx.coroutines.CancellationException
import com.example.healtapp.data.network.offline.PendingAiChatStore
import com.example.healtapp.data.preferences.PendingSyncStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class GlobalPendingSyncViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val pendingSyncStore: PendingSyncStore,
    private val offlineActionQueue: OfflineActionQueue,
    private val pendingAiChatStore: PendingAiChatStore,
    private val apiServerConfig: ApiServerConfig,
    private val replayGate: OfflineReplayGate,
    private val connectivitySyncCoordinator: com.example.healtapp.data.network.offline.ConnectivitySyncCoordinator,
) : ViewModel() {

    private val _pendingCount = MutableStateFlow(0)
    val pendingCount: StateFlow<Int> = _pendingCount.asStateFlow()

    private val _heldCount = MutableStateFlow(0)
    val heldCount: StateFlow<Int> = _heldCount.asStateFlow()

    private val _ageReviewCount = MutableStateFlow(0)
    val ageReviewCount: StateFlow<Int> = _ageReviewCount.asStateFlow()

    private val _isFlushing = MutableStateFlow(false)
    val isFlushing: StateFlow<Boolean> = _isFlushing.asStateFlow()

    private val _needsTunnel = MutableStateFlow(false)
    val needsTunnel: StateFlow<Boolean> = _needsTunnel.asStateFlow()

    init {
        viewModelScope.launch {
            refreshCount()
            AppPendingSyncBus.events.collect { refreshCount() }
        }
        viewModelScope.launch {
            AppRefreshBus.events.collect { refreshCount() }
        }
    }

    fun refreshCount() {
        viewModelScope.launch {
            val active = replayGate.currentScope()
            val now = System.currentTimeMillis()
            val queue = try {
                pendingSyncStore.quarantineStale(now)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                pendingSyncStore.load()
            }
            val generic = try {
                offlineActionQueue.quarantineStale(now)
            } catch (_: IllegalStateException) {
                offlineActionQueue.getActions()
            }
            // Do not surface another known account/server's queue metadata.
            val meals = queue.meals.filter { it.scope == null || canReplayOffline(it.scope, active) }
            val hydration = queue.hydration.filter { it.scope == null || canReplayOffline(it.scope, active) }
            val actions = generic.filter { it.scope == null || canReplayOffline(it.scope, active) }
            val ai = pendingAiChatStore.load().filter { it.scope == null || canReplayOffline(it.scope, active) }
            _pendingCount.value = meals.size + hydration.size + actions.size + ai.size
            val heldMeals = meals.partition { requiresOfflineAgeReview(it.enqueuedAtMillis, it.ageReviewRequired, now) }
            val heldHydration = hydration.partition { requiresOfflineAgeReview(it.enqueuedAtMillis, it.ageReviewRequired, now) }
            val heldGeneric = actions.partition { requiresOfflineAgeReview(it.timestamp, it.ageReviewRequired, now) }
            _ageReviewCount.value = heldMeals.first.count { canReplayOffline(it.scope, active) } +
                heldHydration.first.count { canReplayOffline(it.scope, active) } +
                heldGeneric.first.count { canReplayOffline(it.scope, active) }
            _heldCount.value = heldMeals.first.size + heldHydration.first.size + heldGeneric.first.size +
                heldMeals.second.count { it.id == null || !canReplayOffline(it.scope, active) } +
                heldHydration.second.count { it.id == null || it.recordTime == null || !canReplayOffline(it.scope, active) } +
                heldGeneric.second.count { it.rejectedHttpStatus != null || !canReplayOffline(it.scope, active) } +
                ai.count { !canReplayOffline(it.scope, active) }
            _needsTunnel.value = LanReachability.needsPublicTunnel(appContext, apiServerConfig.baseUrl())
        }
    }

    fun flushNow() {
        if (_isFlushing.value) return
        viewModelScope.launch {
            _isFlushing.value = true
            runCatching { connectivitySyncCoordinator.flushAll() }
            _isFlushing.value = false
            refreshCount()
        }
    }
}
