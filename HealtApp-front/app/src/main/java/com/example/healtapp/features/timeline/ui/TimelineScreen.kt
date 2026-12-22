package com.example.healtapp.features.timeline.ui

import androidx.compose.runtime.Composable
import com.example.healtapp.features.social.ui.CommunityFeedScreen

/** Раньше «Лента здоровья» — теперь лента сообщества. */
@Composable
fun TimelineScreen(
    onBack: () -> Unit = {},
    onOpenFriend: (Int) -> Unit = {},
    onOpenClub: (Int) -> Unit = {},
    onSelectSocialTab: ((String) -> Unit)? = null,
    whiteBottomBar: Boolean = false,
) {
    CommunityFeedScreen(
        onBack = onBack,
        onOpenFriend = onOpenFriend,
        onOpenClub = onOpenClub,
        onSelectSocialTab = onSelectSocialTab,
        whiteBottomBar = whiteBottomBar,
    )
}
