package com.example.healtapp.features.auth.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.Checkbox
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.healtapp.core.common.Constants
import com.example.healtapp.core.legal.LegalLinks
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppPasswordField
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.core.ui.components.DatePickerField
import com.example.healtapp.core.ui.components.NumericRingField
import com.example.healtapp.core.ui.theme.chipSelectedColor
import com.example.healtapp.core.ui.theme.themedCardBlue
import com.example.healtapp.core.ui.theme.themedCardMint
import com.example.healtapp.features.auth.presentation.AuthEvent
import com.example.healtapp.features.auth.presentation.AuthUiState
import com.example.healtapp.features.auth.presentation.RegisterStep

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterProfileStep(
    uiState: AuthUiState,
    onEvent: (AuthEvent) -> Unit,
    onPickAvatar: () -> Unit,
) {
    AuthFormCard(
        sectionTitle = "Основные данные",
    ) {
        AppTextField(
            value = uiState.firstName,
            onValueChange = { onEvent(AuthEvent.FirstNameChanged(it)) },
            label = "Имя",
            leadingIcon = Icons.Outlined.Person,
        )
        AppTextField(
            value = uiState.lastName,
            onValueChange = { onEvent(AuthEvent.LastNameChanged(it)) },
            label = "Фамилия",
            leadingIcon = Icons.Outlined.Badge,
        )
        AppTextField(
            value = uiState.nickname,
            onValueChange = { onEvent(AuthEvent.NicknameChanged(it)) },
            label = "Никнейм (необязательно)",
            leadingIcon = Icons.Outlined.Tag,
            placeholder = "Как вас найти в поиске",
        )
        when {
            uiState.nicknameChecking -> {
                Text(
                    text = "Проверяем никнейм…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            uiState.nicknameError != null -> {
                AuthMessageBanner(text = uiState.nicknameError, type = AuthMessageType.Error)
            }
        }
        DatePickerField(
            value = uiState.birthDate,
            onValueChange = { onEvent(AuthEvent.BirthDateChanged(it)) },
            label = "Дата рождения",
        )
        Text(
            text = "Пол",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilterChip(
                selected = uiState.sex == Constants.Sex.MALE,
                onClick = { onEvent(AuthEvent.SexChanged(Constants.Sex.MALE)) },
                label = { Text("Мужской") },
                leadingIcon = { Icon(Icons.Filled.Male, contentDescription = null, modifier = Modifier.size(18.dp)) },
                enabled = !uiState.isLoading,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = chipSelectedColor(themedCardBlue()),
                ),
            )
            FilterChip(
                selected = uiState.sex == Constants.Sex.FEMALE,
                onClick = { onEvent(AuthEvent.SexChanged(Constants.Sex.FEMALE)) },
                label = { Text("Женский") },
                leadingIcon = { Icon(Icons.Filled.Female, contentDescription = null, modifier = Modifier.size(18.dp)) },
                enabled = !uiState.isLoading,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = chipSelectedColor(themedCardMint()),
                ),
            )
        }
        NumericRingField(
            label = "Рост", value = uiState.height, unit = "см",
            min = 100, max = 250, initial = 170,
            enabled = !uiState.isLoading,
            onValueChange = { onEvent(AuthEvent.HeightChanged(it)) },
        )
        NumericRingField(
            label = "Вес", value = uiState.weight, unit = "кг",
            min = 300, max = 3000, scale = 10, initial = 700,
            enabled = !uiState.isLoading,
            onValueChange = { onEvent(AuthEvent.WeightChanged(it)) },
        )
        Text("Фото профиля (необязательно)", style = MaterialTheme.typography.titleMedium)
        uiState.avatarUri?.let { uri ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AsyncImage(
                    model = uri,
                    contentDescription = "Выбранное фото профиля",
                    modifier = Modifier.size(56.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
                TextButton(onClick = { onEvent(AuthEvent.AvatarChanged(null)) }, enabled = !uiState.isLoading) {
                    Text("Убрать фото")
                }
            }
        }
        AppButton(
            text = if (uiState.avatarUri == null) "Выбрать фото" else "Заменить фото",
            onClick = onPickAvatar,
            isSecondary = true,
            enabled = !uiState.isLoading,
        )
        Text(
            "Фото отправится только после создания аккаунта. Его можно добавить и позже.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun RegisterCredentialsStep(
    uiState: AuthUiState,
    passwordsMatch: Boolean,
    onEvent: (AuthEvent) -> Unit,
) {
    AuthFormCard(
        sectionTitle = "Аккаунт",
        sectionSubtitle = "Email и пароль для входа",
    ) {
        AppTextField(
            value = uiState.email,
            onValueChange = { onEvent(AuthEvent.EmailChanged(it)) },
            label = "Email",
            leadingIcon = Icons.Outlined.Email,
            keyboardType = KeyboardType.Email,
        )
        AppPasswordField(
            value = uiState.password,
            onValueChange = { onEvent(AuthEvent.PasswordChanged(it)) },
            label = "Пароль",
            leadingIcon = Icons.Outlined.Lock,
        )
        AppPasswordField(
            value = uiState.repeatPassword,
            onValueChange = { onEvent(AuthEvent.RepeatPasswordChanged(it)) },
            label = "Повторите пароль",
            leadingIcon = Icons.Outlined.PersonAddAlt1,
        )
        if (!passwordsMatch) {
            AuthMessageBanner(text = "Пароли не совпадают", type = AuthMessageType.Error)
        }
        Text(
            "Минимум 6 символов. Код подтверждения придёт на почту.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val context = LocalContext.current
        TextButton(onClick = { LegalLinks.openPrivacyPolicy(context) }) { Text("Политика конфиденциальности") }
        TextButton(onClick = { LegalLinks.openTermsOfService(context) }) { Text("Условия использования") }
        Row(
            modifier = Modifier.fillMaxWidth().toggleable(
                value = uiState.acceptedLegal,
                enabled = !uiState.isLoading,
                role = Role.Checkbox,
                onValueChange = { onEvent(AuthEvent.LegalAcceptedChanged(it)) },
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = uiState.acceptedLegal, onCheckedChange = null)
            Text("Принимаю условия использования и политику конфиденциальности.")
        }
    }
}

@Composable
fun RegisterVerifyStep(
    uiState: AuthUiState,
    onEvent: (AuthEvent) -> Unit,
) {
    AuthFormCard(
        sectionTitle = "Подтверждение почты",
        sectionSubtitle = "Введите 6-значный код из письма",
    ) {
        AppTextField(
            value = uiState.email,
            onValueChange = {},
            label = "Email",
            leadingIcon = Icons.Outlined.Email,
            readOnly = true,
            enabled = false,
        )
        AppTextField(
            value = uiState.verificationCode,
            onValueChange = { onEvent(AuthEvent.VerificationCodeChanged(it)) },
            label = "Код из письма",
            leadingIcon = Icons.Outlined.MarkEmailRead,
            keyboardType = KeyboardType.Number,
            placeholder = "000000",
        )
    }
}

@Composable
fun RegisterWizardNav(uiState: AuthUiState, passwordsMatch: Boolean, onEvent: (AuthEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        uiState.error?.let { AuthMessageBanner(text = it, type = AuthMessageType.Error) }
        uiState.infoMessage?.let { AuthMessageBanner(text = it, type = AuthMessageType.Info) }
        when (uiState.registerStep) {
            RegisterStep.Credentials -> AppButton(
                text = if (uiState.isLoading) "Отправляем код…" else "Получить код",
                onClick = { onEvent(AuthEvent.SubmitRegisterSendCode) },
                enabled = uiState.acceptedLegal && passwordsMatch && !uiState.isLoading &&
                    uiState.email.isNotBlank() && uiState.password.isNotBlank() && uiState.repeatPassword.isNotBlank(),
            )
            RegisterStep.Verify -> {
                AppButton(
                    text = "Далее",
                    onClick = { onEvent(AuthEvent.SubmitRegisterNext) },
                    enabled = uiState.verificationCode.length == 6 && !uiState.isLoading,
                )
                AppButton(
                    text = "Отправить код ещё раз",
                    onClick = { onEvent(AuthEvent.SubmitRegisterSendCode) },
                    enabled = !uiState.isLoading,
                    isSecondary = true,
                )
                TextButton(
                    onClick = { onEvent(AuthEvent.RegisterEditCredentials) },
                    enabled = !uiState.isLoading,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Изменить email или пароль") }
            }
            RegisterStep.Profile -> AppButton(
                text = if (uiState.isLoading) "Создаём аккаунт…" else "Создать аккаунт",
                onClick = { onEvent(AuthEvent.SubmitRegisterConfirm) },
                enabled = !uiState.isLoading && !uiState.nicknameChecking,
            )
        }
    }
}
