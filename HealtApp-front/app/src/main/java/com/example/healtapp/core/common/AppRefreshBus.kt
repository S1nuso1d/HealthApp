package com.example.healtapp.core.common

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharedFlow

object AppRefreshBus {

    private val _events = MutableSharedFlow<Unit>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    val events: SharedFlow<Unit> = _events

    // Separate avatar cache revision; ordinary diary refreshes must not invalidate images.
    private val _avatarRevision = MutableStateFlow(System.currentTimeMillis())
    val avatarRevision: StateFlow<Long> = _avatarRevision

    fun notifyAvatarChanged() {
        _avatarRevision.value = maxOf(System.currentTimeMillis(), _avatarRevision.value + 1)
        notifyDataChanged()
    }

    private val _sessionExpired = MutableSharedFlow<Unit>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    val sessionExpired: SharedFlow<Unit> = _sessionExpired

    private val _updateRequired = MutableStateFlow(false)

    /** true, когда сервер ответил 426: эта версия приложения больше не поддерживается. */
    val updateRequired: StateFlow<Boolean> = _updateRequired

    fun notifyUpdateRequired() {
        _updateRequired.value = true
    }

    fun notifyDataChanged() {
        _events.tryEmit(Unit)
    }

    fun notifySessionExpired() {
        _sessionExpired.tryEmit(Unit)
    }

    /** Явный выход из аккаунта — та же навигация, что при истёкшей сессии. */
    fun notifyLogout() {
        _sessionExpired.tryEmit(Unit)
    }
}