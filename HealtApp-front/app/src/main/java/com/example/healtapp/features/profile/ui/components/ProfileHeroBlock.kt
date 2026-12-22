package com.example.healtapp.features.profile.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.ImageLoader
import com.example.healtapp.core.ui.theme.LocalSeasonalAppearance
import com.example.healtapp.core.ui.seasonal.SeasonalHat

@Composable
fun ProfileHeroBlock(
    initial: String,
    displayName: String,
    avatarUrl: String?,
    imageLoader: ImageLoader,
    age: String,
    nickname: String = "",
    isUploadingAvatar: Boolean,
    enabled: Boolean,
    onAvatarClick: () -> Unit,
    avatarSize: androidx.compose.ui.unit.Dp = 72.dp,
    centered: Boolean = true,
    onEdit: () -> Unit = onAvatarClick,
) {
    val context = LocalContext.current
    val seasonal = LocalSeasonalAppearance.current
    val showHat = seasonal.enabled && seasonal.hat && !isUploadingAvatar
    val hatWidth = avatarSize * 0.74f
    val hatHeight = hatWidth * (19f / 29f)

    val avatar: @Composable () -> Unit = {
        Box(
            modifier = Modifier.size(
                width = avatarSize,
                height = avatarSize + (if (showHat) hatHeight * 0.72f else 0.dp),
            ),
        ) {
            Box(
            modifier = Modifier.align(Alignment.BottomCenter).size(avatarSize)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Изменить фото", onClick = onAvatarClick)
                .semantics { contentDescription = "Фото профиля" },
            contentAlignment = Alignment.Center,
        ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clearAndSetSemantics {},
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(avatarUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            imageLoader = imageLoader,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                if (isUploadingAvatar) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    }
                }
            }
            if (showHat) {
                SeasonalHat(
                    appearance = seasonal,
                    modifier = Modifier.align(Alignment.TopCenter).size(hatWidth, hatHeight),
                )
            }
        }
    }
    val details: @Composable () -> Unit = {
        Column(horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(displayName.ifBlank { "Ваш профиль" }, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold, textAlign = if (centered) TextAlign.Center else TextAlign.Start)
            if (nickname.isNotBlank() && nickname.trim().removePrefix("@") != displayName.trim().removePrefix("@")) {
                Text("@${nickname.trim().removePrefix("@")}", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (age.isNotBlank()) Text("$age лет", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (centered) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            avatar()
            details()
            IconButton(onClick = onEdit, enabled = enabled, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.Edit, contentDescription = "Редактировать профиль")
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            avatar()
            Box(Modifier.weight(1f)) { details() }
            IconButton(onClick = onEdit, enabled = enabled, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.Edit, contentDescription = "Редактировать профиль")
            }
        }
    }
}
