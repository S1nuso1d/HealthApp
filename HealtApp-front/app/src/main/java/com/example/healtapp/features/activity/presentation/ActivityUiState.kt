package com.example.healtapp.features.activity.presentation

import com.example.healtapp.data.network.dto.activity.ActivityDto

data class ActivityUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val snackMessage: String? = null,

    val stepsToday: Int = 0,
    val stepsGoal: Int = 10_000,
    val weeklySteps: List<DaySteps> = emptyList(),
    val trainingMinutesToday: Int = 0,
    val trainingCaloriesToday: Int = 0,
    val trainingCountToday: Int = 0,
    val trainingMinutesWeek: Int = 0,
    val trainingCaloriesWeek: Int = 0,
    val trainingCountWeek: Int = 0,
    val caloriesBurnedToday: Int = 0,
    val caloriesBurnGoal: Int = 450,
    val healthConnectStepsToday: Int? = null,

    val activityType: String = "Бег",
    val durationMinutes: String = "",
    val caloriesBurned: String = "",
    val distanceKm: String = "",
    val intensity: String = "Средняя",

    val favoriteTrainingSlugs: Set<String> = emptySet(),
    val quickPickTrainings: List<TrainingTypeDef> = emptyList(),

    val trainingHistory: List<ActivityDto> = emptyList(),
    val activityHistory: List<ActivityDto> = emptyList(),
    val healthConnectWorkouts: List<ActivityDto> = emptyList(),
    val todayWalkRecordId: Int? = null,

    val trainingNotes: String = "",
    val perceivedExertion: String = "",
    val trainingStartTime: String = "",
    val trainingPhotoUri: String? = null,
    val progressCelebrateToken: Int = 0,

    val usualBedtimeHour: Int? = null,
    val usualBedtimeMinute: Int? = null,
    val usualBedtimeLabel: String? = null,
    val bedtimeWarning: String? = null,
    val eveningWindowHint: String? = null,
)
