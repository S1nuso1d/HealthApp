package com.example.healtapp.core.navigation

import org.junit.Assert.*
import org.junit.Test

class SocialNavigationTest {
    @Test fun rootTabsReplaceOnlyCurrentSocialRoot() {
        assertEquals(SocialTabPlan("timeline", false), planSocialTab("timeline", "clubs", null))
        assertNull(planSocialTab("clubs", "clubs", null))
    }

    @Test fun detailTabReturnsToExistingRootOrReplacesWholeSocialStack() {
        val club = NavRoutes.ClubDetail.route
        val friend = NavRoutes.FriendProfile.route
        assertEquals(SocialTabPlan("clubs", true), planSocialTab(club, "clubs", "clubs"))
        assertEquals(SocialTabPlan("timeline", false), planSocialTab(friend, "friends", "timeline"))
        assertEquals(SocialTabPlan("clubs", true), planSocialTab(friend, "clubs", "clubs"))
    }

    @Test fun directDetailEntryPreservesNonSocialParentAndInvalidTargetsAreIgnored() {
        val friend = NavRoutes.FriendProfile.route
        assertEquals(SocialTabPlan(friend, false), planSocialTab(friend, "friends", null))
        assertEquals(SocialTabPlan(friend, false), planSocialTab(friend, "timeline", "profile"))
        assertNull(planSocialTab("dashboard", "clubs", null))
        assertNull(planSocialTab(friend, "login", "friends"))
    }
}