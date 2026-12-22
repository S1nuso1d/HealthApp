package com.example.healtapp.features.social.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.navigation.NavRoutes
import com.example.healtapp.core.ui.animation.appListItemModifier
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.components.PullToRefreshContainer
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen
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
import com.example.healtapp.features.social.ui.components.CommunityStoryStrip

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CommunityFeedScreen(
    onBack: () -> Unit = {},
    onOpenFriend: (Int) -> Unit = {},
    onOpenClub: (Int) -> Unit = {},
    onSelectSocialTab: ((String) -> Unit)? = null,
    whiteBottomBar: Boolean = false,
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
    val context = LocalContext.current
    var pendingStoryUri by rememberSaveable { mutableStateOf<String?>(null) }
    val pickStoryMedia = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingStoryUri = uri.toString()
    }

    SocialBottomNavigationLayout(NavRoutes.Timeline.route, onSelectSocialTab, whiteBottomBar) {
        AppScreen(
            scrollable = false,
            contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
        ) {
            SocialSectionHeader(
                title = "Лента",
                onBack = onBack,
                actionIcon = Icons.Outlined.AddCircleOutline,
                actionDescription = "Создать публикацию",
                onAction = openComposer,
            )

            PullToRefreshContainer(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
                    contentPadding = PaddingValues(bottom = Dimens.SpaceL + LocalSocialBottomBarPadding.current),
                ) {
                    item(key = "stories") {
                        CommunityStoryStrip(
                            stories = uiState.stories,
                            currentUser = currentUser,
                            onAddStory = {
                                pickStoryMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onOpenStory = viewModel::openStoryViewer,
                        )
                    }

                    if (feedState == CommunityFeedState.Loading) {
                        item(key = "loading") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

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
                                        reactionPending = item.post.id in uiState.pendingReactionPostIds,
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

    pendingStoryUri?.let { selected ->
        AlertDialog(
            onDismissRequest = { pendingStoryUri = null },
            title = { Text("Новая история") },
            text = {
                AsyncImage(
                    model = Uri.parse(selected),
                    contentDescription = "Фото для истории",
                    modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                    contentScale = ContentScale.Fit,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingStoryUri = null
                    viewModel.publishStory(context, Uri.parse(selected))
                }) { Text("Опубликовать") }
            },
            dismissButton = {
                TextButton(onClick = { pendingStoryUri = null }) { Text("Отмена") }
            },
        )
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
                commentsEnabled = uiState.feed.firstOrNull { it.id == postId }?.commentsEnabled() ?: false,
            )
        }
    }

    if (uiState.showComposeSheet) {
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
            error = uiState.error,
            interactionSettings = uiState.postInteractions,
            interactionSettingsSupported = uiState.feedInteractionSettingsSupported,
            onCommentsEnabledChange = viewModel::updatePostCommentsEnabled,
            onReactionsEnabledChange = viewModel::updatePostReactionsEnabled,
            onReactionChoice = viewModel::togglePostReactionChoice,
            onResetInteractionSettings = viewModel::resetPostInteractionSettings,
        )
    }

    if (uiState.storyViewerIndex != null) {
        BackHandler(onBack = viewModel::closeStoryViewer)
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
