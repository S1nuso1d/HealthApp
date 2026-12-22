package com.example.healtapp.features.profile.presentation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.healtapp.features.auth.presentation.newPasswordValidationError
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.AvatarJpegBytes
import com.example.healtapp.core.common.AgeUtils
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.core.common.Constants
import com.example.healtapp.core.common.NutritionTargetsCalculator
import com.example.healtapp.data.network.dto.profile.ProfileDto
import com.example.healtapp.core.ui.theme.ThemeMode
import com.example.healtapp.data.preferences.AccentMode
import com.example.healtapp.data.preferences.ThemePreferences
import com.example.healtapp.data.preferences.SeasonalMode
import com.example.healtapp.data.preferences.SeasonalPalette
import com.example.healtapp.data.preferences.ChartMetric
import com.example.healtapp.data.preferences.ChartStyle
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.data.preferences.TokenStorage
import com.example.healtapp.domain.repository.AuthRepository
import com.example.healtapp.data.preferences.WeightHistoryStore
import com.example.healtapp.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

import com.example.healtapp.domain.usecase.profile.GetProfileUseCase
import com.example.healtapp.domain.usecase.profile.UpdateProfileUseCase
import com.example.healtapp.data.healthconnect.HealthConnectManager

@HiltViewModel
class ProfileEditViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val getProfileUseCase: GetProfileUseCase,
    private val updateProfileUseCase: UpdateProfileUseCase,
    private val profileRepository: ProfileRepository,
    private val authRepository: AuthRepository,
    private val tokenStorage: TokenStorage,
    private val themePreferences: ThemePreferences,
    @ApplicationContext private val appContext: Context,
    private val weightHistoryStore: WeightHistoryStore,
    private val healthConnectManager: HealthConnectManager,
) : ViewModel() {

    companion object {
        const val PROFILE_SAVE_SUCCESS = "PROFILE_SAVE_SUCCESS"
        private const val KEY_TAB = "profile_tab"
    }

    private val _uiState = MutableStateFlow(
        ProfileEditUiState(selectedTab = savedStateHandle.get<Int>(KEY_TAB)?.coerceIn(0, 3) ?: 0),
    )
    val uiState: StateFlow<ProfileEditUiState> = _uiState.asStateFlow()

    private var cachedProfile: ProfileDto? = null
    /** Вес с сервера при последней загрузке/успешном сохранении — для истории только при изменении. */
    private var savedWeightKg: Float? = null

    init {
        load()
        viewModelScope.launch {
            themePreferences.themeModeFlow().collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
    }

    val accentAppearance = themePreferences.accentAppearance

    fun setAccentMode(mode: AccentMode) {
        viewModelScope.launch { themePreferences.setAccentMode(mode) }
    }

    fun setAccentColor(seedArgb: Long) {
        viewModelScope.launch { themePreferences.setAccentColor(seedArgb) }
    }

    fun setCustomAccentColor(seedArgb: Long) {
        viewModelScope.launch { themePreferences.setCustomAccentColor(seedArgb) }
    }

    val seasonalAppearance = themePreferences.seasonalAppearance

    fun setSeasonalEnabled(enabled: Boolean) {
        viewModelScope.launch { themePreferences.setSeasonalEnabled(enabled) }
    }

    fun setSeasonalPalette(palette: SeasonalPalette) {
        viewModelScope.launch { themePreferences.setSeasonalPalette(palette) }
    }

    fun setSeasonalMode(mode: SeasonalMode) {
        viewModelScope.launch { themePreferences.setSeasonalMode(mode) }
    }

    fun setSeasonalHat(enabled: Boolean) {
        viewModelScope.launch { themePreferences.setSeasonalHat(enabled) }
    }

    fun setSeasonalGarland(enabled: Boolean) {
        viewModelScope.launch { themePreferences.setSeasonalGarland(enabled) }
    }

    val whiteBottomBar = themePreferences.whiteBottomBar
    val charts = themePreferences.charts
    val profileLayout = themePreferences.profileLayout

    fun setProfileLayout(style: com.example.healtapp.data.preferences.ProfileLayoutStyle) {
        viewModelScope.launch { themePreferences.setProfileLayout(style) }
    }

    fun setChart(metric: ChartMetric, style: ChartStyle) {
        viewModelScope.launch { themePreferences.setChart(metric, style) }
    }

    fun setWhiteBottomBar(white: Boolean) {
        viewModelScope.launch { themePreferences.setWhiteBottomBar(white) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.setThemeMode(mode)
        }
    }

    fun selectTab(tab: Int) {
        val next = tab.coerceIn(0, 3)
        savedStateHandle[KEY_TAB] = next
        _uiState.update { it.copy(selectedTab = next) }
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, success = null)

            val result = getProfileUseCase()
            result.onSuccess { profile ->
                cachedProfile = profile
                tokenStorage.setUserId(profile.user_id)
                savedWeightKg = profile.weight_kg

                var tCalories = profile.target_daily_calories?.toString()
                var tProtein = profile.target_protein_g?.let { "%.0f".format(it) }
                var tFat = profile.target_fat_g?.let { "%.0f".format(it) }
                var tCarbs = profile.target_carbs_g?.let { "%.0f".format(it) }
                
                if (tCalories == null || tProtein == null || tFat == null || tCarbs == null) {
                    val age = profile.age ?: 30
                    val height = profile.height_cm ?: 170f
                    val weight = profile.weight_kg ?: 70f
                    val sex = profile.sex ?: Constants.Sex.MALE
                    val activity = profile.activity_level ?: Constants.ActivityLevel.MEDIUM
                    val goal = profile.goal ?: Constants.Goals.IMPROVE_ENERGY
                    
                    val computed = NutritionTargetsCalculator.calculate(
                        age = age,
                        sex = sex,
                        heightCm = height,
                        weightKg = weight,
                        activityLevel = activity,
                        goal = goal
                    )
                    
                    if (computed != null) {
                        tCalories = tCalories ?: computed.calories.toString()
                        tProtein = tProtein ?: "%.0f".format(computed.proteinG)
                        tFat = tFat ?: "%.0f".format(computed.fatG)
                        tCarbs = tCarbs ?: "%.0f".format(computed.carbsG)
                    }
                }
                
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    hasLoadedProfile = true,
                    error = null,
                    firstName = profile.first_name.orEmpty(),
                    lastName = profile.last_name.orEmpty(),
                    nickname = profile.nickname.orEmpty(),
                    publicDisplayName = profile.display_name.orEmpty(),
                    birthDate = profile.birth_date?.take(10)
                        ?: profile.age?.let { AgeUtils.estimatedBirthDateFromAge(it) }.orEmpty(),
                    age = profile.age?.toString().orEmpty(),
                    sex = profile.sex ?: _uiState.value.sex,
                    height = profile.height_cm?.toString().orEmpty(),
                    weight = profile.weight_kg?.toString().orEmpty(),
                    goal = profile.goal ?: _uiState.value.goal,
                    activityLevel = profile.activity_level ?: _uiState.value.activityLevel,
                    targetSleep = profile.target_sleep_hours?.toString() ?: _uiState.value.targetSleep,
                    targetWater = profile.target_water_ml?.toInt()?.toString() ?: _uiState.value.targetWater,
                    targetSteps = profile.target_steps?.toString() ?: _uiState.value.targetSteps,
                    targetCalories = tCalories ?: _uiState.value.targetCalories,
                    targetProtein = tProtein.orEmpty(),
                    targetFat = tFat.orEmpty(),
                    targetCarbs = tCarbs.orEmpty(),
                    isVegetarian = profile.is_vegetarian == true,
                    hasAllergies = profile.has_allergies == true,
                    allergiesText = profile.allergies_text.orEmpty(),
                    hasAvatar = profile.hasAvatar,
                    weightHistory = weightHistoryStore.loadEntries(),
                    weightWeeklyReminder = if (weightHistoryStore.shouldShowWeeklyReminder()) {
                        "Раз в неделю обновляйте вес в «Основных данных» — так точнее ИМТ и КБЖУ."
                    } else {
                        null
                    },
                    avatarLoadNonce = if (profile.hasAvatar) {
                        _uiState.value.avatarLoadNonce + 1
                    } else {
                        _uiState.value.avatarLoadNonce
                    },
                )
            }.onFailure { t ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = UserFacingMessages.fromThrowable(t, "Не удалось загрузить профиль"),
                )
            }
        }
    }

    fun uploadAvatarFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUploadingAvatar = true, error = null, success = null)

            val uploadResult = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = AvatarJpegBytes.fromUri(appContext, uri)
                    profileRepository.uploadAvatar(bytes, "image/jpeg").getOrThrow()
                }
            }

            uploadResult.onSuccess { dto ->
                _uiState.value = _uiState.value.copy(
                    isUploadingAvatar = false,
                    hasAvatar = dto.hasAvatar,
                    avatarLoadNonce = _uiState.value.avatarLoadNonce + 1,
                    success = "Фото профиля обновлено",
                    error = null,
                )
                    AppRefreshBus.notifyAvatarChanged()
            }.onFailure { t ->
                _uiState.value = _uiState.value.copy(
                    isUploadingAvatar = false,
                    error = UserFacingMessages.fromThrowable(t, "Не удалось загрузить фото"),
                )
            }
        }
    }

    fun deleteAvatar() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUploadingAvatar = true, error = null, success = null)

            val result = profileRepository.deleteAvatar()

            result.onSuccess { dto ->
                _uiState.value = _uiState.value.copy(
                    isUploadingAvatar = false,
                    hasAvatar = dto.hasAvatar,
                    avatarLoadNonce = _uiState.value.avatarLoadNonce + 1,
                    success = "Фото профиля удалено",
                    error = null,
                )
                    AppRefreshBus.notifyAvatarChanged()
            }.onFailure { t ->
                _uiState.value = _uiState.value.copy(
                    isUploadingAvatar = false,
                    error = UserFacingMessages.fromThrowable(t, "Не удалось удалить фото"),
                )
            }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout()
            onLoggedOut()
        }
    }

    fun updateFirstName(value: String) = update { copy(firstName = value, error = null, success = null) }
    fun updateLastName(value: String) = update { copy(lastName = value, error = null, success = null) }
    fun updateNickname(value: String) = update { copy(nickname = value, error = null, success = null) }

    fun updateBirthDate(value: String) {
        val age = AgeUtils.ageFromBirthDate(value)
        update {
            copy(
                birthDate = value,
                age = age?.toString().orEmpty(),
                error = null,
                success = null,
            )
        }
    }

    fun updateAge(value: String) = update { copy(age = value, error = null, success = null) }
    fun updateSex(value: String) = update { copy(sex = value, error = null, success = null) }
    fun updateHeight(value: String) = update { copy(height = value, error = null, success = null) }
    fun updateWeight(value: String) = update { copy(weight = value, error = null, success = null) }
    fun updateGoal(value: String) = update { copy(goal = value, error = null, success = null) }
    fun updateActivityLevel(value: String) = update { copy(activityLevel = value, error = null, success = null) }
    fun updateTargetSleep(value: String) = update { copy(targetSleep = value, error = null, success = null) }
    fun updateTargetWater(value: String) = update { copy(targetWater = value, error = null, success = null) }
    fun updateTargetSteps(value: String) = update {
        copy(targetSteps = value.filter { ch -> ch.isDigit() }, error = null, success = null)
    }
    fun updateTargetCalories(value: String) = update { copy(targetCalories = value, error = null, success = null) }
    fun updateTargetProtein(value: String) = update { copy(targetProtein = value, error = null, success = null) }
    fun updateTargetFat(value: String) = update { copy(targetFat = value, error = null, success = null) }
    fun updateTargetCarbs(value: String) = update { copy(targetCarbs = value, error = null, success = null) }
    fun updateIsVegetarian(value: Boolean) = update { copy(isVegetarian = value, error = null, success = null) }
    fun updateHasAllergies(value: Boolean) = update {
        copy(
            hasAllergies = value,
            allergiesText = if (!value) "" else allergiesText,
            error = null,
            success = null,
        )
    }
    fun updateAllergiesText(value: String) = update { copy(allergiesText = value, error = null, success = null) }

    fun updateCurrentPassword(value: String) = update { copy(currentPassword = value, error = null, success = null) }
    fun updateNewPassword(value: String) = update { copy(newPassword = value, error = null, success = null) }
    fun updateConfirmPassword(value: String) = update { copy(confirmPassword = value, error = null, success = null) }

    fun saveWeightMeasurement(value: String) {
        val weight = value.toFloatOrNull()?.takeIf { it.isFinite() && it in 20f..350f } ?: return
        if (_uiState.value.isSaving) return
        val measurementDate = java.time.LocalDate.now()
        _uiState.value = _uiState.value.copy(isSaving = true, error = null, success = null, saveRetryAvailable = false)
        viewModelScope.launch {
            updateProfileUseCase(weightKg = weight).onSuccess { profile ->
                cachedProfile = profile
                savedWeightKg = weight
                val historyResult = runCatching {
                    weightHistoryStore.append(weight, date = measurementDate, source = "manual")
                    weightHistoryStore.loadEntries()
                }
                _uiState.value = _uiState.value.copy(isSaving = false, weight = value,
                    weightHistory = historyResult.getOrDefault(_uiState.value.weightHistory),
                    error = if (historyResult.isFailure) "Вес сохранён, но история недоступна" else null,
                    saveRetryAvailable = historyResult.isFailure,
                    success = if (historyResult.isSuccess) PROFILE_SAVE_SUCCESS else null)
                AppRefreshBus.notifyDataChanged()
            }.onFailure { t ->
                val recovery = profileSaveRecovery(t)
                _uiState.value = _uiState.value.copy(isSaving = false, error = recovery.message, saveRetryAvailable = recovery.canRetry)
            }
        }
    }

    fun savePersonalData() = save(ProfileEditSection.Personal)

    fun saveHealthTargets() = save(ProfileEditSection.Goals)

    fun saveDiet() = save(ProfileEditSection.Diet)

    private enum class ProfileEditSection { Personal, Goals, Diet }

    private fun save(section: ProfileEditSection) {
        val state = _uiState.value
        if (state.isLoading || state.isSaving) return
        val personal = section == ProfileEditSection.Personal
        val goals = section == ProfileEditSection.Goals
        val diet = section == ProfileEditSection.Diet
        val sleepTarget = state.targetSleep.trim().replace(',', '.').toFloatOrNull()?.takeIf { it in 0.25f..24f }
        val waterTarget = state.targetWater.trim().replace(',', '.').toFloatOrNull()?.takeIf { it in 50f..10_000f }
        val stepsTarget = state.targetSteps.trim().toIntOrNull()?.takeIf { it in 1000..100_000 }
        if (goals) {
            val error = when {
                stepsTarget == null -> "Укажите от 1 000 до 100 000 шагов"
                sleepTarget == null -> "Укажите от 15 минут до 24 часов сна"
                waterTarget == null -> "Укажите от 50 до 10 000 мл воды"
                else -> null
            }
            if (error != null) {
                _uiState.value = state.copy(error = error, success = null, saveRetryAvailable = false)
                return
            }
        }
        _uiState.value = state.copy(isSaving = true, error = null, success = null, saveRetryAvailable = false)
        viewModelScope.launch {

            if (personal && state.firstName.isBlank()) {
                _uiState.value = state.copy(isSaving = false, error = "Укажите имя")
                return@launch
            }
            if (personal && state.lastName.isBlank()) {
                _uiState.value = state.copy(isSaving = false, error = "Укажите фамилию")
                return@launch
            }

            val previous = cachedProfile
            val previousBirthDate = previous?.birth_date?.take(10)
                ?: previous?.age?.let(AgeUtils::estimatedBirthDateFromAge)
            val birthDate = state.birthDate.trim().take(10)
                .takeIf { personal && it.isNotBlank() && it != previousBirthDate }
            val weightKg = state.weight.toFloatOrNull()
                ?.takeIf { personal && it != previous?.weight_kg }

            // Only submit fields owned by the active form. In particular, resending
            // profile demographics would recalculate unrelated nutrition targets.
            val result = updateProfileUseCase(
                firstName = state.firstName.trim().takeIf { personal && it.isNotBlank() },
                lastName = state.lastName.trim().takeIf { personal && it.isNotBlank() },
                nickname = state.nickname.trim().takeIf { personal && it.isNotBlank() },
                age = birthDate?.let(AgeUtils::ageFromBirthDate),
                birthDate = birthDate,
                sex = state.sex.takeIf { personal && it != (previous?.sex ?: Constants.Sex.MALE) },
                heightCm = state.height.toFloatOrNull()?.takeIf { personal && it != previous?.height_cm },
                weightKg = weightKg,
                targetSleepHours = sleepTarget.takeIf { goals },
                targetWaterMl = waterTarget.takeIf { goals },
                targetSteps = stepsTarget.takeIf { goals },
                isVegetarian = state.isVegetarian.takeIf { diet },
                hasAllergies = state.hasAllergies.takeIf { diet },
                allergiesText = state.allergiesText.trim().take(500)
                    .takeIf { diet && state.hasAllergies && it.isNotBlank() },
            )

            result.onSuccess { profile ->
                cachedProfile = profile
                tokenStorage.setUserId(profile.user_id)
                val newWeight = weightKg
                val previousWeight = savedWeightKg
                if (newWeight != null && (previousWeight == null || kotlin.math.abs(newWeight - previousWeight) > 0.05f)) {
                    weightHistoryStore.append(newWeight, source = "manual")
                }
                savedWeightKg = newWeight ?: previousWeight
                if (personal) weightHistoryStore.markWeeklyPromptShown()
                val ageStr = AgeUtils.ageFromBirthDate(state.birthDate)?.toString()
                    ?: profile.age?.toString()
                    ?: state.age
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    success = PROFILE_SAVE_SUCCESS,
                    firstName = profile.first_name.orEmpty(),
                    lastName = profile.last_name.orEmpty(),
                    nickname = profile.nickname.orEmpty(),
                    publicDisplayName = profile.display_name.orEmpty(),
                    birthDate = profile.birth_date?.take(10)
                        ?: state.birthDate.trim().take(10),
                    age = ageStr,
                    weightHistory = weightHistoryStore.loadEntries(),
                    weightWeeklyReminder = if (personal) null else state.weightWeeklyReminder,
                )
                AppRefreshBus.notifyDataChanged()
            }.onFailure { t ->
                val recovery = profileSaveRecovery(t)
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    error = recovery.message,
                    saveRetryAvailable = recovery.canRetry,
                )
            }
        }
    }

    fun changeAccountPassword() {
        val state = _uiState.value
        if (state.isChangingPassword || state.isLoading || state.isSaving) return
        if (state.currentPassword.isBlank()) {
            update { copy(error = "Введите текущий пароль") }
            return
        }
        newPasswordValidationError(state.newPassword)?.let { error ->
            update { copy(error = error, success = null) }
            return
        }
        if (state.newPassword != state.confirmPassword) {
            update { copy(error = "Новый пароль и подтверждение не совпадают") }
            return
        }
        viewModelScope.launch {
            _uiState.value = state.copy(isChangingPassword = true, error = null, success = null)

            val result = authRepository.changePassword(state.currentPassword, state.newPassword)

            result.onSuccess {
                _uiState.value = _uiState.value.copy(
                    isChangingPassword = false,
                    currentPassword = "",
                    newPassword = "",
                    confirmPassword = "",
                    success = "Пароль обновлён",
                )
            }.onFailure { t ->
                _uiState.value = _uiState.value.copy(
                    isChangingPassword = false,
                    error = UserFacingMessages.fromThrowable(t, "Не удалось сменить пароль"),
                )
            }
        }
    }

    private inline fun update(block: ProfileEditUiState.() -> ProfileEditUiState) {
        _uiState.value = _uiState.value.block()
    }

    fun dismissSuccess() {
        _uiState.update { it.copy(success = null) }
    }

    val healthConnectPermissions = healthConnectManager.permissions

    fun onSyncHealthConnectClicked(onRequestPermissions: (Set<String>) -> Unit) {
        viewModelScope.launch {
            if (healthConnectManager.isSupported()) {
                if (healthConnectManager.hasAllPermissions()) {
                    syncHealthConnect()
                } else {
                    onRequestPermissions(healthConnectPermissions)
                }
            } else {
                _uiState.value = _uiState.value.copy(error = "Health Connect не поддерживается на этом устройстве")
            }
        }
    }

    fun syncHealthConnect() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, success = null)
            val result = healthConnectManager.syncTodaySteps()
            if (result.isSuccess) {
                _uiState.value = _uiState.value.copy(isLoading = false)
                AppRefreshBus.notifyDataChanged()
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Ошибка синхронизации: ${result.exceptionOrNull()?.message}"
                )
            }
        }
    }
}
