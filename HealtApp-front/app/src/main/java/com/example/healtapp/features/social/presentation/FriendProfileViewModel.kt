package com.example.healtapp.features.social.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.network.offline.OfflineReplayGate
import com.example.healtapp.data.preferences.TokenStorage
import com.example.healtapp.data.network.dto.social.FriendAchievementDto
import com.example.healtapp.data.network.dto.social.FriendActivityDto
import com.example.healtapp.data.network.dto.social.FeedPostDto
import com.example.healtapp.data.network.dto.social.UserCardDto
import com.example.healtapp.domain.repository.SocialRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import javax.inject.Inject
import retrofit2.HttpException

internal fun profileRelationshipLabel(isSelf: Boolean, isFriend: Boolean, isBlocked: Boolean): String? =
    when {
        isSelf -> null
        isBlocked -> "Заблокирован"
        isFriend -> "В друзьях"
        else -> null
    }

data class FriendProfileUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val user: UserCardDto? = null,
    val activities: List<FriendActivityDto> = emptyList(),
    val achievements: List<FriendAchievementDto> = emptyList(),
    val posts: List<FeedPostDto> = emptyList(),
    val isFriend: Boolean = false,
    val isBlocked: Boolean = false,
    val actionMessage: String? = null,
)

@HiltViewModel
class FriendProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: SocialRepository,
    private val tokenStorage: TokenStorage,
    private val replayGate: OfflineReplayGate,
) : ViewModel() {

    private val ownProfile = !savedStateHandle.contains("userId")
    private var loadJob: Job? = null

    private val userId: Int =
        savedStateHandle.get<Int>("userId")
            ?: savedStateHandle.get<String>("userId")?.toIntOrNull()
            ?: 0

    private val _uiState = MutableStateFlow(FriendProfileUiState())
    val uiState: StateFlow<FriendProfileUiState> = _uiState.asStateFlow()

    init {
        if (ownProfile) {
            viewModelScope.launch {
                tokenStorage.tokenFlow().map { replayGate.currentScope() }.distinctUntilChanged().collect { scope ->
                    val owner = scope?.userId
                    if (_uiState.value.user?.user_id != owner) _uiState.value = FriendProfileUiState()
                    load()
                }
            }
            viewModelScope.launch { AppRefreshBus.events.collect { load() } }
        } else {
            load()
        }
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val scope = if (ownProfile) replayGate.currentScope() else null
            val target = if (ownProfile) scope?.userId ?: 0 else userId
            if (target <= 0) {
                val error = if (ownProfile) "Войдите в HealthApp, чтобы открыть свой профиль." else "Некорректный профиль"
                _uiState.value = FriendProfileUiState(isLoading = false, error = error)
                return@launch
            }
            _uiState.update {
                if (ownProfile && it.user?.user_id != target) FriendProfileUiState()
                else it.copy(isLoading = true, error = null)
            }
            val result = repository.getUserProfile(target)
            val sameSession = !ownProfile || replayGate.currentScope() == scope
            ensureActive()
            if (!sameSession) {
                _uiState.value = FriendProfileUiState(isLoading = false, error = "Аккаунт изменился. Повторите загрузку.")
                return@launch
            }
            result
                .onSuccess { dto ->
                    if (ownProfile && (!dto.user.is_self || dto.user.user_id != target)) {
                        _uiState.value = FriendProfileUiState(isLoading = false, error = "Не удалось подтвердить текущий аккаунт. Повторите загрузку.")
                        return@onSuccess
                    }
                    _uiState.value = FriendProfileUiState(
                        isLoading = false,
                        user = dto.user,
                        activities = dto.activities,
                        achievements = dto.achievements,
                        posts = dto.posts,
                        isFriend = dto.is_friend,
                        isBlocked = dto.is_blocked,
                    )
                }
                .onFailure { e ->
                    ensureActive()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = if (e is HttpException && (e.code() == 404 || e.code() == 403)) {
                                "Профиль недоступен."
                            } else {
                                UserFacingMessages.fromThrowable(e, "Не удалось загрузить профиль.")
                            },
                        )
                    }
                }
        }
    }

    fun requestFriend() {
        if (userId <= 0) return
        viewModelScope.launch {
            repository.requestFriend(userId)
                .onSuccess {
                    _uiState.update { it.copy(actionMessage = "Заявка отправлена", isFriend = false) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message) }
                }
        }
    }

    fun blockUser() {
        if (userId <= 0) return
        viewModelScope.launch {
            repository.blockUser(userId)
                .onSuccess {
                    _uiState.update { 
                        it.copy(
                            actionMessage = "Пользователь заблокирован", 
                            isBlocked = true, 
                            isFriend = false, 
                            activities = emptyList(), 
                            achievements = emptyList(),
                            error = null
                        ) 
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message) }
                }
        }
    }

    fun unblockUser() {
        if (userId <= 0) return
        viewModelScope.launch {
            repository.unblockUser(userId)
                .onSuccess {
                    _uiState.update { it.copy(actionMessage = "Пользователь разблокирован", isBlocked = false) }
                    load()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message) }
                }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }
}
