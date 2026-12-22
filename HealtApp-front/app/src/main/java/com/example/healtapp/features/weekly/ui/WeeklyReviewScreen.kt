package com.example.healtapp.features.weekly.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.EmptyStateCard
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.components.FeatureScreenShell
import com.example.healtapp.core.ui.components.FeatureSectionTitle
import com.example.healtapp.core.ui.components.LoadingView
import com.example.healtapp.features.weekly.presentation.WeeklyObservationUi
import com.example.healtapp.features.weekly.presentation.coverageLabel
import com.example.healtapp.features.weekly.presentation.metricDeltaLabel
import com.example.healtapp.features.weekly.presentation.metricValueLabel
import com.example.healtapp.features.weekly.ui.components.WeeklyStoryCard
import com.example.healtapp.features.weekly.presentation.WeeklyReviewViewModel

@Composable
fun WeeklyReviewScreen(
    onBack: () -> Unit,
    viewModel: WeeklyReviewViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    FeatureScreenShell(
        title = "Разбор недели",
        subtitle = "Записи дневника и сравнение периодов",
        icon = Icons.Filled.AutoStories,
        onBack = onBack,
        scrollStateKey = "weekly_review",
        compactHeader = true,
    ) {
        WeeklyStoryCard()
        when {
            uiState.isLoading -> LoadingView()
            else -> {
                uiState.overviewUnavailable?.let { message ->
                    FeatureInlineNotice(text = message, isError = true)
                    AppButton(text = "Повторить", onClick = viewModel::refresh, isSecondary = true)
                }
                uiState.weeklySummary?.let { WeeklyObservationBlock(it) }
                val brief = uiState.brief
                if (brief == null && uiState.isBriefLoading) {
                    FeatureInlineNotice(text = "Загружаем ИИ-разбор…")
                } else if (brief == null) {
                    EmptyStateCard(
                        title = if (uiState.briefUnavailable != null) "Разбор недоступен" else "Пока нет разбора",
                        text = uiState.briefUnavailable ?: "Итоги появятся, когда накопятся записи за неделю.",
                        icon = Icons.Filled.AutoStories,
                    )
                } else {
                    AppCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = when (brief.source) {
                                    "fallback" -> "Автоматическая сводка · без ИИ"
                                    "llm" -> "ИИ-разбор по дневнику"
                                    else -> "Разбор по дневнику"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(brief.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(brief.summary, style = MaterialTheme.typography.bodyLarge)
                            Text("Это наблюдения по вашим записям, не медицинское заключение.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (brief.keyPoints.isNotEmpty()) {
                        FeatureSectionTitle(title = "Главное", subtitle = "На что обратить внимание")
                        AppCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                brief.keyPoints.forEach { point ->
                                    Text("• $point", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

            }
        }
    }
}

@Composable
private fun WeeklyObservationBlock(summary: WeeklyObservationUi) {
    FeatureSectionTitle(
        title = "Итоги периода",
        subtitle = summary.currentWindow ?: "Даты наблюдений не указаны",
    )
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Средние за дни с записями. Калории — по внесённым приёмам пищи, не обязательно за весь день.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!summary.hasCoverage) {
                Text("Число дней с записями по каждому показателю неизвестно.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            summary.metrics.forEach { row ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${row.metric.label}: ${metricValueLabel(row.currentAverage, row.metric)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    if (summary.hasCoverage) {
                        Text(coverageLabel(row.currentDays, summary.periodDays), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    FeatureSectionTitle(title = "Сравнение периодов", subtitle = null)
    if (!summary.hasCoverage) {
        FeatureInlineNotice(text = "Сравнение недоступно: нет дат обоих периодов и сведений о днях с записями.")
        return
    }
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Предыдущий: ${summary.previousWindow}", style = MaterialTheme.typography.bodyMedium)
            Text("Текущий: ${summary.currentWindow}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Оба периода — завершённые календарные дни по UTC. Для сравнения нужно не менее ${summary.minimumDays} дней с записями по показателю в каждом периоде.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            summary.metrics.forEach { row ->
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(row.metric.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Было: ${metricValueLabel(row.previousAverage, row.metric)} · ${coverageLabel(row.previousDays, summary.periodDays)}", style = MaterialTheme.typography.bodySmall)
                    Text("Стало: ${metricValueLabel(row.currentAverage, row.metric)} · ${coverageLabel(row.currentDays, summary.periodDays)}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        metricDeltaLabel(row.delta, row.metric),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
