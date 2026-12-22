package com.example.healtapp.features.settings.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.FeatureCollapsibleCard
import com.example.healtapp.core.ui.components.FeatureGlassCard
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.components.FeatureScreenShell
import com.example.healtapp.core.ui.components.GradientFormPanel
import com.example.healtapp.core.ui.components.GradientOutlinedField
import com.example.healtapp.core.ui.theme.contentSecondaryColor
import com.example.healtapp.data.healthconnect.HealthConnectReader
import com.example.healtapp.data.healthconnect.StepSourceDiagnostics
import com.example.healtapp.data.healthconnect.stepWriterLabel
import com.example.healtapp.features.settings.presentation.IntegrationsViewModel
import com.example.healtapp.features.receptoria.ReceptoriaEntry
import com.example.healtapp.features.settings.ui.components.SettingsInfoText
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun IntegrationsScreen(
    onBack: () -> Unit = {},
    onOpenMiBandBle: () -> Unit = {},
    registrationMode: Boolean = false,
    onContinueToApp: (() -> Unit)? = null,
    onOpenReceptoria: (() -> Unit)? = null,
) {
    val viewModel: IntegrationsViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val stepSources by viewModel.stepSources.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showFatSecretOAuth by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshHealthConnectAvailability()
                viewModel.refreshHealthConnectPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hcPermissionContract = remember { PermissionController.createRequestPermissionResultContract() }
    val hcPermissionLauncher = rememberLauncherForActivityResult(hcPermissionContract) {
        viewModel.refreshHealthConnectPermissions()
    }

    val healthConnectStatus = when {
        uiState.healthConnectNeedsProviderUpdate -> "Нужны установка или обновление"
        !uiState.healthConnectSupported -> "Недоступен"
        !uiState.healthConnectConsentEnabled -> "Выключен для аккаунта"
        !uiState.healthConnectPermissionsGranted -> "Нет доступа к показателям"
        else -> "Доступ к показателям выдан"
    }


    FeatureScreenShell(
        title = if (registrationMode) "Подключи сервисы" else "Центр устройств",
        subtitle = if (registrationMode) {
            "Health Connect и FatSecret — можно настроить сейчас или позже"
        } else {
            "Часы, браслеты и источники данных"
        },
        icon = Icons.Filled.Sync,
        onBack = onBack,
        compactHeader = true,
        compactHeaderStatus = "Health Connect · $healthConnectStatus",
    ) {
        uiState.error?.let { FeatureInlineNotice(text = it, isError = true) }
        uiState.message?.let { FeatureInlineNotice(text = it) }

        if (!registrationMode && onOpenReceptoria != null) ReceptoriaEntry(onOpen = onOpenReceptoria)

        FeatureCollapsibleCard(
            title = "Health Connect",
            subtitle = healthConnectStatus,
            initiallyExpanded = true,
        ) {
            val consentAccount = uiState.healthConnectAccount
            if (uiState.healthConnectConsentEnabled) {
                SettingsInfoText(text = "Выключение остановит чтение и новые отправки в этой сессии. После нового входа доступ выключен. Уже сохранённые записи и разрешения Android останутся без изменений.")
                AppButton(
                    text = "Выключить для этого аккаунта",
                    isSecondary = true,
                    onClick = { consentAccount?.let { viewModel.setHealthConnectConsent(it, false) } },
                )
            }
            if (!uiState.healthConnectSupported && !uiState.healthConnectNeedsProviderUpdate) {
                SettingsInfoText(
                    text = "Health Connect недоступен. Для Android 9–13 нужно приложение из Google Play; на Android 14 и новее Health Connect встроен в настройки. В рабочем профиле он не поддерживается.",
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (uiState.healthConnectNeedsProviderUpdate) {
                        SettingsInfoText(
                            text = "Установите или обновите Health Connect, затем вернитесь сюда.",
                        )
                        AppButton(
                            text = "Открыть страницу в Play Маркете",
                            enabled = !uiState.isBusy,
                            onClick = {
                                val url =
                                    "https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata"
                                runCatching { context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(url)),
                                ) }.onFailure {
                                    viewModel.reportHealthConnectPermissionError("Не удалось открыть Google Play. Проверьте Health Connect в настройках телефона.")
                                }
                            },
                        )
                    }

                    val lastImport = uiState.lastHealthConnectImportAt?.let {
                        DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm").withZone(ZoneId.systemDefault()).format(it)
                    }
                    SettingsInfoText(
                        text = "Последний завершённый импорт в этом сеансе: " + (lastImport ?: "ещё не выполнялся"),
                    )

                    if (uiState.healthConnectCanRequestPermissions && !uiState.healthConnectConsentEnabled) {
                        SettingsInfoText(
                            text = "Разрешите этому аккаунту читать выбранные данные из Health Connect: шаги, сон, тренировки, питание и показатели здоровья. Приложение может показать шаги с устройства; только при ручном импорте данные за период до 30 дней отправляются на сервер HealthApp. Разрешения Android не заменяют этот выбор.",
                        )
                        AppButton(
                            text = "Разрешить для этого аккаунта",
                            enabled = consentAccount != null && !uiState.isBusy,
                            onClick = { consentAccount?.let { viewModel.setHealthConnectConsent(it, true) } },
                        )
                        if (consentAccount == null) {
                            SettingsInfoText(text = "Войдите в HealthApp, чтобы включить доступ.")
                        }
                    }
                    if (uiState.healthConnectCanRequestPermissions && uiState.healthConnectConsentEnabled) {
                        SettingsInfoText(
                            text = if (uiState.healthConnectPermissionsGranted) {
                                "Есть разрешения Android для ручного импорта. Он охватывает до 30 последних дней в пределах истории, которую разрешает Health Connect. Шаги отправляются отдельно на экране «Движение»."
                            } else {
                                "Выбери показатели, которыми хочешь поделиться с HealthApp."
                            },
                        )
                        AppButton(
                            text = "Настроить разрешения",
                            enabled = !uiState.isBusy,
                            onClick = {
                                runCatching {
                                    hcPermissionLauncher.launch(HealthConnectReader.requiredReadPermissions())
                                }.onFailure { e ->
                                    viewModel.reportHealthConnectPermissionError(
                                        e.message ?: "Не удалось открыть запрос разрешений",
                                    )
                                }
                            },
                        )
                        if (uiState.healthConnectPermissionsGranted) {
                            AppButton(
                                text = if (uiState.isBusy) "Синхронизация…" else "Импортировать измерения и тренировки",
                                enabled = !uiState.isBusy,
                                onClick = { viewModel.syncFromHealthConnect(30) },
                            )
                        }
                    }
                }
            }
        }

        FeatureCollapsibleCard(
            title = "Часы и браслеты",
            subtitle = "Через приложение производителя",
            initiallyExpanded = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsInfoText(
                    text = "Сначала синхронизируйте часы или браслет в приложении производителя. Если оно умеет записывать данные в Health Connect, включите эту настройку и разрешите HealthApp читать нужные показатели.",
                )
                SettingsInfoText(
                    text = "Для Xiaomi проверьте раздел «Сторонние данные» в Mi Fitness. Для Garmin, Galaxy Watch и Amazfit сначала синхронизируйте данные в Garmin Connect, Samsung Health или Zepp соответственно. Возможности экспорта зависят от модели, региона и версии приложения.",
                )
                SettingsInfoText(
                    text = when (val state = stepSources) {
                        StepSourceDiagnostics.NotChecked -> "Можно проверить, какие приложения участвовали в расчёте шагов за последние 7 дней."
                        StepSourceDiagnostics.Checking -> "Проверяем источники шагов…"
                        StepSourceDiagnostics.Unsupported -> "Health Connect недоступен. Проверьте раздел Health Connect выше."
                        StepSourceDiagnostics.PermissionRequired -> "Разрешите чтение шагов в разделе Health Connect выше."
                        StepSourceDiagnostics.Empty -> "За последние 7 дней источники шагов не найдены. Проверьте экспорт в приложении производителя."
                        StepSourceDiagnostics.Error -> "Не получилось проверить источники. Попробуйте ещё раз."
                        is StepSourceDiagnostics.Observed -> "Источники, участвовавшие в расчёте шагов: " + state.packages.joinToString(transform = ::stepWriterLabel) +
                            ". Это не подтверждает модель браслета или его текущее подключение."
                    },
                )
                AppButton(
                    text = "Проверить источники шагов",
                    enabled = uiState.healthConnectConsentEnabled && stepSources != StepSourceDiagnostics.Checking,
                    onClick = viewModel::checkStepSources,
                )
            }
        }

        FeatureCollapsibleCard(
            title = "Экспериментальный режим BLE",
            subtitle = "Mi Band 8 · требуется ключ сопряжения",
            initiallyExpanded = false,
        ) {
            SettingsInfoText(
                text = "Только для экспериментов с Mi Band 8. Нужен уже имеющийся ключ сопряжения. Работа с конкретным браслетом не подтверждена; для обычного импорта используйте Health Connect.",
            )
            AppButton(
                text = "Открыть экспериментальный BLE",
                enabled = !uiState.isBusy,
                onClick = onOpenMiBandBle,
            )
        }

        FeatureCollapsibleCard(
            title = "FatSecret",
            subtitle = if (registrationMode) {
                "Поиск через сервер (.env)"
            } else {
                "Поиск, штрихкод, OAuth"
            },
            initiallyExpanded = registrationMode,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GradientFormPanel {
                    Text(
                        text = "Поиск продуктов",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    GradientOutlinedField(
                        value = uiState.fatSecretSearchQuery,
                        onValueChange = viewModel::updateFatSecretSearchQuery,
                        label = "Например, овсянка",
                    )
                }
                AppButton(
                    text = if (uiState.isBusy) "Запрос…" else "Поиск через API",
                    enabled = !uiState.isBusy,
                    onClick = viewModel::searchFatSecretFoods,
                )
                if (!registrationMode) {
                    AppButton(
                        text = "Отвязать FatSecret",
                        enabled = !uiState.isBusy,
                        isSecondary = true,
                        onClick = viewModel::unlinkFatSecret,
                    )
                }
                AppButton(
                    text = if (showFatSecretOAuth) {
                        "Скрыть привязку OAuth к дневнику"
                    } else {
                        "Дополнительно: OAuth токены дневника FatSecret"
                    },
                    enabled = !uiState.isBusy,
                    isSecondary = true,
                    onClick = { showFatSecretOAuth = !showFatSecretOAuth },
                )
                if (showFatSecretOAuth) {
                    GradientFormPanel {
                        Text(
                            text = "OAuth токены",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Resource owner token и secret из кабинета разработчика FatSecret.",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentSecondaryColor(),
                        )
                        GradientOutlinedField(
                            value = uiState.fatSecretToken,
                            onValueChange = viewModel::updateFatSecretToken,
                            label = "Access token (OAuth key)",
                            isPassword = true,
                        )
                        GradientOutlinedField(
                            value = uiState.fatSecretSecret,
                            onValueChange = viewModel::updateFatSecretSecret,
                            label = "Access secret (OAuth secret)",
                            isPassword = true,
                        )
                    }
                    AppButton(
                        text = if (uiState.isBusy) "Подождите…" else "Привязать FatSecret",
                        enabled = !uiState.isBusy,
                        onClick = viewModel::linkFatSecret,
                    )
                }
            }
        }

        uiState.fatSecretPreview?.let { raw ->
            FeatureGlassCard {
                Text(
                    text = "Ответ API",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = raw,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentSecondaryColor(),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                )
            }
        }

        if (registrationMode && onContinueToApp != null) {
            AppButton(
                text = "Продолжить в приложение",
                enabled = !uiState.isBusy,
                onClick = onContinueToApp,
            )
            AppButton(
                text = "Пропустить этот шаг",
                enabled = !uiState.isBusy,
                isSecondary = true,
                onClick = onContinueToApp,
            )
        }
    }
}
