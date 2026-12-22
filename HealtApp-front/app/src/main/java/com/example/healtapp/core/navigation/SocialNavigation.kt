package com.example.healtapp.core.navigation

internal val socialTabRoutes = setOf(NavRoutes.Timeline.route, NavRoutes.Friends.route, NavRoutes.Clubs.route, NavRoutes.OwnSocialProfile.route)
internal val socialDetailRoutes = setOf(NavRoutes.ClubDetail.route, NavRoutes.ClubMembers.route, NavRoutes.ClubSettings.route, NavRoutes.FriendProfile.route, NavRoutes.OwnSocialProfileEdit.route)
internal val socialScreenRoutes = socialTabRoutes + socialDetailRoutes

/** Detail tabs return to a single social root, preserving the non-social parent. */
internal data class SocialTabPlan(val popRoute: String, val keepExisting: Boolean)

internal fun planSocialTab(active: String?, target: String, rootInStack: String?): SocialTabPlan? {
    if (active == null || active !in socialScreenRoutes || target !in socialTabRoutes || active == target) return null
    val anchor = if (active in socialTabRoutes) active else rootInStack?.takeIf { it in socialScreenRoutes } ?: active
    return SocialTabPlan(anchor, keepExisting = anchor == target)
}