package com.example.healtapp.features.social.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.navigation.NavRoutes
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.components.EmptyStateCard
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.theme.brandingGradient
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.core.ui.theme.contentSecondaryColor
import com.example.healtapp.core.ui.theme.heroContentColor
import com.example.healtapp.data.network.dto.social.FriendAchievementDto
import com.example.healtapp.data.network.dto.social.FriendActivityDto
import com.example.healtapp.data.network.dto.social.FeedPostDto
import com.example.healtapp.data.network.dto.social.UserCardDto
import com.example.healtapp.features.activity.presentation.activityTitleFromApi
import com.example.healtapp.features.profile.ProfileRus
import com.example.healtapp.features.social.presentation.FriendProfileUiState
import com.example.healtapp.features.social.presentation.FriendProfileViewModel
import com.example.healtapp.features.social.presentation.profileRelationshipLabel
import com.example.healtapp.features.social.presentation.SocialViewModel
import com.example.healtapp.features.social.ui.components.CommunityComposeSheet
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.features.social.ui.components.CommunityFeedPostCard
import com.example.healtapp.features.social.ui.components.SocialUserAvatar

private const val TAB_FEED = 0
private const val TAB_ACTIVITIES = 1
private const val TAB_ACHIEVEMENTS = 2

@Composable
fun OwnSocialProfileScreen(
    onBack: () -> Unit = {},
    onSelectSocialTab: ((String) -> Unit)? = null,
    whiteBottomBar: Boolean = false,
    onEditProfile: () -> Unit = {},
) {
    FriendProfileScreen(
        onBack = onBack,
        onSelectSocialTab = onSelectSocialTab,
        whiteBottomBar = whiteBottomBar,
        ownProfile = true,
        onEditProfile = onEditProfile,
    )
}

@Composable
fun FriendProfileScreen(
    onBack: () -> Unit = {},
    onSelectSocialTab: ((String) -> Unit)? = null,
    whiteBottomBar: Boolean = false,
    ownProfile: Boolean = false,
    onEditProfile: () -> Unit = {},
) {
    val viewModel: FriendProfileViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(TAB_FEED) }
    var menuOpen by remember { mutableStateOf(false) }
    var composerOpen by rememberSaveable { mutableStateOf(false) }
    val user = uiState.user

    SocialBottomNavigationLayout(
        if (ownProfile) NavRoutes.OwnSocialProfile.route else NavRoutes.Friends.route,
        onSelectSocialTab,
        whiteBottomBar,
        navigateSelected = !ownProfile,
    ) {
        AppScreen(
            contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
            extraBottomPadding = LocalSocialBottomBarPadding.current,
            scrollStateKey = "${if (ownProfile) "own" else "friend"}_profile_${user?.user_id ?: 0}_$tab",
        ) {
            if (ownProfile) {
                SocialSectionHeader(
                    title = "Мой профиль",
                    onBack = onBack,
                    actionIcon = Icons.Filled.Edit,
                    actionDescription = "Редактировать профиль",
                    actionEnabled = user?.is_self == true,
                    onAction = onEditProfile,
                )
            } else if (user != null && !user.is_self) {
                Box(Modifier.fillMaxWidth()) {
                    SocialSectionHeader(
                        title = "Профиль",
                        onBack = onBack,
                        actionIcon = Icons.Filled.MoreVert,
                        actionDescription = "Действия с пользователем",
                        onAction = { menuOpen = true },
                    )
                    Box(Modifier.align(Alignment.BottomEnd)) {
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (uiState.isBlocked) {
                                DropdownMenuItem(
                                    text = { Text("Разблокировать") },
                                    onClick = { menuOpen = false; viewModel.unblockUser() },
                                )
                            } else {
                                if (!uiState.isFriend) {
                                    DropdownMenuItem(
                                        text = { Text("Добавить в друзья") },
                                        onClick = { menuOpen = false; viewModel.requestFriend() },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Заблокировать", color = MaterialTheme.colorScheme.error) },
                                    onClick = { menuOpen = false; viewModel.blockUser() },
                                )
                            }
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(Dimens.MinTouchTarget)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                    Text(if (ownProfile) "Мой профиль" else "Профиль", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }

            uiState.error?.let {
                FeatureInlineNotice(text = it, isError = true)
                if (ownProfile && user == null) {
                    AppButton(text = "Повторить", onClick = viewModel::load, isSecondary = true)
                }
            }
            uiState.actionMessage?.let { FeatureInlineNotice(text = it) }

            if (uiState.isLoading && user == null) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else if (user != null) {
                FriendProfileIdentity(user = user, isFriend = !ownProfile && uiState.isFriend, isBlocked = uiState.isBlocked)
                if (uiState.isBlocked) {
                    FeatureInlineNotice(text = "Вы заблокировали этого пользователя. Его публикации скрыты.")
                } else {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    FriendProfileTabs(selected = tab, onSelect = { tab = it }, ownProfile = ownProfile)
                    when (tab) {
                        TAB_FEED -> FriendProfileFeedTab(
                            uiState,
                            onCreate = if (ownProfile && user.is_self) ({ composerOpen = true }) else null,
                        )
                        TAB_ACTIVITIES -> FriendProfileActivitiesTab(uiState.activities)
                        TAB_ACHIEVEMENTS -> FriendProfileAchievementsTab(uiState.achievements)
                    }
                }
            }
        }
    }
    if (ownProfile && user != null && user.is_self && composerOpen) {
        OwnProfilePostComposer(
            currentUser = user,
            onClose = {
                composerOpen = false
                viewModel.load()
            },
        )
    }
}

@Composable
private fun OwnProfilePostComposer(currentUser: UserCardDto, onClose: () -> Unit) {
    val composer: SocialViewModel = hiltViewModel()
    val state by composer.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var wasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(composer) { composer.setShowComposeSheet(true) }
    LaunchedEffect(state.showComposeSheet) {
        if (state.showComposeSheet) wasVisible = true
        else if (wasVisible) onClose()
    }
    if (!state.showComposeSheet) return
    CommunityComposeSheet(
        text = state.newPostText,
        mediaUri = state.selectedMediaUri,
        activities = state.linkableActivities,
        selectedActivityId = state.selectedActivityId,
        onTextChange = composer::updateNewPostText,
        onMediaChange = composer::updateSelectedMediaUri,
        onSelectActivity = composer::selectActivityForPost,
        onPublish = { composer.publishPost(context) },
        onDismiss = { composer.setShowComposeSheet(false) },
        isLoading = state.isLoading,
        currentUser = currentUser,
        error = state.error,
        interactionSettings = state.postInteractions,
        interactionSettingsSupported = state.feedInteractionSettingsSupported,
        onCommentsEnabledChange = composer::updatePostCommentsEnabled,
        onReactionsEnabledChange = composer::updatePostReactionsEnabled,
        onReactionChoice = composer::togglePostReactionChoice,
        onResetInteractionSettings = composer::resetPostInteractionSettings,
    )
}

@Composable
private fun FriendProfileTabs(selected: Int, onSelect: (Int) -> Unit, ownProfile: Boolean) {
    val tabs = listOf(
        Triple(TAB_FEED, if (ownProfile) "Публикации" else "Лента", Icons.Filled.Chat),
        Triple(TAB_ACTIVITIES, "Тренировки", Icons.AutoMirrored.Filled.DirectionsWalk),
        Triple(TAB_ACHIEVEMENTS, "Достижения", Icons.Filled.WorkspacePremium),
    )
    val colors = MaterialTheme.colorScheme
    val railShape = RoundedCornerShape(18.dp)
    val segmentShape = RoundedCornerShape(14.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val showLabels = maxWidth.value / LocalDensity.current.fontScale >= 264f
        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(railShape)
                .background(colors.surfaceVariant)
                .selectableGroup()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { (id, title, icon) ->
                val active = selected == id
                val tint = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
                Box(
                    modifier = Modifier.weight(1f)
                        .heightIn(min = Dimens.MinTouchTarget)
                        .clip(segmentShape)
                        .then(if (active) Modifier.background(colors.primaryContainer) else Modifier)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(id) })
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (showLabels) {
                        Text(
                            title,
                            color = tint,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendProfileFeedTab(uiState: FriendProfileUiState, onCreate: (() -> Unit)?) {
    if (onCreate != null) {
        AppButton(text = "+ Создать", onClick = onCreate)
    }
    if (uiState.posts.isEmpty()) {
        EmptyStateCard(
            title = "Пока пусто",
            text = if (onCreate != null) "Создайте первую публикацию для сообщества." else "Здесь появятся посты пользователя из сообщества.",
            icon = Icons.Filled.Chat,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            uiState.posts.forEach { post ->
                FriendProfilePostCard(post = post)
            }
        }
    }
}

@Composable
private fun FriendProfilePostCard(post: FeedPostDto) {
    CommunityFeedPostCard(
        post = post,
        onAuthorClick = {},
        onReaction = {},
        onCommentClick = {},
        interactionsEnabled = false,
    )
}

@Composable
private fun FriendProfileActivitiesTab(activities: List<FriendActivityDto>) {
    if (activities.isEmpty()) {
        EmptyStateCard(
            title = "Нет записей",
            text = "Тренировки скрыты настройками приватности или пока не добавлены.",
            icon = Icons.AutoMirrored.Filled.DirectionsWalk,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            activities.forEach { activity ->
                AppCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(brandingGradient())),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.DirectionsWalk,
                                contentDescription = null,
                                tint = heroContentColor(),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                activityTitleFromApi(activity.activity_type.orEmpty()),
                                fontWeight = FontWeight.SemiBold,
                            )
                            val parts = buildList {
                                activity.duration_minutes?.let { add("$it мин") }
                                activity.steps?.takeIf { it > 0 }?.let { steps ->
                                    add("%,d шагов".format(steps).replace(',', ' '))
                                }
                                activity.calories_burned?.takeIf { it > 0 }?.let { cal ->
                                    add("${cal.toInt()} ккал")
                                }
                            }
                            if (parts.isNotEmpty()) {
                                Text(
                                    parts.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendProfileAchievementsTab(achievements: List<FriendAchievementDto>) {
    if (achievements.isEmpty()) {
        EmptyStateCard(
            title = "Пока пусто",
            text = "Достижения скрыты настройками приватности или пока не получены.",
            icon = Icons.Filled.WorkspacePremium,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            achievements.forEach { achievement ->
                AppCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(achievement.title, fontWeight = FontWeight.SemiBold)
                            Text(
                                "+${achievement.points} очков",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendProfileIdentity(user: UserCardDto, isFriend: Boolean, isBlocked: Boolean) {
    val displayName = user.display_name.trim()
    val fullName = listOfNotNull(user.first_name, user.last_name).joinToString(" ").trim()
    val nickname = user.nickname?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }?.let { "@$it" }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SocialUserAvatar(user = user, size = 58.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                displayName.ifBlank { fullName.ifBlank { nickname ?: "Пользователь" } },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = contentPrimaryColor(),
            )
            val detail = listOfNotNull(
                nickname?.takeUnless { displayName == it },
                fullName.takeIf { displayName.isNotBlank() && it.isNotBlank() && it != displayName },
            ).joinToString(" · ")
            if (detail.isNotEmpty()) {
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = contentSecondaryColor())
            }
            val status = profileRelationshipLabel(user.is_self, isFriend, isBlocked)
            val metadata = listOfNotNull(
                status,
                user.age?.takeIf { it > 0 }?.let(::formatAgeLabel),
                user.goal?.takeIf { it.isNotBlank() }?.let(ProfileRus::goalLabel),
            ).joinToString(" · ")
            if (metadata.isNotEmpty()) {
                Text(metadata, style = MaterialTheme.typography.bodySmall, color = contentSecondaryColor())
            }
        }
    }
}

private fun formatAgeLabel(age: Int): String {
    val mod100 = age % 100
    val mod10 = age % 10
    val suffix = when {
        mod100 in 11..14 -> "лет"
        mod10 == 1 -> "год"
        mod10 in 2..4 -> "года"
        else -> "лет"
    }
    return "$age $suffix"
}
