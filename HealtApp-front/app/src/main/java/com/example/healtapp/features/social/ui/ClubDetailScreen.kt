package com.example.healtapp.features.social.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.navigation.NavRoutes
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.components.EmptyStateCard
import com.example.healtapp.core.ui.components.ErrorStateView
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.components.GradientFormPanel
import com.example.healtapp.core.ui.components.GradientOutlinedField
import com.example.healtapp.core.ui.components.SectionHeader
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.data.network.dto.social.ClubMemberResponseDto
import com.example.healtapp.data.network.dto.social.ClubPostResponseDto
import com.example.healtapp.data.network.dto.social.ClubResponseDto
import com.example.healtapp.features.social.presentation.ClubsViewModel
import com.example.healtapp.features.social.ui.components.ClubAvatar
import com.example.healtapp.features.social.ui.components.ClubImagePickerSection
import com.example.healtapp.features.social.ui.components.ClubPostComposerSheet
import com.example.healtapp.features.social.ui.components.SocialUserAvatar
import com.example.healtapp.features.social.util.SocialMediaUrls
import com.example.healtapp.di.ApiServerConfigEntryPoint
import dagger.hilt.android.EntryPointAccessors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClubDetailScreen(
    clubId: Int,
    onBack: () -> Unit,
    onOpenMember: (Int) -> Unit = {},
    viewModel: ClubsViewModel = hiltViewModel(),
    onSelectSocialTab: ((String) -> Unit)? = null,
    whiteBottomBar: Boolean = false,
) {
    val uiState by viewModel.detailState.collectAsStateWithLifecycle()
    var tab by remember(clubId) { mutableIntStateOf(0) }
    var showComposer by remember(clubId) { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(clubId) { viewModel.loadClubDetail(clubId) }

    val club = uiState.club?.takeIf { it.id == clubId }
    val isMember = club?.is_member == true
    val isAdmin = isMember && uiState.myRole == "admin"
    val lastTab = if (isAdmin) 2 else if (isMember) 1 else 0
    val selectedTab = tab.takeIf { it in 0..lastTab } ?: 0

    SocialBottomNavigationLayout(
        currentRoute = NavRoutes.Clubs.route,
        onSelect = onSelectSocialTab,
        white = whiteBottomBar,
        navigateSelected = true,
    ) {
        AppScreen(
            scrollStateKey = "club_detail_${clubId}_$selectedTab",
            extraBottomPadding = LocalSocialBottomBarPadding.current,
        ) {
            ClubDetailHeader(
                onBack = onBack,
                onInvite = club?.takeIf { isMember }?.let { current ->
                    {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Присоединяйся к каналу «${current.name}» в HealthApp!")
                        }
                        context.startActivity(Intent.createChooser(intent, "Пригласить"))
                    }
                },
                onLeave = if (isMember) { { viewModel.leaveClub(clubId, onBack) } } else null,
            )
            if (club == null) {
                if (uiState.isLoading || uiState.club != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                } else {
                    ErrorStateView(
                        message = uiState.error ?: "Канал недоступен.",
                        onRetry = { viewModel.loadClubDetail(clubId) },
                    )
                }
                return@AppScreen
            }

            ClubDetailIdentity(club, isAdmin)
            uiState.error?.let { FeatureInlineNotice(text = it, isError = true) }
            uiState.message?.let { FeatureInlineNotice(text = it) }

            if (!isMember) {
                AppButton(
                    text = "Вступить в канал",
                    onClick = { viewModel.joinClub(clubId) },
                    enabled = !uiState.isLoading,
                )
            }

            if (isMember) {
                val tabs = if (isAdmin) listOf("Лента", "Участники", "Настройки") else listOf("Лента", "Участники")
                FlowRow(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabs.forEachIndexed { index, label ->
                        FilterChip(
                            selected = selectedTab == index,
                            onClick = { tab = index },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    if (isMember) {
                        AppButton(text = "+ Создать", onClick = { showComposer = true })
                    }
                    ClubFeedTab(
                        clubId = clubId,
                        posts = uiState.posts,
                        isMember = isMember,
                        onOpenMember = onOpenMember,
                        viewModel = viewModel,
                    )
                }
                1 -> ClubMembersTab(
                    members = uiState.members,
                    isAdmin = isAdmin,
                    clubId = clubId,
                    onOpenMember = onOpenMember,
                    viewModel = viewModel,
                )
                2 -> ClubSettingsTab(club = club, viewModel = viewModel)
            }
        }
    }

    ClubPostComposerSheet(
        visible = showComposer && isMember,
        onDismiss = { showComposer = false },
        onPublish = { type, body, pollOptions ->
            viewModel.createPost(clubId, type, body, pollOptions)
        },
    )
}

@Composable
private fun ClubDetailHeader(onBack: () -> Unit, onInvite: (() -> Unit)?, onLeave: (() -> Unit)?) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
        }
        Text(
            text = "Канал",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = contentPrimaryColor(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onInvite != null || onLeave != null) {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Действия с каналом")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    onInvite?.let { invite ->
                        DropdownMenuItem(
                            text = { Text("Пригласить") },
                            leadingIcon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                            onClick = { menuExpanded = false; invite() },
                        )
                    }
                    onLeave?.let { leave ->
                        DropdownMenuItem(
                            text = { Text("Выйти из канала") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null) },
                            onClick = { menuExpanded = false; leave() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClubDetailIdentity(club: ClubResponseDto, isAdmin: Boolean) {
    AppCard {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            ClubAvatar(club = club, size = 80.dp)
            Text(club.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            val membership = when {
                isAdmin -> "Администратор"
                club.is_member -> "Вы в канале"
                else -> null
            }
            Text(
                listOfNotNull(membership, "Участники: ${club.members_count}").joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            club.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            club.rules?.takeIf { it.isNotBlank() }?.let {
                Text("Правила канала", style = MaterialTheme.typography.titleSmall)
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
@Composable
private fun ClubFeedTab(
    clubId: Int,
    posts: List<ClubPostResponseDto>,
    isMember: Boolean,
    onOpenMember: (Int) -> Unit,
    viewModel: ClubsViewModel,
) {
    SectionHeader(title = "Публикации")

    if (posts.isEmpty()) {
        EmptyStateCard(
            title = "Пока пусто",
            text = "В этом канале пока нет публикаций.",
            icon = Icons.Filled.Chat,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            posts.forEach { post ->
                ClubPostCard(
                    clubId = clubId,
                    post = post,
                    isMember = isMember,
                    onOpenMember = onOpenMember,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@Composable
private fun ClubPostCard(
    clubId: Int,
    post: ClubPostResponseDto,
    isMember: Boolean,
    onOpenMember: (Int) -> Unit,
    viewModel: ClubsViewModel,
) {
    val typeLabel = when (post.post_type) {
        "achievement" -> "Достижение"
        "poll" -> "Опрос"
        else -> "Обсуждение"
    }
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clickable { onOpenMember(post.user.user_id) },
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SocialUserAvatar(user = post.user, size = 36.dp)
                    Text(post.user.display_name, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    typeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            post.body?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            if (post.post_type == "poll" && post.poll_options != null) {
                post.poll_options.forEach { option ->
                    val votes = post.poll_votes?.get(option) ?: 0
                    val selected = post.my_vote == option
                    AppCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isMember) {
                                    Modifier.clickable { viewModel.votePoll(clubId, post.id, option) }
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                option,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Text(
                                "$votes",
                                style = MaterialTheme.typography.labelLarge,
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
private fun ClubMembersTab(
    clubId: Int,
    members: List<ClubMemberResponseDto>,
    isAdmin: Boolean,
    onOpenMember: (Int) -> Unit,
    viewModel: ClubsViewModel,
) {
    SectionHeader(
        title = "Участники",
        subtitle = "Всего: ${members.size}",
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        members.forEach { member ->
            ClubMemberRow(
                member = member,
                isAdmin = isAdmin,
                clubId = clubId,
                onOpenMember = onOpenMember,
                viewModel = viewModel,
            )
        }
    }
}

@Composable
private fun ClubMemberRow(
    member: ClubMemberResponseDto,
    isAdmin: Boolean,
    clubId: Int,
    onOpenMember: (Int) -> Unit,
    viewModel: ClubsViewModel,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenMember(member.user.user_id) },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SocialUserAvatar(user = member.user, size = 48.dp)
                Column {
                    Text(member.user.display_name, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (member.role == "admin") "Администратор" else "Участник",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (isAdmin && !member.user.is_self) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "Действия с участником",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        if (member.role != "admin") {
                            DropdownMenuItem(
                                text = { Text("Назначить администратором") },
                                onClick = {
                                    menuExpanded = false
                                    viewModel.setMemberRole(clubId, member.user.user_id, "admin")
                                },
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Снять права администратора") },
                                onClick = {
                                    menuExpanded = false
                                    viewModel.setMemberRole(clubId, member.user.user_id, "member")
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Исключить из канала",
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                viewModel.removeMember(clubId, member.user.user_id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClubSettingsTab(
    club: ClubResponseDto,
    viewModel: ClubsViewModel,
) {
    val context = LocalContext.current
    val baseUrl = remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ApiServerConfigEntryPoint::class.java,
        ).apiServerConfig().baseUrl()
    }
    val resolvedAvatarUrl = remember(club.id, club.avatar_url, baseUrl) {
        SocialMediaUrls.resolveMediaUrl(baseUrl, club.avatar_url)
    }

    var name by remember(club.id) { mutableStateOf(club.name) }
    var description by remember(club.id) { mutableStateOf(club.description.orEmpty()) }
    var rules by remember(club.id) { mutableStateOf(club.rules.orEmpty()) }
    var avatarUri by remember(club.id) { mutableStateOf<Uri?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionHeader(
            title = "Настройки канала",
            subtitle = "Обложка, название и правила сообщества",
        )

        AppCard {
            ClubImagePickerSection(
                clubName = name,
                avatarUri = avatarUri,
                existingAvatarUrl = if (avatarUri == null) resolvedAvatarUrl else null,
                onAvatarChange = { avatarUri = it },
            )
        }

        AppCard {
            GradientFormPanel {
                Text(
                    text = "Основное",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                GradientOutlinedField(value = name, onValueChange = { name = it }, label = "Название")
                GradientOutlinedField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Описание",
                    singleLine = false,
                    maxLines = 4,
                )
                GradientOutlinedField(
                    value = rules,
                    onValueChange = { rules = it },
                    label = "Правила участия",
                    singleLine = false,
                    maxLines = 4,
                )
            }
        }

        AppButton(
            text = "Сохранить изменения",
            onClick = {
                viewModel.updateClub(
                    clubId = club.id,
                    name = name,
                    description = description,
                    rules = rules,
                    avatarUri = avatarUri,
                    keepAvatarUrl = club.avatar_url,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
