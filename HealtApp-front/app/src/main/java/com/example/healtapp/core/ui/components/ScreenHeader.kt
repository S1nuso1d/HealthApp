package com.example.healtapp.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import com.example.healtapp.core.ui.animation.AppAppearOnce
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.core.ui.theme.contentSecondaryColor
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.theme.iconBadgeGradient
import com.example.healtapp.core.ui.theme.iconTintColor
import com.example.healtapp.core.ui.theme.isAppDarkTheme

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    onLeadingClick: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(Dimens.RadiusXl)
    val borderColor = MaterialTheme.colorScheme.outline.copy(
        alpha = if (isAppDarkTheme()) 0.2f else 0.05f,
    )
    AppAppearOnce {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(Dimens.BorderWidth, borderColor, shape)
                .padding(horizontal = Dimens.SpaceL, vertical = Dimens.SpaceM),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
        ) {
        if (onBackClick != null) {
            IconButton(onClick = onBackClick, modifier = Modifier.size(Dimens.MinTouchTarget)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                    tint = iconTintColor(),
                )
            }
        }
        when {
            leadingContent != null -> {
                Box(
                    modifier = Modifier
                        .then(
                            if (onLeadingClick != null) {
                                Modifier.clickable(onClick = onLeadingClick)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    leadingContent()
                }
            }
            icon != null -> {
                Box(
                    modifier = Modifier
                        .size(Dimens.IconBadge)
                        .clip(RoundedCornerShape(Dimens.RadiusM))
                        .background(Brush.linearGradient(iconBadgeGradient())),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.IconMedium),
                        tint = iconTintColor(),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val titleStyle = if (title.length > 22) {
                MaterialTheme.typography.titleLarge
            } else {
                MaterialTheme.typography.headlineSmall
            }
            Text(
                text = title,
                style = titleStyle,
                fontWeight = FontWeight.Bold,
                color = contentPrimaryColor(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentSecondaryColor(),
                    modifier = Modifier.padding(top = Dimens.SpaceXs),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        }
    }
}
