package com.example.healtapp.core.navigation

/** An external intent may request a known screen, never a login bypass or arbitrary route. */
internal fun allowedExternalRoute(raw: String?): String? = raw?.takeIf { it in setOf(
    NavRoutes.Dashboard.route, NavRoutes.Sleep.route, NavRoutes.Activity.route,
    NavRoutes.Hydration.route, NavRoutes.Nutrition.route, NavRoutes.Recommendations.route,
    NavRoutes.Notifications.route, NavRoutes.WeeklyReview.route, NavRoutes.InfluenceFactors.route,
    NavRoutes.Pills.route, NavRoutes.Friends.route, NavRoutes.Profile.route,
    NavRoutes.DataImport.route, NavRoutes.ServerConnection.route,
) }

internal fun canOpenExternalRoute(currentRoute: String?, hasSession: Boolean): Boolean =
    hasSession && currentRoute != null && currentRoute !in setOf(
        NavRoutes.Splash.route, NavRoutes.Login.route, NavRoutes.Register.route,
        NavRoutes.ForgotPassword.route, NavRoutes.RegisterSetup.route, NavRoutes.Onboarding.route,
    )
