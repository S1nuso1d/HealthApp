package com.example.healtapp.features.social.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.common.AppRefreshBus
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.healtapp.core.ui.components.PersonAvatar
import com.example.healtapp.data.network.dto.social.ClubResponseDto
import com.example.healtapp.data.network.dto.social.UserCardDto
import com.example.healtapp.di.ApiServerConfigEntryPoint
import com.example.healtapp.di.ImageLoaderEntryPoint
import com.example.healtapp.features.social.util.SocialMediaUrls
import com.example.healtapp.features.social.util.clubAvatarInitial
import dagger.hilt.android.EntryPointAccessors

@Composable
fun SocialUserAvatar(
    user: UserCardDto,
    modifier: Modifier = Modifier,
    size: Dp? = 44.dp,
    useGradientFallback: Boolean = true,
) {
    val context = LocalContext.current
    val imageLoader = remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ImageLoaderEntryPoint::class.java,
        ).imageLoader()
    }
    val baseUrl = remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ApiServerConfigEntryPoint::class.java,
        ).apiServerConfig().baseUrl()
    }
    val ownRevision = if (user.is_self) {
        val revision by AppRefreshBus.avatarRevision.collectAsStateWithLifecycle()
        revision
    } else null
    val avatarUrl = remember(user.user_id, user.has_avatar, baseUrl, ownRevision) {
        SocialMediaUrls.userAvatarUrl(baseUrl, user.user_id, user.has_avatar)?.let { url ->
            if (ownRevision != null) "$url?v=$ownRevision" else url
        }
    }
    val layoutModifier = modifier.then(
        if (size != null) Modifier.size(size) else Modifier,
    )
    val displayName = user.display_name.ifBlank { user.nickname ?: "?" }

    if (avatarUrl != null) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(avatarUrl)
                .crossfade(true)
                .build(),
            imageLoader = imageLoader,
            contentDescription = displayName,
            modifier = layoutModifier
                .clip(CircleShape)
                .border(
                    width = 1.dp,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                    shape = CircleShape,
                ),
            contentScale = ContentScale.Crop,
            loading = {
                PersonAvatar(
                    name = displayName,
                    modifier = Modifier.fillMaxSize(),
                    size = size ?: 44.dp,
                    useGradient = useGradientFallback,
                )
            },
            error = {
                PersonAvatar(
                    name = displayName,
                    modifier = Modifier.fillMaxSize(),
                    size = size ?: 44.dp,
                    useGradient = useGradientFallback,
                )
            },
        )
    } else {
        PersonAvatar(
            name = displayName,
            modifier = layoutModifier,
            size = size ?: 44.dp,
            useGradient = useGradientFallback,
        )
    }
}

@Composable
fun ClubAvatar(
    club: ClubResponseDto,
    modifier: Modifier = Modifier,
    size: Dp? = 52.dp,
) {
    val context = LocalContext.current
    val imageLoader = remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ImageLoaderEntryPoint::class.java,
        ).imageLoader()
    }
    val baseUrl = remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ApiServerConfigEntryPoint::class.java,
        ).apiServerConfig().baseUrl()
    }
    val avatarUrl = remember(club.id, club.avatar_url, baseUrl) {
        SocialMediaUrls.resolveMediaUrl(baseUrl, club.avatar_url)
    }
    val layoutModifier = modifier.then(
        if (size != null) Modifier.size(size) else Modifier,
    )

    if (avatarUrl != null) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(avatarUrl)
                .crossfade(true)
                .build(),
            imageLoader = imageLoader,
            contentDescription = club.name,
            modifier = layoutModifier
                .clip(CircleShape)
                .border(
                    width = 1.dp,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                    shape = CircleShape,
                ),
            contentScale = ContentScale.Crop,
            loading = {
                ClubAvatarLetter(club.name, Modifier.fillMaxSize(), size ?: 52.dp)
            },
            error = {
                ClubAvatarLetter(club.name, Modifier.fillMaxSize(), size ?: 52.dp)
            },
        )
    } else {
        ClubAvatarLetter(club.name, layoutModifier.size(size ?: 52.dp), size ?: 52.dp)
    }
}

@Composable
private fun ClubAvatarLetter(name: String, modifier: Modifier, nominalSize: Dp) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier.clip(CircleShape).background(scheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = clubAvatarInitial(name),
            color = scheme.onPrimaryContainer,
            style = if (nominalSize >= 48.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}
