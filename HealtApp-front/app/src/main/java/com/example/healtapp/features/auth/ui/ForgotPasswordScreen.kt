package com.example.healtapp.features.auth.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppPasswordField
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.features.auth.presentation.ForgotPasswordViewModel
import com.example.healtapp.features.auth.ui.components.AuthFormCard
import com.example.healtapp.features.auth.ui.components.AuthHeroBanner
import com.example.healtapp.features.auth.ui.components.AuthInfoStepsCard
import com.example.healtapp.features.auth.ui.components.AuthMessageBanner
import com.example.healtapp.features.auth.ui.components.AuthMessageType
import com.example.healtapp.features.auth.ui.components.AuthScaffold
import com.example.healtapp.features.auth.ui.components.AuthStepHint

@Composable
fun ForgotPasswordScreen(
    onBack: () -> Unit,
) {
    val viewModel: ForgotPasswordViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AuthScaffold(onBack = onBack) {
        AuthHeroBanner(
            title = "Восстановление доступа",
            subtitle = "Пришлём код на почту — пароль изменится только после его ввода",
        )

        AuthInfoStepsCard()

        when {
            uiState.passwordChanged -> {
                AuthFormCard(
                    sectionTitle = "Готово",
                    sectionSubtitle = "Пароль изменён",
                ) {
                    AuthMessageBanner(
                        text = uiState.infoMessage ?: "Пароль изменён. Войди с новым паролем.",
                        type = AuthMessageType.Success,
                    )
                    AppButton(text = "Войти", onClick = onBack)
                }
            }

            !uiState.codeSent -> {
                AuthFormCard(
                    sectionTitle = "Ваш email",
                    sectionSubtitle = "Тот же адрес, что при регистрации",
                ) {
                    AppTextField(
                        value = uiState.email,
                        onValueChange = viewModel::updateEmail,
                        label = "Email",
                        leadingIcon = Icons.Outlined.Email,
                        keyboardType = KeyboardType.Email,
                    )

                    uiState.error?.let { AuthMessageBanner(text = it, type = AuthMessageType.Error) }

                    AppButton(
                        text = if (uiState.isLoading) "Отправляем…" else "Отправить код на почту",
                        onClick = viewModel::sendCode,
                        enabled = !uiState.isLoading,
                    )
                    AppButton(
                        text = "Назад ко входу",
                        onClick = onBack,
                        enabled = !uiState.isLoading,
                        isSecondary = true,
                    )
                }
            }

            else -> {
                AuthFormCard(
                    sectionTitle = "Код из письма",
                    sectionSubtitle = uiState.email,
                ) {
                    uiState.infoMessage?.let {
                        AuthMessageBanner(text = it, type = AuthMessageType.Success)
                    }
                    AuthStepHint("Письмо может прийти не сразу. Проверьте папку «Спам».")

                    AppTextField(
                        value = uiState.code,
                        onValueChange = viewModel::updateCode,
                        label = "6-значный код",
                        leadingIcon = Icons.Outlined.Lock,
                        keyboardType = KeyboardType.NumberPassword,
                    )
                    AppPasswordField(
                        value = uiState.newPassword,
                        onValueChange = viewModel::updateNewPassword,
                        label = "Новый пароль",
                        leadingIcon = Icons.Outlined.Lock,
                    )

                    uiState.error?.let { AuthMessageBanner(text = it, type = AuthMessageType.Error) }

                    AppButton(
                        text = if (uiState.isLoading) "Сохраняем…" else "Сменить пароль",
                        onClick = viewModel::resetPassword,
                        enabled = !uiState.isLoading,
                    )
                    AppButton(
                        text = "Изменить email / отправить код заново",
                        onClick = viewModel::backToEmail,
                        enabled = !uiState.isLoading,
                        isSecondary = true,
                    )
                }
            }
        }

        Text(
            text = "Если вы не запрашивали сброс, просто проигнорируйте письмо — пароль не изменится.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            textAlign = TextAlign.Center,
        )
    }
}
