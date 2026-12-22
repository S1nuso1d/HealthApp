package com.example.healtapp.features.social.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.di.ApiServerConfigEntryPoint
import com.example.healtapp.di.ImageLoaderEntryPoint
import com.example.healtapp.features.profile.presentation.ProfileEditViewModel
import com.example.healtapp.features.profile.presentation.canEditSocialProfile
import com.example.healtapp.features.profile.presentation.ProfileEditViewModel.Companion.PROFILE_SAVE_SUCCESS
import com.example.healtapp.features.profile.ui.components.ProfileHeaderAvatar
import com.example.healtapp.features.profile.ui.components.ProfilePersonalDataFields
import dagger.hilt.android.EntryPointAccessors

/** The editor is private and uses the same profile/draft validation as the main app. */
@Composable
fun OwnSocialProfileEditScreen(onBack: () -> Unit) {
    val viewModel: ProfileEditViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isBusy = state.isLoading || state.isSaving || state.isUploadingAvatar
    val canSave = state.canEditSocialProfile
    val context = LocalContext.current
    val apiServer = remember(context) {
        EntryPointAccessors.fromApplication(context.applicationContext, ApiServerConfigEntryPoint::class.java)
            .apiServerConfig()
    }
    val imageLoader = remember(context) {
        EntryPointAccessors.fromApplication(context.applicationContext, ImageLoaderEntryPoint::class.java)
            .imageLoader()
    }
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && state.canEditSocialProfile) viewModel.uploadAvatarFromUri(uri)
    }

    LaunchedEffect(state.success) {
        if (state.success == PROFILE_SAVE_SUCCESS) {
            viewModel.dismissSuccess()
            onBack()
        }
    }

    AppScreen(
        contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
        scrollStateKey = "own_social_profile_edit",
    ) {
        SocialSectionHeader(
            title = "Редактировать профиль",
            onBack = onBack,
            actionIcon = Icons.Filled.Check,
            actionDescription = "Сохранить профиль",
            actionEnabled = canSave,
            onAction = viewModel::savePersonalData,
        )
        state.error?.let { FeatureInlineNotice(text = it, isError = true) }
        state.success?.takeUnless { it == PROFILE_SAVE_SUCCESS }?.let { FeatureInlineNotice(text = it) }
        when {
            state.isLoading -> CircularProgressIndicator(modifier = Modifier.padding(vertical = 24.dp))
            !state.hasLoadedProfile -> AppButton(text = "Повторить", onClick = viewModel::load, isSecondary = true)
            else -> {
                AppCard {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProfileHeaderAvatar(
                            initial = (state.publicDisplayName.ifBlank { state.firstName }).take(1).uppercase().ifEmpty { "?" },
                            avatarUrl = if (state.hasAvatar) "${apiServer.avatarBase()}/profile/me/avatar?v=${state.avatarLoadNonce}" else null,
                            imageLoader = imageLoader,
                            isUploading = state.isUploadingAvatar,
                            modifier = Modifier.size(58.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text("Фото профиля", style = MaterialTheme.typography.titleMedium)
                            TextButton(
                                enabled = !isBusy,
                                onClick = { pickAvatar.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            ) { Text("Выбрать фото") }
                        }
                    }
                }
                Text(
                    "Пол, дата рождения, рост и вес нужны для настроек HealthApp. Эти поля не добавляются в профиль сообщества.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AppCard {
                    ProfilePersonalDataFields(
                        uiState = state.copy(isSaving = isBusy),
                        onFirstNameChange = viewModel::updateFirstName,
                        onLastNameChange = viewModel::updateLastName,
                        onNicknameChange = viewModel::updateNickname,
                        onBirthDateChange = viewModel::updateBirthDate,
                        onHeightChange = viewModel::updateHeight,
                        onWeightChange = viewModel::updateWeight,
                        onSexChange = viewModel::updateSex,
                        onIsVegetarianChange = viewModel::updateIsVegetarian,
                        onHasAllergiesChange = viewModel::updateHasAllergies,
                        onAllergiesTextChange = viewModel::updateAllergiesText,
                        onSave = viewModel::savePersonalData,
                    )
                }
            }
        }
    }
}
