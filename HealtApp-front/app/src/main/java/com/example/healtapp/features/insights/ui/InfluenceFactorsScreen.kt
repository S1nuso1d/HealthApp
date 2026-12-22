package com.example.healtapp.features.insights.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.example.healtapp.R
import com.example.healtapp.core.ui.design.ConfidenceMeter
import com.example.healtapp.data.network.dto.analytics.InfluenceComparisonDto
import com.example.healtapp.features.insights.presentation.ConfidenceWords
import java.util.Locale
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppMessageBanner
import com.example.healtapp.core.ui.components.AppMessageType
import com.example.healtapp.core.ui.components.EmptyStateCard
import com.example.healtapp.core.ui.components.ErrorStateView
import com.example.healtapp.core.ui.components.FeatureScreenShell
import com.example.healtapp.core.ui.components.FeatureSectionTitle
import com.example.healtapp.core.ui.components.LoadingView
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.data.network.dto.analytics.HabitExperimentDto
import com.example.healtapp.data.network.dto.analytics.HoursBeforeSleepBucketDto
import com.example.healtapp.data.network.dto.analytics.InfluenceFactorDto
import com.example.healtapp.features.insights.presentation.InfluenceFactorsViewModel
import kotlinx.coroutines.delay

@Composable
fun InfluenceFactorsScreen(
    onBack: () -> Unit,
    viewModel: InfluenceFactorsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    FeatureScreenShell(
        title = "Связи в записях",
        subtitle = "Наблюдения из дневника, не медицинский вывод",
        icon = Icons.Filled.Insights,
        onBack = onBack,
        scrollStateKey = "influence_factors",
        compactHeader = true,
    ) {
        val notice = uiState.notice
        LaunchedEffect(notice) {
            if (notice.isNullOrBlank()) return@LaunchedEffect
            delay(3200)
            viewModel.consumeNotice()
        }
        notice?.let {
            AppMessageBanner(text = it, type = AppMessageType.Success)
        }
        uiState.activeExperiment?.takeIf { it.status == "active" }?.let { experiment ->
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                    Text(
                        "Сейчас идёт эксперимент",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        experiment.title.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = contentPrimaryColor(),
                    )
                    Text(
                        "День ${experiment.daysElapsed.coerceAtLeast(1)} из ${experiment.daysTotal}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        if (uiState.data != null) {
            FeatureSectionTitle(title = "Наблюдения", subtitle = "Совпадение не доказывает причину")
        }
        HoursBeforeSleepCard(buckets = uiState.circadian?.hoursBeforeSleep.orEmpty())
        RecentExperimentsCard(items = uiState.recentExperiments)
        when {
            uiState.isLoading -> LoadingView()
            uiState.error != null -> {
                ErrorStateView(message = uiState.error!!, onRetry = viewModel::refresh)
            }
            uiState.data?.hasEnoughData != true -> EmptyStateCard(
                title = "Пока мало записей",
                text = uiState.data?.message
                    ?: "Нужно больше записей сна, еды и воды, чтобы увидеть возможные связи.",
                icon = Icons.Filled.Insights,
            )
            uiState.data?.factors.isNullOrEmpty() -> EmptyStateCard(
                title = "Пока нет закономерностей",
                text = "Продолжайте вести дневник. Закономерности появятся, если данные будут их подтверждать.",
                icon = Icons.Filled.Insights,
            )
            else -> {
                uiState.data?.factors.orEmpty().forEach { factor ->
                    InfluenceFactorCard(
                        factor = factor,
                        isStarting = uiState.startingFactorId == factor.id,
                        experimentActive = uiState.activeExperiment?.status == "active" &&
                            uiState.activeExperiment?.factorId == factor.id,
                        onStartExperiment = {
                            viewModel.startExperiment(factor.id.orEmpty(), factor.title)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun InfluenceFactorCard(
    factor: InfluenceFactorDto,
    isStarting: Boolean,
    experimentActive: Boolean,
    onStartExperiment: () -> Unit,
) {
    val comparison = factor.comparison
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            Text(
                text = factor.title.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentPrimaryColor(),
            )
            factor.description?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium)
            }
            comparison?.proofLine?.let { proof ->
                Text(
                    text = proof,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentPrimaryColor(),
                )
            }
            Text(
                text = "Связано с показателем: ${factor.affectsMetricTitle ?: "самочувствие"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val certainty = factor.confidence?.takeIf { it.isFinite() && it in 0.0..1.0 }
            if (certainty == null) {
                Text("Уверенность не оценена", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val level = ConfidenceWords.level(certainty)
                ConfidenceMeter(
                    level = level,
                    caption = stringResource(
                        when (level) {
                            1 -> R.string.confidence_1
                            2 -> R.string.confidence_2
                            3 -> R.string.confidence_3
                            else -> R.string.confidence_4
                        },
                    ),
                )
            }
            if (comparison != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
                ) {
                    ComparisonCell(
                        title = comparison.withDays?.let { "С фактором · $it дн." } ?: "С фактором",
                        value = comparison.withFactorValue,
                        note = comparison.withFactorNote,
                        unit = comparison.unitLabel,
                        modifier = Modifier.weight(1f),
                    )
                    ComparisonCell(
                        title = comparison.withoutDays?.let { "Без фактора · $it дн." } ?: "Без фактора",
                        value = comparison.withoutFactorValue,
                        note = comparison.withoutFactorNote,
                        unit = comparison.unitLabel,
                        modifier = Modifier.weight(1f),
                    )
                }
                var expanded by rememberSaveable(factor.id) { mutableStateOf(false) }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(stringResource(if (expanded) R.string.how_we_know_hide else R.string.how_we_know_show))
                }
                AnimatedVisibility(visible = expanded) {
                    EvidenceDetails(comparison)
                }
            }
            if (factor.impact != "positive") {
                AppButton(
                    text = when {
                        experimentActive -> "Эксперимент уже идёт"
                        isStarting -> "Запускаем…"
                        else -> "Попробовать 7 дней"
                    },
                    onClick = onStartExperiment,
                    enabled = !isStarting && !experimentActive,
                )
            }
        }
    }
}

/** Основание наблюдения: объём групп и разброс разницы. */
@Composable
private fun EvidenceDetails(comparison: InfluenceComparisonDto) {
    val ru = Locale.forLanguageTag("ru")
    val unit = comparison.unitLabel?.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
    fun fmt(value: Double) = String.format(ru, "%.1f", value) + unit

    Column(
        modifier = Modifier.animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val withValue = comparison.withFactorValue?.takeIf { it.isFinite() }
        val withoutValue = comparison.withoutFactorValue?.takeIf { it.isFinite() }
        if (withValue != null && withoutValue != null) {
            val diff = withValue - withoutValue
            val low = comparison.ciLow?.takeIf { it.isFinite() }
            val high = comparison.ciHigh?.takeIf { it.isFinite() }
            Text(
                text = if (low != null && high != null) {
                    stringResource(R.string.evidence_shift, fmt(diff), fmt(low), fmt(high))
                } else {
                    stringResource(R.string.evidence_shift_single, fmt(diff))
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        val withDays = comparison.withDays
        val withoutDays = comparison.withoutDays
        if (withDays != null && withoutDays != null) {
            Text(stringResource(R.string.evidence_days, withDays, withoutDays), style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            text = stringResource(R.string.evidence_caveat),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ComparisonCell(
    title: String,
    value: Double?,
    note: String?,
    unit: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val formatted = value?.takeIf { it.isFinite() }?.let { v ->
            val number = if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(v)
            if (unit.isNullOrBlank()) number else "$number $unit"
        } ?: "—"
        Text(formatted, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        note?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HoursBeforeSleepCard(buckets: List<HoursBeforeSleepBucketDto>) {
    if (buckets.isEmpty()) return
    val maxHours = buckets.maxOf { it.sleepHours ?: 0.0 }.coerceAtLeast(1.0)
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            Text(
                "Ужин и длительность сна",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentPrimaryColor(),
            )
            Text(
                "Средний сон в зависимости от того, за сколько часов до отбоя был последний приём пищи.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            buckets.forEach { bucket ->
                val hours = bucket.sleepHours ?: 0.0
                val shortest = buckets.minByOrNull { it.sleepHours ?: Double.MAX_VALUE }?.bucket
                val tallest = buckets.maxByOrNull { it.sleepHours ?: 0.0 }?.bucket
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            (bucket.label ?: bucket.bucket.orEmpty()) + when (bucket.bucket) {
                                shortest -> " · короче"
                                tallest -> " · длиннее"
                                else -> ""
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (bucket.bucket == shortest || bucket.bucket == tallest) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                        )
                        Text(
                            "${"%.1f".format(hours)} ч · ${bucket.nights} ноч.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (hours / maxHours).toFloat().coerceIn(0.08f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (bucket.bucket == shortest) 14.dp else 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentExperimentsCard(items: List<HabitExperimentDto>) {
    if (items.isEmpty()) return
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            Text(
                "Прошлые эксперименты",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentPrimaryColor(),
            )
            items.forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        item.title.orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val summary = item.resultSummary?.takeIf { it.isNotBlank() }
                        ?: listOfNotNull(item.startedOn, item.endsOn).joinToString(" — ")
                    if (summary.isNotBlank()) {
                        Text(
                            summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
