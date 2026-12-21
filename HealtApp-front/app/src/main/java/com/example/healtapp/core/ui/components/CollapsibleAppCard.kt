package com.example.healtapp.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.animation.AppAnimations
import com.example.healtapp.core.ui.animation.AppMotion
import com.example.healtapp.core.ui.animation.appPressScale
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.core.ui.theme.contentSecondaryColor
import com.example.healtapp.core.ui.theme.iconTintColor

/** Сворачиваемый блок внутри белой [AppCard] — как «Сон сегодня». */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun CollapsibleAppCard(
    title: String,
    subtitle: String? = null,
    initiallyExpanded: Boolean = false,
    modifier: Modifier = Modifier,
    scrollOnExpand: Boolean = false,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val requester = remember { BringIntoViewRequester() }
    val floatingNavPadding = LocalFloatingNavPadding.current
    val navigationClearance = with(androidx.compose.ui.platform.LocalDensity.current) {
        (floatingNavPadding + 24.dp).toPx()
    }

    var cardHeight by remember { mutableStateOf(0) }

    LaunchedEffect(expanded, scrollOnExpand, navigationClearance) {
        if (expanded && scrollOnExpand) {
            androidx.compose.runtime.snapshotFlow { cardHeight }
                .collectLatest {
                    requester.bringIntoView(
                        androidx.compose.ui.geometry.Rect(
                            left = 0f,
                            top = 0f,
                            right = 1f,
                            bottom = cardHeight.toFloat() + navigationClearance
                        )
                    )
                }
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = AppMotion.springGentle(),
        label = "collapsibleChevron",
    )

    AppCard(modifier = if (scrollOnExpand) modifier.bringIntoViewRequester(requester).onSizeChanged { cardHeight = it.height } else modifier, animateEnter = false) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .appPressScale(interaction, pressedScale = 0.995f)
                    .clickable(interactionSource = interaction, indication = null) {
                        expanded = !expanded
                    }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = contentPrimaryColor(),
                    )
                    subtitle?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = contentSecondaryColor(),
                        )
                    }
                }
                Icon(
                    Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Свернуть" else "Развернуть",
                    tint = iconTintColor(),
                    modifier = Modifier.rotate(chevronRotation),
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = if (scrollOnExpand) {
    androidx.compose.animation.expandVertically(
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 550,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        )
    )
} else AppAnimations.expandFadeEnter(),
                exit = if (scrollOnExpand) {
    androidx.compose.animation.shrinkVertically(
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 400,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        )
    )
} else AppAnimations.shrinkFadeExit(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    content()
                }
            }
        }
    }
}
