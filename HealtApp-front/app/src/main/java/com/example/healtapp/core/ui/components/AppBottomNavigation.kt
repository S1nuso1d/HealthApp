package com.example.healtapp.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.navigation.BottomNavItem
import com.example.healtapp.core.ui.animation.AppMotion
import com.example.healtapp.core.ui.haptics.rememberAppHaptics

/**
 * Плавающая нижняя панель-«таблетка»: тёмная на светлой теме и светлая на тёмной.
 * Подпись показывается только у выбранного пункта и плавно выезжает рядом с иконкой —
 * панель остаётся компактной, а текущий раздел всегда назван (доступность не страдает:
 * у каждой иконки есть contentDescription).
 */
@Composable
fun AppBottomNavigation(
    items: List<BottomNavItem>,
    currentRoute: String?,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    white: Boolean = false,
) {
    val shape = RoundedCornerShape(32.dp)
    val haptics = rememberAppHaptics()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .shadow(elevation = 6.dp, shape = shape, clip = false)
                .clip(shape)
                .background(if (white) Color.White else Color.Black)
                .selectableGroup()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                BottomNavItemCell(
                    item = item,
                    selected = item.route == currentRoute,
                    barContent = if (white) Color.Black else Color.White,
                    onClick = {
                        if (item.route != currentRoute) haptics.tick()
                        onItemClick(item)
                    },
                )
            }
        }
    }
}

@Composable
private fun RowScope.BottomNavItemCell(
    item: BottomNavItem,
    selected: Boolean,
    barContent: Color,
    onClick: () -> Unit,
) {
    // Выбранный пункт «забирает» больше места, но делит ширину панели пропорционально:
    // на узких экранах и при крупном шрифте подпись обрежется многоточием, а не вылезет.
    val cellWeight by animateFloatAsState(
        targetValue = if (selected) 2.6f else 1f,
        animationSpec = AppMotion.tweenMedium(),
        label = "nav_cell_weight",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = AppMotion.springGentle(),
        label = "nav_icon_scale",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (selected) 0.16f else 0f,
        animationSpec = AppMotion.tweenShort(),
        label = "nav_pill_alpha",
    )

    Row(
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .weight(cellWeight)
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(barContent.copy(alpha = pillAlpha))
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.title,
            modifier = Modifier
                .size(24.dp)
                .scale(iconScale),
            tint = barContent.copy(alpha = if (selected) 1f else 0.62f),
        )
        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally(animationSpec = AppMotion.tweenMedium()) + fadeIn(),
            exit = shrinkHorizontally(animationSpec = AppMotion.tweenShort()) + fadeOut(),
        ) {
            Text(
                text = item.title,
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = barContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
