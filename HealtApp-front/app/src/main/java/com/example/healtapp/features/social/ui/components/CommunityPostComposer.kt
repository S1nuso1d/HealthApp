package com.example.healtapp.features.social.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.healtapp.core.ui.components.AppMessageBanner
import com.example.healtapp.core.ui.components.AppMessageType
import com.example.healtapp.data.network.dto.social.FeedActivityDto
import com.example.healtapp.data.network.dto.social.UserCardDto
import com.example.healtapp.features.activity.presentation.activityTitleFromApi

@Composable
fun CommunityComposeSheet(
    text: String,
    mediaUri: Uri?,
    activities: List<FeedActivityDto>,
    selectedActivityId: Int?,
    onTextChange: (String) -> Unit,
    onMediaChange: (Uri?) -> Unit,
    onSelectActivity: (Int?) -> Unit,
    onPublish: () -> Unit,
    onDismiss: () -> Unit,
    isLoading: Boolean,
    currentUser: UserCardDto? = null,
    error: String? = null,
) {
    val openCamera = rememberSocialCameraLauncher(filePrefix = "feed_post", onCaptured = onMediaChange)
    val gallery = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onMediaChange(uri) },
    )
    val hasDraft = text.isNotBlank() || mediaUri != null || selectedActivityId != null
    val availableActivities = activities.filter { it.id != null }
    val author = currentUser?.display_name?.takeIf { it.isNotBlank() }
        ?: currentUser?.nickname?.takeIf { it.isNotBlank() } ?: "Вы"

    Dialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss, enabled = !isLoading) {
                        Icon(Icons.Filled.Close, contentDescription = "Закрыть")
                    }
                    Text(
                        "Новый пост",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(onClick = onPublish, enabled = hasDraft && !isLoading) {
                        Text(if (isLoading) "Публикация…" else "Опубликовать")
                    }
                }
                if (isLoading) LinearProgressIndicator(Modifier.fillMaxWidth()) else HorizontalDivider()
                Column(
                    Modifier.fillMaxWidth().weight(1f)
                        .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (currentUser != null) {
                            SocialUserAvatar(user = currentUser, size = 40.dp)
                        } else {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        Text(author, style = MaterialTheme.typography.titleMedium)
                    }
                    error?.takeIf(String::isNotBlank)?.let {
                        AppMessageBanner(text = it, type = AppMessageType.Error)
                    }
                    TextField(
                        value = text,
                        onValueChange = onTextChange,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoading,
                        minLines = 5,
                        maxLines = 9,
                        placeholder = { Text("Напишите что-нибудь…") },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                        ),
                    )
                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Добавить фото", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ComposerMediaTile(
                                label = "Камера", icon = Icons.Filled.PhotoCamera,
                                modifier = Modifier.weight(1f), enabled = !isLoading, onClick = openCamera,
                            )
                            ComposerMediaTile(
                                label = "Галерея", icon = Icons.Filled.PhotoLibrary,
                                modifier = Modifier.weight(1f), enabled = !isLoading,
                                onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            )
                        }
                        if (mediaUri != null) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                                AsyncImage(
                                    model = mediaUri,
                                    contentDescription = "Выбранное фото",
                                    modifier = Modifier.fillMaxWidth().height(160.dp).clip(MaterialTheme.shapes.large),
                                    contentScale = ContentScale.Crop,
                                )
                                IconButton(
                                    onClick = { onMediaChange(null) },
                                    enabled = !isLoading,
                                    modifier = Modifier.padding(4.dp)
                                        .background(MaterialTheme.colorScheme.surface, CircleShape),
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Удалить фото")
                                }
                            }
                        }
                    }
                    if (availableActivities.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Привязать тренировку", style = MaterialTheme.typography.titleMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(availableActivities.take(8), key = { requireNotNull(it.id) }) { activity ->
                                    val id = activity.id ?: return@items
                                    val title = activityTitleFromApi(activity.activity_type.orEmpty())
                                    val duration = activity.duration_minutes?.let { " · ${it} мин" }.orEmpty()
                                    FilterChip(
                                        selected = selectedActivityId == id,
                                        onClick = { onSelectActivity(if (selectedActivityId == id) null else id) },
                                        enabled = !isLoading,
                                        label = { Text(title + duration) },
                                    )
                                }
                            }
                        }
                    }
                    if (hasDraft) {
                        Text(
                            "Если закрыть окно, черновик останется в этой сессии.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerMediaTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier,
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp).padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
