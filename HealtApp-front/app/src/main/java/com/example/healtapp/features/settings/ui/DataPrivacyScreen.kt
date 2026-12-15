package com.example.healtapp.features.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.core.legal.LegalLinks
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppMessageBanner
import com.example.healtapp.core.ui.components.AppMessageType
import com.example.healtapp.core.ui.components.FeatureGlassCard
import com.example.healtapp.core.ui.components.FeatureHeroChip
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.components.FeatureScreenShell
import com.example.healtapp.core.ui.components.FeatureSectionTitle
import com.example.healtapp.core.ui.components.GradientFormPanel
import com.example.healtapp.core.ui.components.GradientOutlinedField
import com.example.healtapp.core.ui.theme.contentSecondaryColor
import com.example.healtapp.features.settings.presentation.DataPrivacyViewModel
import com.example.healtapp.features.settings.ui.components.SettingsCapabilityPanel
import com.example.healtapp.features.settings.ui.components.SettingsInfoText

@Composable
fun DataPrivacyScreen(
    onBack: () -> Unit,
    onAccountDeleted: () -> Unit = {},
    onOpenDataImport: () -> Unit = {},
    onOpenDoctorReport: () -> Unit = {},
    onOpenHealthDiary: () -> Unit = {},
) {
    val viewModel: DataPrivacyViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.deleteSuccessEvent) {
        if (uiState.deleteSuccessEvent) {
            onAccountDeleted()
            viewModel.consumeDeleteSuccess()
        }
    }

    FeatureScreenShell(
        title = "Конфиденциальность",
        subtitle = "Данные, аккаунт и удаление",
        icon = Icons.Filled.Policy,
        onBack = onBack,
        heroFooter = {
            Spacer(Modifier.height(10.dp))
            FeatureHeroChip(
                label = "Защита аккаунта",
                modifier = Modifier.padding(start = 12.dp),
            )
        },
    ) {
        SettingsCapabilityPanel(
            title = "Ваши данные под контролем",
            subtitle = "HealthApp хранит записи на сервере только для синхронизации между устройствами.",
            items = listOf(
                Triple(Icons.Filled.Shield, "Приватность", "Без лишних полей"),
                Triple(Icons.Filled.Lock, "Пароль", "Отдельный доступ"),
                Triple(Icons.Filled.Policy, "Аккаунт", "Удаление навсегда"),
            ),
        )

        FeatureSectionTitle(
            title = "Документы",
            subtitle = "Политика и условия использования",
        )
        FeatureGlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsInfoText(
                    text = "Приложение не ставит медицинских диагнозов и не заменяет консультацию врача. " +
                        "Полные тексты политики конфиденциальности и условий использования открываются в браузере.",
                )
                AppButton(
                    text = "Политика конфиденциальности",
                    onClick = { LegalLinks.openPrivacyPolicy(context) },
                    isSecondary = true,
                )
                AppButton(
                    text = "Условия использования",
                    onClick = { LegalLinks.openTermsOfService(context) },
                    isSecondary = true,
                )
            }
        }

        FeatureSectionTitle(
            title = "Медицинский дневник",
            subtitle = "Симптомы и подтверждённый приём лекарств",
        )
        FeatureGlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsInfoText(
                    text = "Фиксируйте симптомы и просматривайте историю фактического приёма. " +
                        "Нажатие «Принял» в напоминании о лекарстве сохраняет подтверждение на сервере.",
                )
                AppButton(
                    text = "Открыть медицинский дневник",
                    onClick = onOpenHealthDiary,
                    isSecondary = true,
                )
            }
        }

        FeatureSectionTitle(
            title = "Медицинский отчёт",
            subtitle = "Подготовьте фактические записи HealthApp для врача",
        )
        FeatureGlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsInfoText(
                    text = "Выберите период и категории данных. В отчёт попадут только сохранённые записи; " +
                        "отсутствующие показатели не будут заменены нулями. Отчёт не является медицинским заключением.",
                )
                AppButton(
                    text = "Создать отчёт для врача",
                    onClick = onOpenDoctorReport,
                    isSecondary = true,
                )
            }
        }

        FeatureSectionTitle(
            title = "О данных",
            subtitle = "Как хранится информация в HealthApp",
        )

        FeatureGlassCard {
            SettingsInfoText(
                text = "Что можно сделать сейчас:\n" +
                    "• Не вносить в заметки чувствительные диагнозы, если не хотите хранить их на сервере.\n" +
                    "• Использовать отдельный пароль для приложения.\n" +
                    "• На новом телефоне войти в тот же аккаунт — данные подтянутся с сервера.",
            )
        }

        FeatureSectionTitle(
            title = "Перенос данных",
            subtitle = "Импорт с телефона или Health Connect",
        )

        FeatureGlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsInfoText(
                    text = "CSV, JSON и Health Connect подтягиваются на отдельном экране — оттуда же можно проверить, что попало в дневник.",
                )
                AppButton(
                    text = "Открыть импорт",
                    onClick = onOpenDataImport,
                    isSecondary = true,
                )
            }
        }

        FeatureSectionTitle(
            title = "Разрешения устройства",
            subtitle = "Зачем они нужны",
        )
        FeatureGlassCard {
            SettingsInfoText(
                text = "• Уведомления — напоминания о воде, еде и таблетках.\n" +
                    "• Камера — фото еды и обложки тренировок.\n" +
                    "• Геолокация — трек пробежки (только во время живой тренировки).\n" +
                    "• Bluetooth — опциональное подключение Mi Band.\n" +
                    "• Микрофон — опциональный анализ звука сна, если включите.\n" +
                    "• Health Connect — чтение шагов, сна и пульса с вашего согласия.",
            )
        }

        FeatureSectionTitle(
            title = "Удаление аккаунта",
            subtitle = "Безвозвратно: профиль, записи и интеграции",
        )

        FeatureGlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppMessageBanner(
                    text = UserFacingMessages.IRREVERSIBLE_ACCOUNT_DELETE,
                    type = AppMessageType.Warning,
                    title = "Необратимое действие",
                )
                AppMessageBanner(
                    text = UserFacingMessages.PASSWORD_REQUIRED_TO_DELETE,
                    type = AppMessageType.Info,
                )
                GradientFormPanel {
                    Text(
                        text = "Подтверждение паролем",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    GradientOutlinedField(
                        value = uiState.deletePassword,
                        onValueChange = viewModel::updateDeletePassword,
                        label = "Текущий пароль",
                        isPassword = true,
                    )
                }
                uiState.deleteError?.let { err ->
                    FeatureInlineNotice(text = err, isError = true)
                }
                AppButton(
                    text = if (uiState.isDeleting) "Удаляем…" else "Удалить аккаунт навсегда",
                    enabled = !uiState.isDeleting,
                    isSecondary = true,
                    onClick = viewModel::deleteAccount,
                )
            }
        }

        Text(
            text = "Удаление аккаунта отменить нельзя — все записи и интеграции будут стёрты с сервера.",
            style = MaterialTheme.typography.bodySmall,
            color = contentSecondaryColor(),
        )
    }
}
