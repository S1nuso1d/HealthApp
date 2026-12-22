package com.example.healtapp.features.social.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.healtapp.core.navigation.BottomNavItem
import com.example.healtapp.core.navigation.NavRoutes
import com.example.healtapp.core.ui.components.AppBottomNavigation

private val socialBottomNavItems = listOf(
    BottomNavItem(NavRoutes.Timeline.route, "Лента", Icons.Filled.DynamicFeed),
    BottomNavItem(NavRoutes.Friends.route, "Друзья", Icons.Filled.Group),
    BottomNavItem(NavRoutes.Clubs.route, "Каналы", Icons.Filled.Forum),
)

@Composable
internal fun SocialBottomNavigationLayout(
    currentRoute: String,
    onSelect: ((String) -> Unit)?,
    white: Boolean,
    content: @Composable () -> Unit,
) {
    if (onSelect == null) {
        content()
        return
    }
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .weight(1f)
                .consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
        ) {
            content()
        }
        AppBottomNavigation(
            items = socialBottomNavItems,
            currentRoute = currentRoute,
            onItemClick = { item -> if (item.route != currentRoute) onSelect(item.route) },
            white = white,
        )
    }
}
