package com.example.healtapp.features.miband.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.FeatureCardDivider
import com.example.healtapp.core.ui.components.FeatureGlassCard
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.components.FeatureScreenShell
import com.example.healtapp.core.ui.components.FeatureSectionTitle
import com.example.healtapp.core.ui.components.GradientFormPanel
import com.example.healtapp.core.ui.components.GradientOutlinedField
import com.example.healtapp.core.ui.theme.contentSecondaryColor
import com.example.healtapp.features.miband.presentation.MiBandConnectionViewModel
import com.example.healtapp.features.settings.ui.components.SettingsInfoText
import com.example.healtapp.miband.MiBandConnectionPhase
import com.example.healtapp.miband.isStandardBand8NameHint

@Composable
fun MiBandConnectionScreen(
    onBack: () -> Unit = {},
) {
    val viewModel: MiBandConnectionViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.refreshPermissions() }

    DisposableEffect(viewModel) {
        onDispose { viewModel.stopScan() }
    }

    val phase = uiState.blePhase
    val statusLabel = phaseLabel(phase)

    FeatureScreenShell(
        title = "Экспериментальный BLE",
        subtitle = "Дополнительный режим для Mi Band 8",
        icon = Icons.Filled.Watch,
        onBack = onBack,
        compactHeader = true,
        compactHeaderStatus = statusLabel,
    ) {
        uiState.error?.let { FeatureInlineNotice(text = it, isError = true) }
        uiState.message?.let { FeatureInlineNotice(text = it) }

        SettingsInfoText(
            text = "Для обычного импорта используйте Health Connect. Этот режим предназначен только для тестирования: работа с конкретной моделью и прошивкой не подтверждена.",
        )

        if (!uiState.permissionsOk) {
            FeatureGlassCard {
                SettingsInfoText(
                    text = "Для сканирования BLE нужны разрешения Bluetooth" +
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) " и геолокации" else "",
                )
                AppButton(
                    text = "Выдать разрешения",
                    onClick = {
                        permissionLauncher.launch(MiBandConnectionViewModel.requiredBlePermissions())
                    },
                )
            }
        }

        FeatureSectionTitle(title = "Проверка обнаружения")
        SettingsInfoText(
            text = "Поиск до 10 секунд не сопрягает браслет, не читает измерения и не проверяет работу одновременно с Mi Fitness.",
        )

        FeatureGlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Состояние Bluetooth: $statusLabel",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (uiState.scanCompleted && uiState.scanned.isEmpty()) {
                    SettingsInfoText(text = "Устройство не найдено за эту проверку. Это не доказывает несовместимость.")
                }
                uiState.bleStatusMessage?.takeIf { phase != MiBandConnectionPhase.Idle }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentSecondaryColor(),
                    )
                }
                AppButton(
                    text = if (phase == MiBandConnectionPhase.Scanning) {
                        "Сканирование…"
                    } else {
                        "Проверить видимость браслета"
                    },
                    enabled = uiState.permissionsOk && !uiState.isBusy &&
                        (phase == MiBandConnectionPhase.Idle || phase == MiBandConnectionPhase.Error),
                    onClick = viewModel::startScan,
                )
                AppButton(
                    text = "Остановить поиск",
                    isSecondary = true,
                    enabled = !uiState.isBusy,
                    onClick = viewModel::stopScan,
                )
            }
        }

        if (uiState.scanned.isNotEmpty()) {
            FeatureSectionTitle(title = "Найденные устройства")
            SettingsInfoText(text = "Найденное Bluetooth-устройство не означает подтверждённую совместимость.")
            FeatureGlassCard {
                Column {
                    uiState.scanned.forEachIndexed { index, dev ->
                        if (index > 0) FeatureCardDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.selectDevice(dev.address) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = uiState.selectedAddress == dev.address,
                                onClick = { viewModel.selectDevice(dev.address) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = dev.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = if (isStandardBand8NameHint(dev.name)) {
                                        "По имени похоже на обычный Band 8"
                                    } else {
                                        "Точная модель не определена"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = contentSecondaryColor(),
                                )
                            }
                        }
                    }
                }
            }
            FeatureSectionTitle(title = "Экспериментальное подключение с имеющимся ключом")
            GradientFormPanel {
                GradientOutlinedField(
                    value = uiState.draftAuthKey,
                    onValueChange = viewModel::onAuthKeyChange,
                    label = "Имеющийся ключ сопряжения",
                    isPassword = true,
                )
            }
            AppButton(
                text = if (uiState.isBusy) "Подключение…" else "Подключить выбранный",
                enabled = !uiState.isBusy && uiState.permissionsOk && uiState.selectedAddress != null && uiState.draftAuthKey.isNotBlank(),
                onClick = viewModel::connectSelected,
            )
        }

        uiState.device?.let { saved ->
            FeatureSectionTitle(title = "Сохранённое устройство")
            FeatureGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = saved.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = saved.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentSecondaryColor(),
                    )
                    if (saved.lastSteps > 0) {
                        Text(
                            text = "Последняя синхронизация: ${saved.lastSteps} шагов, пульс ${saved.lastHeartRate}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    saved.liveSteps?.let {
                        Text(
                            text = "Сейчас с браслета: $it шагов, пульс ${saved.liveHeartRate}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            AppButton(
                text = "Переподключить",
                enabled = !uiState.isBusy,
                isSecondary = true,
                onClick = viewModel::reconnectSaved,
            )
            AppButton(
                text = if (uiState.isBusy) "Синхронизация…" else "Синхронизировать → сервер",
                enabled = !uiState.isBusy && saved.phase == MiBandConnectionPhase.Ready,
                onClick = viewModel::syncNow,
            )
            AppButton(
                text = "Отключить BLE",
                isSecondary = true,
                enabled = !uiState.isBusy,
                onClick = viewModel::disconnect,
            )
            AppButton(
                text = "Забыть устройство",
                isSecondary = true,
                enabled = !uiState.isBusy,
                onClick = viewModel::clearPairing,
            )
        }

    }
}

private fun phaseLabel(phase: MiBandConnectionPhase): String = when (phase) {
    MiBandConnectionPhase.Idle -> "Не подключено"
    MiBandConnectionPhase.Scanning -> "Сканирование"
    MiBandConnectionPhase.Connecting -> "Подключение"
    MiBandConnectionPhase.Discovering -> "Проверка устройства"
    MiBandConnectionPhase.Authenticating -> "Аутентификация"
    MiBandConnectionPhase.Ready -> "Bluetooth-связь установлена"
    MiBandConnectionPhase.Syncing -> "Синхронизация"
    MiBandConnectionPhase.Error -> "Ошибка"
}
