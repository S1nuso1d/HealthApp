package com.example.healtapp.features.social.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.features.social.ClubSettingsPolicy

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClubControlsSection(
    visibility: String,
    onVisibilityChange: (String) -> Unit,
    commentsEnabled: Boolean,
    onCommentsEnabledChange: (Boolean) -> Unit,
    allowedReactions: List<String>,
    onToggleReaction: (String) -> Unit,
    postingPolicy: String = ClubSettingsPolicy.ALL_MEMBERS,
    onPostingPolicyChange: (String) -> Unit = {},
) {
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = "Доступ и обсуждения",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Эти настройки применяются ко всем участникам сообщества.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = "Видимость",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = visibility == ClubSettingsPolicy.PUBLIC,
                    onClick = { onVisibilityChange(ClubSettingsPolicy.PUBLIC) },
                    label = { Text("Открытое") },
                )
                FilterChip(
                    selected = visibility == ClubSettingsPolicy.PRIVATE,
                    onClick = { onVisibilityChange(ClubSettingsPolicy.PRIVATE) },
                    label = { Text("Закрытое") },
                )
            }
            Text(
                text = if (visibility == ClubSettingsPolicy.PRIVATE) {
                    "Публикации и участники скрыты от пользователей вне сообщества. Заявки на вступление — следующий этап."
                } else {
                    "Сообщество видно в поиске, а вступление обрабатывается текущей политикой сервера."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Комментарии к публикациям",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = if (commentsEnabled) "Участники могут обсуждать публикации" else "Комментарии отключены",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = commentsEnabled,
                    onCheckedChange = onCommentsEnabledChange,
                )
            }

            Text(
                text = "Разрешённые реакции",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ClubSettingsPolicy.availableReactions.forEach { reaction ->
                    val selected = reaction in allowedReactions
                    FilterChip(
                        selected = selected,
                        enabled = selected || allowedReactions.size < ClubSettingsPolicy.MAX_ALLOWED_REACTIONS,
                        onClick = { onToggleReaction(reaction) },
                        label = { Text(reaction) },
                    )
                }
            }
            Text(
                text = "Выбрано ${allowedReactions.size} из ${ClubSettingsPolicy.MAX_ALLOWED_REACTIONS}. Должна быть включена хотя бы одна реакция.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = "Публикации",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = postingPolicy == ClubSettingsPolicy.ALL_MEMBERS,
                    onClick = { onPostingPolicyChange(ClubSettingsPolicy.ALL_MEMBERS) },
                    label = { Text("Все участники") },
                )
                FilterChip(
                    selected = postingPolicy == ClubSettingsPolicy.ADMINS_MODERATORS,
                    onClick = { onPostingPolicyChange(ClubSettingsPolicy.ADMINS_MODERATORS) },
                    label = { Text("Модерация") },
                )
            }
        }
    }
}
