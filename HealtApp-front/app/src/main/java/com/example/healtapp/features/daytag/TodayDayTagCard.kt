package com.example.healtapp.features.daytag

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.R
import com.example.healtapp.core.ui.components.AppCard

/**
 * «Сегодня особенный день?»: болезнь, поездка или стресс. Помеченный день не попадает в поиск
 * закономерностей — иначе один больной день исказит выводы о сне и привычках.
 */
@Composable
fun TodayDayTagCard(modifier: Modifier = Modifier) {
    val viewModel: DayTagViewModel = hiltViewModel()
    val selected by viewModel.tag.collectAsStateWithLifecycle()

    AppCard(modifier = modifier) {
        Text(
            text = stringResource(R.string.daytag_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(
                when (selected) {
                    null -> R.string.daytag_hint
                    "ill" -> R.string.daytag_active_ill
                    else -> R.string.daytag_active
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier,
        ) {
            listOf(
                "ill" to R.string.daytag_ill,
                "travel" to R.string.daytag_travel,
                "stress" to R.string.daytag_stress,
            ).forEach { (tag, label) ->
                FilterChip(
                    selected = selected == tag,
                    onClick = { viewModel.toggle(tag) },
                    label = {
                        Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
