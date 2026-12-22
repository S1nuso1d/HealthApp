package com.example.healtapp.features.dashboard.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.features.recommendations.presentation.RecommendationFormatting
import com.example.healtapp.features.recommendations.presentation.RecommendationPriorityKind
import com.example.healtapp.features.recommendations.presentation.RecommendationUiItem

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardRecommendationCard(
    item: RecommendationUiItem,
    onClick: (() -> Unit)? = null,
    emphasized: Boolean = false,
    compact: Boolean = false,
) {
    val body = RecommendationFormatting.body(item.description, item.action, item.personalizedTip)
    val colors = MaterialTheme.colorScheme
    val (priorityBackground, priorityText) = when (RecommendationFormatting.priorityKind(item.priority)) {
        RecommendationPriorityKind.HIGH -> colors.errorContainer to colors.onErrorContainer
        RecommendationPriorityKind.MEDIUM -> colors.primaryContainer to colors.onPrimaryContainer
        RecommendationPriorityKind.LOW -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    var evidenceExpanded by rememberSaveable(item.title, item.description) { mutableStateOf(false) }

    AppCard(onClick = onClick, quiet = compact, highlight = emphasized) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = priorityBackground,
                    contentColor = priorityText,
                ) {
                    Text(
                        text = RecommendationFormatting.priorityLabelRu(item.priority),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = RecommendationFormatting.categoryLabelRu(item.category),
                    modifier = Modifier.padding(vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            body.evidence?.let { evidence ->
                val foldEvidence = compact && evidence.length > 140
                if (foldEvidence) {
                    TextButton(
                        onClick = { evidenceExpanded = !evidenceExpanded },
                        modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                    ) {
                        Text(if (evidenceExpanded) "Скрыть обоснование" else "На чём основано")
                    }
                }
                if (!foldEvidence || evidenceExpanded) {
                    RecommendationTextBlock("Наблюдение", evidence)
                }
            }
            body.action?.let { RecommendationTextBlock("Что можно сделать", it) }
            body.fallback?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RecommendationTextBlock(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
