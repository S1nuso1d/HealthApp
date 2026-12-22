package com.example.healtapp.core.navigation

/** QA-only allowlist; normal app navigation never consumes this intent. */
internal fun qaAuditDestination(raw: String?): String? {
    if (raw == null) return null
    val known = setOf(
        "register_setup", "onboarding", "profile", "server_connection", "data_privacy",
        "data_import", "integrations", "miband_ble", "health_vitals", "weekly_review",
        "influence_factors", "notifications", "sleep", "nutrition", "nutrition_photo",
        "activity", "hydration", "recommendations", "timeline", "meal_planner", "meal_planning",
        "action_plan", "ai_assistant", "achievements", "friends", "clubs", "cycle",
        "pills", "fasting", "own_social_profile", "qa_workout_map",
    )
    if (raw in known) return raw
    return raw.takeIf { Regex("^(club_detail|friend_profile)/[1-9][0-9]{0,8}$").matches(it) }
}
