package com.example.healtapp.features.social.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.healtapp.data.network.dto.social.FeedStoryDto
import com.example.healtapp.data.network.dto.social.UserCardDto

@Composable
fun CommunityStoryStrip(
    stories: List<FeedStoryDto>,
    currentUser: UserCardDto?,
    onAddStory: () -> Unit,
    onOpenStory: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val authorIndices = remember(stories) {
        buildMap {
            stories.forEachIndexed { index, story ->
                if (story.items.isNotEmpty()) {
                    val current = get(story.author.user_id)
                    if (current == null || (!stories[current].has_unseen && story.has_unseen)) {
                        put(story.author.user_id, index)
                    }
                }
            }
        }
    }
    val ownIndex = authorIndices.values.firstOrNull {
        stories[it].author.is_self || stories[it].author.user_id == currentUser?.user_id
    }
    val ownStory = ownIndex?.let(stories::get)
    val self = currentUser ?: ownStory?.author ?: stories.firstOrNull { it.author.is_self }?.author
    val people = remember(authorIndices, stories, currentUser?.user_id) {
        authorIndices.values.filter {
            val author = stories[it].author
            !author.is_self && author.user_id != currentUser?.user_id
        }
    }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "story_add") {
            val openOwn = ownIndex?.let { index -> { onOpenStory(index) } }
            StoryStripItem(
                user = self,
                label = "Вы",
                story = ownStory,
                onOpen = openOwn,
                onAdd = onAddStory,
            )
        }
        items(people, key = { index -> stories[index].author.user_id }) { index ->
            val story = stories[index]
            StoryStripItem(
                user = story.author,
                label = story.author.display_name.ifBlank {
                    story.author.nickname?.takeIf(String::isNotBlank) ?: "Пользователь"
                },
                story = story,
                onOpen = { onOpenStory(index) },
            )
        }
    }
}

@Composable
private fun StoryStripItem(
    user: UserCardDto?,
    label: String,
    story: FeedStoryDto?,
    onOpen: (() -> Unit)?,
    onAdd: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val storyStatus = story?.let { if (it.has_unseen) "Новая история" else "Просмотрено" }
    val ring = when (story?.has_unseen) {
        true -> Modifier.border(2.dp, scheme.primary, CircleShape)
        false -> Modifier.border(1.dp, scheme.outlineVariant, CircleShape)
        null -> Modifier
    }
    val action = onOpen ?: onAdd
    Column(
        modifier = Modifier.width(72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            val avatarAction = if (action == null) Modifier else Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = action)
                .semantics {
                    contentDescription = if (onOpen == null) "Добавить историю" else "История: $label"
                    if (storyStatus != null) stateDescription = storyStatus
                }
            Box(
                modifier = Modifier.size(64.dp).then(avatarAction).then(ring),
                contentAlignment = Alignment.Center,
            ) {
                if (user != null) {
                    Box(modifier = Modifier.clearAndSetSemantics {}) {
                        SocialUserAvatar(user = user, size = 56.dp, useGradientFallback = false)
                    }
                } else {
                    Box(
                        modifier = Modifier.size(56.dp).background(scheme.surfaceVariant, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = scheme.onSurfaceVariant)
                    }
                }
            }
            if (onAdd != null) {
                val badgeAction = if (onOpen == null) Modifier else Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onAdd)
                    .semantics { contentDescription = "Добавить историю" }
                Box(
                    modifier = Modifier.align(Alignment.BottomEnd).size(24.dp)
                        .background(scheme.primary, CircleShape)
                        .border(2.dp, scheme.surface, CircleShape)
                        .then(badgeAction),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = scheme.onPrimary,
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}
