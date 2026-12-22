package com.example.healtapp.features.social.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.animation.appListItemModifier
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.components.PullToRefreshContainer
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.components.RoundedSectionTabs
import com.example.healtapp.core.ui.components.RoundedTabItem
import com.example.healtapp.core.ui.components.ScreenHeader
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.features.social.presentation.CommunityTimelineItem
import com.example.healtapp.features.social.presentation.SocialViewModel
import com.example.healtapp.features.social.presentation.buildCommunityTimeline
import com.example.healtapp.features.social.ui.components.CommunityChallengeBanner
import com.example.healtapp.features.social.ui.components.CommunityClubPostCard
import com.example.healtapp.features.social.ui.components.CommunityCommentsSheet
import com.example.healtapp.features.social.ui.components.CommunityComposeSheet
import com.example.healtapp.features.social.ui.components.CommunityFeedPostCard
import com.example.healtapp.features.social.ui.components.CommunityPostDeleteOverlay
import com.example.healtapp.features.social.ui.components.CommunityStoryComposeSheet
import com.example.healtapp.features.social.ui.components.CommunityStoriesRail

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CommunityFeedScreen(
    onBack: () -> Unit = {},
    onOpenFriend: (Int) -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onOpenClub: (Int) -> Unit = {},
    onOpenClubs: () -> Unit = {},
) {
    val viewModel: SocialViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val timeline = remember(uiState.feed, uiState.clubFeedEntries) {
        buildCommunityTimeline(uiState.feed, uiState.clubFeedEntries)
    }

    val currentUser = remember(uiState.stories, uiState.feed) {
        uiState.stories.firstOrNull { it.author.is_self }?.author
            ?: uiState.feed.firstOrNull { it.author.is_self }?.author
    }

    val feedState = communityFeedState(uiState.isLoading, timeline.isNotEmpty(), uiState.error != null)
    val openComposer = { viewModel.setShowComposeSheet(true) }

    AppScreen(
        scrollable = false,
        contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                ScreenHeader(title = "Сообщество", onBackClick = onBack)
            }
            if (feedState != CommunityFeedState.Empty) {
                FilledTonalIconButton(onClick = openComposer) {
                    Icon(Icons.Filled.Add, contentDescription = "Создать публикацию")
                }
            }
        }

        RoundedSectionTabs(
            tabs = listOf(
                RoundedTabItem(0, "Лента"),
                RoundedTabItem(1, "Друзья"),
                RoundedTabItem(2, "Клубы"),
            ),
            selected = 0,
            onSelect = { index ->
                when (index) {
                    1 -> onOpenFriends()
                    2 -> onOpenClubs()
                    else -> Unit
                }
            },
        )

        if (feedState == CommunityFeedState.Loading && uiState.stories.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            PullToRefreshContainer(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
                    contentPadding = PaddingValues(bottom = Dimens.SpaceL),
                ) {
                    uiState.message?.let { msg ->
                        item(key = "message") {
                            FeatureInlineNotice(text = msg)
                        }
                    }

                    uiState.challenges.firstOrNull()?.let { challenge ->
                        item(key = "challenge_${challenge.id}") {
                            CommunityChallengeBanner(
                                challenge = challenge,
                                leaderboard = uiState.challengeLeaderboards[challenge.id].orEmpty(),
                                onJoin = { viewModel.joinChallenge(challenge.id) },
                                onLeave = { viewModel.leaveChallenge(challenge.id) },
                                onOpenFriend = onOpenFriend,
                            )
                        }
                    }

                    if (feedState == CommunityFeedState.Empty) {
                        item(key = "empty_feed") {
                            CommunityEmptyFeedCard(onCreate = openComposer)
                        }
                    }

                    item(key = "stories") {
                        CommunityStoriesRail(
                            stories = uiState.stories,
                            currentUser = currentUser,
                            onAddStory = { viewModel.setShowStoryComposeSheet(true) },
                            onOpenStory = viewModel::openStoryViewer,
                        )
                    }

                    if (feedState == CommunityFeedState.Content) {
                        items(
                            items = timeline,
                            key = { item ->
                                when (item) {
                                    is CommunityTimelineItem.UserPost -> "user_${item.post.id}"
                                    is CommunityTimelineItem.ClubPost -> "club_${item.club.id}_${item.post.id}"
                                }
                            },
                        ) { item ->
                            when (item) {
                                is CommunityTimelineItem.UserPost -> {
                                    CommunityFeedPostCard(
                                        post = item.post,
                                        onAuthorClick = { onOpenFriend(item.post.author.user_id) },
                                        onReaction = { emoji -> viewModel.toggleReaction(item.post.id, emoji) },
                                        onCommentClick = { viewModel.openComments(item.post.id) },
                                        onLongPress = if (item.post.author.is_self) {
                                            { viewModel.openDeleteOverlay(item.post) }
                                        } else {
                                            null
                                        },
                                        modifier = appListItemModifier(),
                                    )
                                }
                                is CommunityTimelineItem.ClubPost -> {
                                    CommunityClubPostCard(
                                        club = item.club,
                                        post = item.post,
                                        onOpenClub = { onOpenClub(item.club.id) },
                                        onOpenAuthor = { onOpenFriend(item.post.user.user_id) },
                                        modifier = appListItemModifier(),
                                    )
                                }
                            }
                        }
                    }

                    uiState.error?.let { err ->
                        item(key = "error") {
                            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                                FeatureInlineNotice(text = err, isError = true)
                                if (feedState == CommunityFeedState.Error) {
                                    AppButton(text = "Обновить ленту", onClick = viewModel::refresh, isSecondary = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.selectedPostForComments != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val postId = uiState.selectedPostForComments!!
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeComments() },
            sheetState = sheetState,
        ) {
            CommunityCommentsSheet(
                comments = uiState.postComments[postId].orEmpty(),
                onSendComment = { text -> viewModel.postComment(postId, text) },
            )
        }
    }

    if (uiState.showComposeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val context = LocalContext.current
        ModalBottomSheet(
            onDismissRequest = { viewModel.setShowComposeSheet(false) },
            sheetState = sheetState,
        ) {
            CommunityComposeSheet(
                text = uiState.newPostText,
                mediaUri = uiState.selectedMediaUri,
                activities = uiState.linkableActivities,
                selectedActivityId = uiState.selectedActivityId,
                onTextChange = viewModel::updateNewPostText,
                onMediaChange = viewModel::updateSelectedMediaUri,
                onSelectActivity = viewModel::selectActivityForPost,
                onPublish = { viewModel.publishPost(context) },
                onDismiss = { viewModel.setShowComposeSheet(false) },
                isLoading = uiState.isLoading,
                currentUser = currentUser,
            )
        }
    }

    if (uiState.showStoryComposeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val context = LocalContext.current
        ModalBottomSheet(
            onDismissRequest = { viewModel.setShowStoryComposeSheet(false) },
            sheetState = sheetState,
        ) {
            CommunityStoryComposeSheet(
                onPublish = { uri -> viewModel.publishStory(context, uri) },
                onDismiss = { viewModel.setShowStoryComposeSheet(false) },
                isLoading = uiState.isLoading,
            )
        }
    }

    if (uiState.storyViewerIndex != null) {
        StoryViewerScreen(
            stories = uiState.stories,
            initialIndex = uiState.storyViewerIndex!!,
            onClose = { viewModel.closeStoryViewer() },
            onStoryViewed = viewModel::markStoryViewed,
        )
    }

    uiState.selectedPostForDelete?.let { post ->
        CommunityPostDeleteOverlay(
            post = post,
            isDeleting = uiState.isLoading,
            onDelete = { viewModel.deletePost(post.id) },
            onDismiss = viewModel::closeDeleteOverlay,
        )
    }
}

@Composable
private fun CommunityEmptyFeedCard(onCreate: () -> Unit) {
    AppCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
        ) {
            Icon(
                imageVector = Icons.Filled.Groups,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Пока нет публикаций",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Добавьте первую запись или найдите друзей, чтобы увидеть их публикации.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            AppButton(text = "Создать публикацию", onClick = onCreate)
        }
    }
}
