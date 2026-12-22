package com.example.healtapp.features.social.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import com.example.healtapp.core.navigation.BottomNavItem
import com.example.healtapp.core.navigation.NavRoutes
import com.example.healtapp.core.ui.components.AppBottomNavigation

private val socialBottomNavItems = listOf(
    BottomNavItem(NavRoutes.Timeline.route, "Лента", Icons.Filled.DynamicFeed),
    BottomNavItem(NavRoutes.Friends.route, "Друзья", Icons.Filled.Group),
    BottomNavItem(NavRoutes.Clubs.route, "Каналы", Icons.Filled.Forum),
    BottomNavItem(NavRoutes.OwnSocialProfile.route, "Профиль", Icons.Filled.Person),
)

@Composable
internal fun SocialBottomNavigationLayout(
    currentRoute: String,
    onSelect: ((String) -> Unit)?,
    white: Boolean,
    navigateSelected: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (onSelect == null) {
        content()
        return
    }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // The full-size content and its gradient continue beneath the floating pill.
    // Match the bar's fixed 64dp height plus 12dp top/bottom padding and system inset.
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
        ) {
            CompositionLocalProvider(LocalSocialBottomBarPadding provides (88.dp + bottomInset)) {
                content()
            }
        }
        AppBottomNavigation(
            items = socialBottomNavItems,
            currentRoute = currentRoute,
            onItemClick = { item -> if (navigateSelected || item.route != currentRoute) onSelect(item.route) },
            white = white,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

internal val LocalSocialBottomBarPadding = compositionLocalOf { 0.dp }