package com.example.healtapp.features.social.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.healtapp.data.network.dto.social.FeedPostDto

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CommunityPostInteractions(
    post: FeedPostDto,
    reactionPending: Boolean,
    interactive: Boolean,
    onReaction: (String) -> Unit,
    onOpenComments: () -> Unit,
) {
    val counts = post.reactions.filter { it.count > 0 }
    val allowed = post.allowedReactions()
    val canReact = interactive && allowed.isNotEmpty()
    val commentsEnabled = post.commentsEnabled()
    val canOpenComments = interactive && (commentsEnabled || post.comments_count > 0)
    var showPicker by rememberSaveable(post.id) { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (counts.isNotEmpty() || canReact) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                counts.forEach { reaction ->
                    val label = "${reaction.emoji} ${reaction.count}"
                    val selected = reaction.emoji == post.my_reaction
                    if (canReact && reaction.emoji in allowed) {
                        FilterChip(
                            selected = selected,
                            onClick = { onReaction(reaction.emoji) },
                            enabled = !reactionPending,
                            label = { Text(label) },
                            shape = CircleShape,
                        )
                    } else {
                        Surface(
                            color = if (selected) scheme.secondaryContainer else scheme.surfaceVariant,
                            contentColor = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                            shape = CircleShape,
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                if (canReact) {
                    FilterChip(
                        selected = showPicker,
                        onClick = { showPicker = !showPicker },
                        enabled = !reactionPending,
                        label = {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = if (showPicker) "Скрыть реакции" else "Выбрать реакцию",
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        shape = CircleShape,
                    )
                }
            }
        }
        if (showPicker && canReact) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                allowed.forEach { emoji ->
                    FilterChip(
                        selected = post.my_reaction == emoji,
                        onClick = { showPicker = false; onReaction(emoji) },
                        enabled = !reactionPending,
                        label = { Text(emoji) },
                        shape = CircleShape,
                    )
                }
            }
        }
        if (canOpenComments || post.comments_count > 0) {
            val action = if (canOpenComments) Modifier.clickable(role = Role.Button, onClick = onOpenComments)
                else Modifier
            Row(
                modifier = Modifier.fillMaxWidth().then(action).heightIn(min = 48.dp).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(17.dp),
                    tint = scheme.onSurfaceVariant)
                Text(
                    text = if (post.comments_count > 0) "Комментарии · ${post.comments_count}" else "Комментировать",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
                if (!commentsEnabled) {
                    Text("Только чтение", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
                if (canOpenComments) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant)
                }
            }
        }
    }
}
