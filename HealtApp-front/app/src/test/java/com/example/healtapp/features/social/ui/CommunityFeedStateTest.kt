package com.example.healtapp.features.social.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CommunityFeedStateTest {
    @Test
    fun initialLoadingAndErrorsAreNotEmptyFeed() {
        assertEquals(CommunityFeedState.Loading, communityFeedState(true, false, false))
        assertEquals(CommunityFeedState.Error, communityFeedState(false, false, true))
        assertEquals(CommunityFeedState.Empty, communityFeedState(false, false, false))
    }

    @Test
    fun refreshAndFailurePreserveVisiblePosts() {
        assertEquals(CommunityFeedState.Content, communityFeedState(true, true, false))
        assertEquals(CommunityFeedState.Content, communityFeedState(false, true, true))
    }
}
