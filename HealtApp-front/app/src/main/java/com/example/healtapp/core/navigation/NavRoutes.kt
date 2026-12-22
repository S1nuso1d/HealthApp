package com.example.healtapp.core.navigation

sealed class NavRoute(val route: String) {
    data object Splash : NavRoute("splash")
    data object Login : NavRoute("login")
    data object Register : NavRoute("register")
    data object ForgotPassword : NavRoute("forgot_password")
    data object RegisterSetup : NavRoute("register_setup")
    data object Onboarding : NavRoute("onboarding")
    data object Dashboard : NavRoute("dashboard")
    data object Profile : NavRoute("profile")
    data object Sleep : NavRoute("sleep")
    data object Nutrition : NavRoute("nutrition")
    data object NutritionPhoto : NavRoute("nutrition_photo")
    data object Hydration : NavRoute("hydration")
    data object Activity : NavRoute("activity")
    data object Recommendations : NavRoute("recommendations")
    data object Timeline : NavRoute("timeline")
    data object MealPlanner : NavRoute("meal_planner")
    data object MealPlanning : NavRoute("meal_planning")
    data object ActionPlan : NavRoute("action_plan")
    data object DataPrivacy : NavRoute("data_privacy")
    data object DataImport : NavRoute("data_import")
    data object Integrations : NavRoute("integrations")
    data object MiBandBle : NavRoute("miband_ble")
    data object ReceptoriaLink : NavRoute("receptoria_link")
    data object ReceptoriaRecipe : NavRoute("receptoria_recipe/{recipeId}") {
        fun route(recipeId: String) = "receptoria_recipe/$recipeId"
    }
    data object GoalsCalendar : NavRoute("goals_calendar")
    data object ServerConnection : NavRoute("server_connection")
    data object HealthVitals : NavRoute("health_vitals")
    data object Notifications : NavRoute("notifications")
    data object PoliticalRecommendations : NavRoute("political_recommendations")
    data object AiAssistant : NavRoute("ai_assistant")
    data object Achievements : NavRoute("achievements")
    data object Friends : NavRoute("friends")
    data object OwnSocialProfile : NavRoute("own_social_profile")
    data object OwnSocialProfileEdit : NavRoute("own_social_profile_edit")
    data object FriendProfile : NavRoute("friend_profile/{userId}") {
        fun route(userId: Int) = "friend_profile/$userId"
    }
    data object WeeklyReview : NavRoute("weekly_review")
    data object InfluenceFactors : NavRoute("influence_factors")
    data object Cycle : NavRoute("cycle")
    data object Pills : NavRoute("pills")
    data object Fasting : NavRoute("fasting")
    data object Clubs : NavRoute("clubs")
    data object ClubMembers : NavRoute("club_members/{clubId}") {
        fun route(clubId: Int) = "club_members/$clubId"
    }
    data object ClubSettings : NavRoute("club_settings/{clubId}") {
        fun route(clubId: Int) = "club_settings/$clubId"
    }
    data object ClubDetail : NavRoute("club_detail/{clubId}") {
        fun route(clubId: Int) = "club_detail/$clubId"
    }
}

object NavRoutes {
    val Splash = NavRoute.Splash
    val Login = NavRoute.Login
    val Register = NavRoute.Register
    val ForgotPassword = NavRoute.ForgotPassword
    val RegisterSetup = NavRoute.RegisterSetup
    val Onboarding = NavRoute.Onboarding
    val Dashboard = NavRoute.Dashboard
    val Profile = NavRoute.Profile
    val Sleep = NavRoute.Sleep
    val Nutrition = NavRoute.Nutrition
    val NutritionPhoto = NavRoute.NutritionPhoto
    val Hydration = NavRoute.Hydration
    val Activity = NavRoute.Activity
    val Recommendations = NavRoute.Recommendations
    val MealPlanner = NavRoute.MealPlanner
    val MealPlanning = NavRoute.MealPlanning
    val Timeline = NavRoute.Timeline
    val ActionPlan = NavRoute.ActionPlan
    val DataPrivacy = NavRoute.DataPrivacy
    val DataImport = NavRoute.DataImport
    val Integrations = NavRoute.Integrations
    val MiBandBle = NavRoute.MiBandBle
    val ReceptoriaLink = NavRoute.ReceptoriaLink
    val ReceptoriaRecipe = NavRoute.ReceptoriaRecipe
    val GoalsCalendar = NavRoute.GoalsCalendar
    val ServerConnection = NavRoute.ServerConnection
    val HealthVitals = NavRoute.HealthVitals
    val Notifications = NavRoute.Notifications
    val WeeklyReview = NavRoute.WeeklyReview
    val InfluenceFactors = NavRoute.InfluenceFactors
    val PoliticalRecommendations = NavRoute.PoliticalRecommendations
    val AiAssistant = NavRoute.AiAssistant
    val Achievements = NavRoute.Achievements
    val Friends = NavRoute.Friends
    val FriendProfile = NavRoute.FriendProfile
    val OwnSocialProfile = NavRoute.OwnSocialProfile
    val OwnSocialProfileEdit = NavRoute.OwnSocialProfileEdit
    val Cycle = NavRoute.Cycle
    val Pills = NavRoute.Pills
    val Fasting = NavRoute.Fasting
    val Clubs = NavRoute.Clubs
    val ClubDetail = NavRoute.ClubDetail
    val ClubMembers = NavRoute.ClubMembers
    val ClubSettings = NavRoute.ClubSettings
}