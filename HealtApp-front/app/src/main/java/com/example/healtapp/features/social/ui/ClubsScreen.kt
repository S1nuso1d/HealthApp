package com.example.healtapp.features.social.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.navigation.NavRoutes
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.data.network.dto.social.ClubResponseDto
import com.example.healtapp.features.social.presentation.ClubsViewModel
import com.example.healtapp.features.social.ui.components.ClubAvatar
import com.example.healtapp.features.social.ui.components.CreateClubSheet

@Composable
fun ClubsScreen(
    onBack: () -> Unit,
    onOpenClub: (Int) -> Unit,
    viewModel: ClubsViewModel = hiltViewModel(),
    onSelectSocialTab: ((String) -> Unit)? = null,
    whiteBottomBar: Boolean = false,
) {
    val uiState by viewModel.clubsState.collectAsStateWithLifecycle()
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val query = searchQuery.trim()
    val (myChannels, availableChannels) = remember(uiState.clubs, query) {
        uiState.clubs.filter { club ->
            query.isEmpty() || club.name.contains(query, ignoreCase = true) ||
                club.description.orEmpty().contains(query, ignoreCase = true)
        }.partition(ClubResponseDto::is_member)
    }

    SocialBottomNavigationLayout(NavRoutes.Clubs.route, onSelectSocialTab, whiteBottomBar) {
        AppScreen(scrollable = false, contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS)) {
            SocialSectionHeader(
                title = "Каналы",
                onBack = onBack,
                actionIcon = Icons.Outlined.AddCircleOutline,
                actionDescription = "Создать канал",
                onAction = { viewModel.clearClubCreateError(); showCreateDialog = true },
            )
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val columns = (maxWidth / 76.dp).toInt().coerceIn(1, 4)
                val memberRows = remember(myChannels, columns) { myChannels.chunked(columns) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
                    contentPadding = PaddingValues(bottom = Dimens.SpaceM + LocalSocialBottomBarPadding.current),
                ) {
                    item("search") {
                        AppTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = "Поиск каналов",
                            leadingIcon = Icons.Filled.Search,
                            imeAction = ImeAction.Search,
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Очистить поиск")
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                    uiState.message?.let { message ->
                        item("message") { FeatureInlineNotice(text = message) }
                    }
                    uiState.error?.let { error ->
                        item("error") {
                            Column {
                                FeatureInlineNotice(text = error, isError = true)
                                TextButton(onClick = viewModel::refreshClubs) { Text("Повторить") }
                            }
                        }
                    }
                    when {
                        uiState.isLoading && uiState.clubs.isEmpty() -> item("loading") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) { CircularProgressIndicator() }
                        }
                        uiState.error != null && uiState.clubs.isEmpty() -> Unit
                        query.isNotEmpty() && myChannels.isEmpty() && availableChannels.isEmpty() -> item("no_results") {
                            ChannelDirectoryHint("Ничего не найдено. Попробуйте изменить запрос.")
                        }
                        else -> {
                            if (query.isEmpty() || myChannels.isNotEmpty()) {
                                item("my_header") { ChannelDirectoryHeading("Мои каналы") }
                                if (myChannels.isEmpty()) {
                                    item("my_empty") { ChannelDirectoryHint("Вы пока не вступили ни в один канал.") }
                                }
                                items(memberRows, key = { "members_${it.first().id}" }) { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
                                    ) {
                                        row.forEach { club ->
                                            ChannelGridCell(
                                                club = club,
                                                onOpen = { onOpenClub(club.id) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                            if (query.isEmpty() || availableChannels.isNotEmpty()) {
                                item("available_header") { ChannelDirectoryHeading("Для вас") }
                                if (availableChannels.isEmpty()) {
                                    item("available_empty") { ChannelDirectoryHint("Других доступных каналов пока нет.") }
                                }
                                items(availableChannels, key = { "available_${it.id}" }) { club ->
                                    AvailableChannelRow(
                                        club = club,
                                        onOpen = { onOpenClub(club.id) },
                                        onJoin = { viewModel.joinClub(club.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    CreateClubSheet(
        visible = showCreateDialog,
        onDismiss = { showCreateDialog = false },
        onConfirm = { name, description, rules, avatarUri ->
            viewModel.createClub(name, description, rules, avatarUri) { showCreateDialog = false }
        },
        isCreating = uiState.isCreatingClub,
        error = uiState.createError,
    )
}

@Composable
private fun ChannelDirectoryHeading(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(top = Dimens.SpaceS),
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
private fun ChannelDirectoryHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ChannelGridCell(club: ClubResponseDto, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClickLabel = "Открыть канал", onClick = onOpen)
            .padding(vertical = Dimens.SpaceS),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ClubAvatar(club = club, size = 56.dp)
        Text(
            text = club.name,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AvailableChannelRow(club: ClubResponseDto, onOpen: () -> Unit, onJoin: () -> Unit) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Открыть канал", onClick = onOpen)
                    .padding(vertical = Dimens.SpaceS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
            ) {
                ClubAvatar(club = club, size = 44.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(club.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    club.description?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        "Участники: ${club.members_count}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextButton(onClick = onJoin, modifier = Modifier.heightIn(min = 48.dp)) { Text("Вступить") }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
