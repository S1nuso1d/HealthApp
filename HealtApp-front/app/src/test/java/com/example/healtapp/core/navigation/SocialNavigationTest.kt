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
    @Test fun channelSubsectionsAreSocialDetailsAndReturnToWholeSocialRoot() {
        val members = NavRoutes.ClubMembers.route
        val settings = NavRoutes.ClubSettings.route
        val channel = NavRoutes.ClubDetail.route
        assertEquals("club_members/1", NavRoutes.ClubMembers.route(1))
        assertEquals("club_settings/1", NavRoutes.ClubSettings.route(1))
        assertEquals(SocialTabPlan("clubs", true), planSocialTab(members, "clubs", "clubs"))
        assertEquals(SocialTabPlan("timeline", false), planSocialTab(settings, "friends", "timeline"))
        assertEquals(SocialTabPlan(channel, false), planSocialTab(members, "clubs", channel))
        assertEquals(SocialTabPlan(channel, false), planSocialTab(settings, "timeline", channel))
        assertNull(planSocialTab(channel, settings, "clubs"))
    }
    @Test fun ownProfileIsTheFourthRootNotASeparateAccount() {
        val own = NavRoutes.OwnSocialProfile.route
        assertTrue(own in socialTabRoutes)
        assertEquals(SocialTabPlan("timeline", false), planSocialTab("timeline", own, null))
        assertEquals(SocialTabPlan(own, false), planSocialTab(own, "friends", null))
        assertEquals(SocialTabPlan("clubs", false), planSocialTab(NavRoutes.ClubMembers.route, own, "clubs"))
    }
}