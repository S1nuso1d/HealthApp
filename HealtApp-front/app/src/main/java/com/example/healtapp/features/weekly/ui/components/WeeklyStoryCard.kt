package com.example.healtapp.features.weekly.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.R
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.features.weekly.presentation.WeeklyStoryViewModel

/**
 * «Что изменилось за неделю»: лучший день, сдвиги по сравнению с прошлой неделей, объяснение самой
 * короткой ночи и одна проверенная закономерность с предложением. Каждая строка опирается на
 * конкретные дни — без нейросети и без выдуманных причин.
 */
@Composable
fun WeeklyStoryCard(modifier: Modifier = Modifier) {
    val viewModel: WeeklyStoryViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    AppCard(modifier = modifier.animateContentSize()) {
        Text(
            text = stringResource(R.string.story_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val story = state.story
        when {
            state.loading -> Text(
                text = stringResource(R.string.story_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            state.failed || story == null -> Text(
                text = stringResource(R.string.story_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            !story.enoughData -> Text(
                text = story.message ?: story.headline,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = story.headline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                story.lines.forEach { line ->
                    Text(
                        text = line.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                story.tryNext?.let { suggestion ->
                    Text(
                        text = stringResource(R.string.story_try_next),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = stringResource(R.string.story_basis),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
