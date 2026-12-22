package com.example.healtapp.core.navigation

import org.junit.Assert.*
import org.junit.Test

class QaAuditRouteTest {
    @Test fun onlyRegisteredReadNavigationTargetsAreAllowed() {
        assertEquals("sleep", qaAuditDestination("sleep"))
        assertEquals("meal_planning", qaAuditDestination("meal_planning"))
        assertEquals("own_social_profile", qaAuditDestination("own_social_profile"))
        assertEquals("qa_workout_map", qaAuditDestination("qa_workout_map"))
        assertEquals("club_detail/42", qaAuditDestination("club_detail/42"))
        assertEquals("friend_profile/2", qaAuditDestination("friend_profile/2"))
        assertNull(qaAuditDestination("https://example.test/"))
        assertNull(qaAuditDestination("goals_calendar"))
        assertNull(qaAuditDestination("club_detail/-1"))
        assertNull(qaAuditDestination("login"))
    }
}