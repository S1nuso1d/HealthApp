package com.example.healtapp.features.profile.presentation

import com.example.healtapp.core.common.Constants
import com.example.healtapp.core.ui.theme.ThemeMode
import com.example.healtapp.data.preferences.WeightEntry

data class ProfileEditUiState(
    val isLoading: Boolean = true,
    val hasLoadedProfile: Boolean = false,
    val isSaving: Boolean = false,
    val isUploadingAvatar: Boolean = false,
    val error: String? = null,
    val saveRetryAvailable: Boolean = false,
    val success: String? = null,

    val hasAvatar: Boolean = false,
    /** Меняется после загрузки/смены фото, чтобы Coil не брал старый кэш. */
    val avatarLoadNonce: Int = 0,

    val firstName: String = "",
    val lastName: String = "",
    val nickname: String = "",
    val publicDisplayName: String = "",
    val birthDate: String = "",
    val age: String = "",
    val sex: String = Constants.Sex.MALE,
    val height: String = "",
    val weight: String = "",
    val goal: String = Constants.Goals.IMPROVE_ENERGY,
    val activityLevel: String = Constants.ActivityLevel.MEDIUM,
    val targetSleep: String = "8",
    val targetWater: String = "2500",
    val targetSteps: String = "10000",
    val targetCalories: String = "2200",
    val targetProtein: String = "",
    val targetFat: String = "",
    val targetCarbs: String = "",

    val isVegetarian: Boolean = false,
    val hasAllergies: Boolean = false,
    val allergiesText: String = "",
    val selectedTab: Int = 0,

    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val isChangingPassword: Boolean = false,

    val themeMode: ThemeMode = ThemeMode.SYSTEM,

    val weightHistory: List<WeightEntry> = emptyList(),
    val weightWeeklyReminder: String? = null,
)

internal val ProfileEditUiState.canEditSocialProfile: Boolean
    get() = hasLoadedProfile && !isLoading && !isSaving && !isUploadingAvatar
