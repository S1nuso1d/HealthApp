package com.example.healtapp.features.recommendations.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.EmptyStateCard
import com.example.healtapp.core.ui.components.FeatureHighlightPanel
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.components.LoadingView
import com.example.healtapp.core.ui.components.FeatureScreenShell
import com.example.healtapp.core.ui.components.FeatureSectionTitle
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.core.ui.theme.contentSecondaryColor
import com.example.healtapp.features.recommendations.presentation.RecommendationsViewModel
import com.example.healtapp.features.recommendations.presentation.RecommendationUiItem
import java.text.NumberFormat
import com.example.healtapp.data.network.dto.ai.RecommendationWordingRequestDto
import com.example.healtapp.features.recommendations.ui.components.RecommendationCard

@Composable
fun RecommendationsScreen(
    onBack: () -> Unit = {},
) {
    val viewModel: RecommendationsViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<RecommendationUiItem?>(null) }

    FeatureScreenShell(
        title = "Рекомендации",
        subtitle = "Персональные советы по вашему дневнику",
        icon = Icons.Filled.Lightbulb,
        onBack = onBack,
        scrollStateKey = "recommendations",
        compactHeader = true,
        compactHeaderStatus = if (!uiState.isLoading && uiState.error == null) {
            "Период: ${uiState.periodDays} дн."
        } else null,
    ) {
        if (uiState.isLoading) {
            LoadingView()
            return@FeatureScreenShell
        }

        uiState.error?.let { err ->
            FeatureInlineNotice(text = err, isError = true)
            AppButton(
                text = "Повторить",
                onClick = { viewModel.refresh() },
                isSecondary = true,
            )
            return@FeatureScreenShell
        }

        if (uiState.healthScore > 0) {
            FeatureHighlightPanel {
                Column {
                    Text(
                        text = "Индекс здоровья",
                        style = MaterialTheme.typography.labelMedium,
                        color = contentSecondaryColor(),
                    )
                    Text(
                        text = "${uiState.healthScore}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = contentPrimaryColor(),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Активных советов",
                        style = MaterialTheme.typography.labelMedium,
                        color = contentSecondaryColor(),
                    )
                    Text(
                        text = "${uiState.recommendations.size}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = contentPrimaryColor(),
                    )
                }
            }
        }

        FeatureSectionTitle(
            title = "Советы для вас",
            subtitle = "На основе аналитики за ${uiState.periodDays} дней",
        )

        if (uiState.recommendations.isEmpty()) {
            EmptyStateCard(
                title = "Нет активных рекомендаций",
                text = "Заполните сон, воду, питание или шаги — персональные советы появятся здесь.",
                icon = Icons.Filled.Lightbulb,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                uiState.recommendations.forEach { recommendation ->
                    RecommendationCard(item = recommendation, onClick = { selected = recommendation })
                }
            }
        }

        AppButton(
            text = "Обновить рекомендации",
            onClick = { viewModel.refresh() },
            modifier = Modifier.fillMaxWidth(),
            isSecondary = true,
        )
    }

    selected?.let { recommendation ->
        var confirming by remember(recommendation) { mutableStateOf(false) }
        var wording by remember(recommendation) { mutableStateOf<String?>(null) }
        var wordingBusy by remember(recommendation) { mutableStateOf(false) }
        val busy = uiState.dismissingId != null || wordingBusy
        val id = recommendation.savedId
        val explanationSnapshot = recommendation.explanation
        val evidenceSnapshot = explanationSnapshot?.evidence?.singleOrNull()
        if (confirming && id != null && explanationSnapshot != null && evidenceSnapshot != null) {
            AlertDialog(
                onDismissRequest = { confirming = false },
                title = { Text("Уточнить формулировку?") },
                text = {
                    Text("ИИ‑сервису будет передан только этот показатель из дневника: " +
                        "${evidenceSnapshot.label} (${evidenceSnapshot.metric}): " +
                        "${evidenceSnapshot.value} ${evidenceSnapshot.unit}, " +
                        "период ${explanationSnapshot.window_days} дн. " +
                        "Имя, идентификатор аккаунта, отдельные записи и история не передаются. " +
                        "Если ИИ недоступен, останется исходная формулировка.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        confirming = false
                        wordingBusy = true
                        viewModel.recommendationWording(id, RecommendationWordingRequestDto(
                            consent = true,
                            metric = evidenceSnapshot.metric,
                            unit = evidenceSnapshot.unit,
                            value = evidenceSnapshot.value,
                            window_days = explanationSnapshot.window_days,
                        )) { text ->
                            wordingBusy = false
                            wording = text ?: "Не удалось уточнить формулировку. Обоснование совета не изменилось."
                        }
                    }) { Text("Разрешить отправку") }
                },
                dismissButton = { TextButton(onClick = { confirming = false }) { Text("Отмена") } },
            )
            return@let
        }
        AlertDialog(
            onDismissRequest = { if (!busy) selected = null },
            title = { Text("Почему этот совет") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(recommendation.title, fontWeight = FontWeight.SemiBold)
                    val explanation = recommendation.explanation
                    if (explanation == null || explanation.evidence.isEmpty()) {
                        Text("Для этого совета нет отдельного подтверждённого измерения.")
                    } else {
                        Text("Источник: анализ записей дневника. Окно анализа: ${explanation.window_days} дн.")
                        for (evidence in explanation.evidence) {
                            val value = NumberFormat.getNumberInstance().format(evidence.value)
                            val unit = when (evidence.unit) {
                                "hours" -> "ч"
                                "ml" -> "мл"
                                "mg" -> "мг"
                                "steps" -> "шагов"
                                "score_1_10" -> "из 10"
                                else -> ""
                            }
                            Text("${evidence.label}: $value $unit".trim())
                        }
                    }
                    Text("Совет опирается на записи, которые есть в дневнике. Это не диагноз; связь не доказывает причину.")
                    wording?.let { Text(it) }
                    if (id != null && evidenceSnapshot?.metric?.isNotBlank() == true) {
                        TextButton(enabled = !busy, onClick = { confirming = true }) {
                            Text(if (wordingBusy) "Уточняем…" else "Уточнить формулировку")
                        }
                    }
                    uiState.actionError?.let { FeatureInlineNotice(text = it, isError = true) }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = { selected = null }) { Text("Закрыть") }
            },
            dismissButton = {
                if (id != null) {
                    TextButton(enabled = !busy, onClick = { viewModel.dismiss(id) { selected = null } }) {
                        Text(if (busy) "Скрываем…" else "Не подходит")
                    }
                }
            },
        )
    }
}
