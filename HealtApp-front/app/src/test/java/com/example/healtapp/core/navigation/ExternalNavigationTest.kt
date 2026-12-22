package com.example.healtapp.core.navigation

import org.junit.Assert.*
import org.junit.Test

class ExternalNavigationTest {
    @Test fun widgetAndNotificationRoutesAreAllowlisted() {
        assertEquals(NavRoutes.Sleep.route, allowedExternalRoute(NavRoutes.Sleep.route))
        assertEquals(NavRoutes.Nutrition.route, allowedExternalRoute(NavRoutes.Nutrition.route))
        assertNull(allowedExternalRoute(NavRoutes.Login.route))
        assertNull(allowedExternalRoute("https://example.test/"))
    }
    @Test fun routeWaitsForAuthenticationAndAnAppDestination() {
        assertFalse(canOpenExternalRoute(NavRoutes.Splash.route, true))
        assertFalse(canOpenExternalRoute(NavRoutes.Login.route, true))
        assertFalse(canOpenExternalRoute(NavRoutes.ServerConnection.route, false))
        assertFalse(canOpenExternalRoute(NavRoutes.Dashboard.route, false))
        assertTrue(canOpenExternalRoute(NavRoutes.Dashboard.route, true))
        assertTrue(canOpenExternalRoute(NavRoutes.Activity.route, true))
    }
}
