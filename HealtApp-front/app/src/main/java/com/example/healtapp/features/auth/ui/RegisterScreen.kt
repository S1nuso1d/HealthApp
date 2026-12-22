package com.example.healtapp.features.auth.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.features.auth.presentation.AuthEvent
import com.example.healtapp.features.auth.presentation.AuthViewModel
import com.example.healtapp.features.auth.presentation.RegisterStep
import com.example.healtapp.features.auth.ui.components.AuthHeroBanner
import com.example.healtapp.features.auth.ui.components.AuthScaffold
import com.example.healtapp.features.auth.ui.components.AuthStepAnimatedContent
import com.example.healtapp.features.auth.ui.components.AuthWizardProgress
import com.example.healtapp.features.auth.ui.components.RegisterCredentialsStep
import com.example.healtapp.features.auth.ui.components.RegisterProfileStep
import com.example.healtapp.features.auth.ui.components.RegisterVerifyStep
import com.example.healtapp.features.auth.ui.components.RegisterWizardNav

@Composable
fun RegisterScreen(onRegisterSuccess: () -> Unit, onBackClick: () -> Unit) {
    val viewModel: AuthViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val passwordsMatch = uiState.password == uiState.repeatPassword || uiState.repeatPassword.isBlank()
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onEvent(AuthEvent.AvatarChanged(uri))
    }

    LaunchedEffect(uiState.isAuthorized) {
        if (uiState.isAuthorized) {
            if (uiState.avatarUploadFailed) {
                Toast.makeText(context, "Аккаунт создан. Фото можно добавить позже в профиле.", Toast.LENGTH_LONG).show()
            }
            viewModel.consumeAuthorization()
            onRegisterSuccess()
        }
    }

    val goBack = {
        if (!uiState.isLoading) {
            if (uiState.registerStep == RegisterStep.Credentials) onBackClick()
            else viewModel.onEvent(AuthEvent.SubmitRegisterBack)
        }
    }
    BackHandler(enabled = uiState.registerStep != RegisterStep.Credentials || uiState.isLoading, onBack = goBack)

    val (title, subtitle) = when (uiState.registerStep) {
        RegisterStep.Credentials -> "Создать аккаунт" to "Укажите почту и придумайте пароль"
        RegisterStep.Verify -> "Подтвердите почту" to "Введите шестизначный код из письма"
        RegisterStep.Profile -> "Ваш профиль" to "Укажите основные данные. Позже их можно изменить в профиле."
    }

    AuthScaffold(onBack = goBack) {
        AuthHeroBanner(title = title, subtitle = subtitle)
        AuthWizardProgress(currentStep = uiState.registerStep)
        AuthStepAnimatedContent(targetState = uiState.registerStep) { step ->
            when (step) {
                RegisterStep.Profile -> RegisterProfileStep(
                    uiState = uiState,
                    onEvent = viewModel::onEvent,
                    onPickAvatar = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                )
                RegisterStep.Credentials -> RegisterCredentialsStep(uiState, passwordsMatch, viewModel::onEvent)
                RegisterStep.Verify -> RegisterVerifyStep(uiState, viewModel::onEvent)
            }
        }
        RegisterWizardNav(uiState = uiState, passwordsMatch = passwordsMatch, onEvent = viewModel::onEvent)
    }
}
