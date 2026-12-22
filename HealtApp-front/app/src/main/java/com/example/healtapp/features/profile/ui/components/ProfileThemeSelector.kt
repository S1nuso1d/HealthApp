package com.example.healtapp.features.profile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.theme.ThemeMode
import com.example.healtapp.data.preferences.ChartMetric
import com.example.healtapp.data.preferences.ChartStyle

@Composable
fun ProfileThemeSelector(
    charts: Map<ChartMetric, ChartStyle>,
    onChartSelected: (ChartMetric, ChartStyle) -> Unit,
    whiteBar: Boolean,
    onBarSelected: (Boolean) -> Unit,
    selected: ThemeMode,
    onSelected: (ThemeMode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AppearanceChoices("Тема приложения") {
            listOf(
                ThemeMode.LIGHT to "Светлая",
                ThemeMode.DARK to "Тёмная",
                ThemeMode.SYSTEM to "Системная",
            ).forEach { (mode, title) ->
                AppearanceChoice(title, selected == mode, { onSelected(mode) }) {
                    ProfileThemePreview(mode)
                }
            }
        }

        AppearanceChoices("Нижняя панель навигации") {
            AppearanceChoice("Чёрная", !whiteBar, { onBarSelected(false) }) { ProfileNavPreview(white = false) }
            AppearanceChoice("Белая", whiteBar, { onBarSelected(true) }) { ProfileNavPreview(white = true) }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Графики за неделю", style = MaterialTheme.typography.titleMedium)
            ChartMetric.entries.forEach { metric ->
                AppearanceChoices(metric.title, compactTitle = true) {
                    ChartStyle.entries.forEach { style ->
                        AppearanceChoice(
                            title = style.title,
                            active = (charts[metric] ?: ChartStyle.BARS) == style,
                            onClick = { onChartSelected(metric, style) },
                        ) {
                            ProfileChartPreview(style)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceChoices(
    title: String,
    compactTitle: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = if (compactTitle) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
        )
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content()
        }
    }
}

@Composable
private fun AppearanceChoice(
    title: String,
    active: Boolean,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.RadiusM),
        border = BorderStroke(
            Dimens.BorderWidth,
            if (active) colors.primary else colors.outline.copy(alpha = .35f),
        ),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (active) colors.primaryContainer.copy(alpha = .35f) else colors.surface,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .selectable(selected = active, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(width = 54.dp, height = 38.dp)
                    .background(colors.surfaceVariant.copy(alpha = .40f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                preview()
            }
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            RadioButton(selected = active, onClick = null)
        }
    }
}
