package com.example.healtapp.features.social.ui

internal enum class CommunityFeedState { Loading, Empty, Error, Content }

internal fun communityFeedState(loading: Boolean, hasPosts: Boolean, hasError: Boolean): CommunityFeedState = when {
    hasPosts -> CommunityFeedState.Content
    loading -> CommunityFeedState.Loading
    hasError -> CommunityFeedState.Error
    else -> CommunityFeedState.Empty
}
