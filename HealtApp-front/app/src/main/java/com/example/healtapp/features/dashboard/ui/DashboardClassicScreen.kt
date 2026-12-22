package com.example.healtapp.features.dashboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppMessageBanner
import com.example.healtapp.core.ui.components.AppMessageType
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.components.ErrorStateView
import com.example.healtapp.core.ui.components.FeatureGuideContent
import com.example.healtapp.core.ui.components.FeatureGuideOverlay
import com.example.healtapp.core.ui.components.FeatureGuidePrefs
import com.example.healtapp.core.ui.components.FeatureGuideScreen
import com.example.healtapp.core.ui.components.PullToRefreshContainer
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.theme.LocalSeasonalAppearance
import com.example.healtapp.core.ui.seasonal.FestiveGarland
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.features.dashboard.presentation.DashboardUiState
import com.example.healtapp.features.dashboard.presentation.DashboardViewModel
import com.example.healtapp.features.dashboard.ui.components.DashboardGoalsCalendarBlock
import com.example.healtapp.features.dashboard.ui.components.DashboardHabitExperimentCard
import com.example.healtapp.features.dashboard.ui.components.TodayHeader
import com.example.healtapp.features.dashboard.ui.components.TodayMetricGrid
import com.example.healtapp.features.dashboard.ui.components.DashboardMoodCheckInCard
import com.example.healtapp.features.dashboard.ui.components.DashboardQuickLinksRow
import com.example.healtapp.features.dashboard.ui.components.DashboardRecommendationCard
import com.example.healtapp.features.dashboard.ui.components.DashboardSkeleton
import com.example.healtapp.features.dashboard.ui.components.DashboardVitalsStrip
import kotlinx.coroutines.delay
import java.time.LocalTime

@Composable
fun DashboardClassicScreen(
    uiState: DashboardUiState,
    dashboardViewModel: DashboardViewModel,
    onOpenSleep: () -> Unit,
    onOpenHydration: () -> Unit,
    onOpenNutrition: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenTimeline: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenHealthVitals: () -> Unit,
    onOpenWeeklyReview: () -> Unit = {},
    onOpenInfluenceFactors: () -> Unit = {},
) {
    val context = LocalContext.current
    val seasonal = LocalSeasonalAppearance.current
    val showGarland = seasonal.enabled && seasonal.garland
    val healthScore = uiState.scores.healthScore.takeIf { it > 0 }
    var showGuide by remember { mutableStateOf(false) }
    val isEvening = remember(uiState.tonightRisk?.isEvening) {
        LocalTime.now().hour >= 21 || uiState.tonightRisk?.isEvening == true
    }
    LaunchedEffect(Unit) {
        showGuide = FeatureGuidePrefs.shouldShow(context, FeatureGuideScreen.Dashboard)
    }

    LaunchedEffect(uiState.quickActionMessage) {
        if (uiState.quickActionMessage.isNullOrBlank()) return@LaunchedEffect
        delay(3200)
        dashboardViewModel.consumeQuickActionMessage()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                dashboardViewModel.refreshLiveSteps()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    com.example.healtapp.features.hydration.ui.components.WaterAmountWheelSheet(
        visible = uiState.showWaterAmountSheet,
        saving = uiState.isQuickWaterSaving,
        error = uiState.waterAmountError,
        onDismiss = { dashboardViewModel.setWaterAmountSheetVisible(false) },
        onConfirm = dashboardViewModel::addQuickWater,
    )

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            PullToRefreshContainer(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { dashboardViewModel.refresh() },
                modifier = Modifier.fillMaxSize().padding(top = if (showGarland) 30.dp else 0.dp),
            ) {
                AppScreen(
                    scrollable = true,
                    scrollStateKey = "dashboard",
                    contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceM),
                ) {
                    TodayHeader(
                        greeting = uiState.greetingText,
                        score = healthScore,
                        isEvening = isEvening,
                    )

                    if (uiState.isOfflineCache) {
                        AppMessageBanner(
                            text = "Показаны сохранённые данные — нет связи с сервером",
                            type = AppMessageType.Warning,
                            title = "Офлайн",
                        )
                    }

                    if (uiState.isLoading && !uiState.hasLoadedOnce) {
                        DashboardSkeleton()
                    } else if (
                        uiState.error != null &&
                        !uiState.hasLoadedOnce &&
                        uiState.sleepHours == 0f &&
                        uiState.waterMl == 0
                    ) {
                        ErrorStateView(
                            message = uiState.error ?: "Не удалось загрузить сводку",
                            onRetry = { dashboardViewModel.loadDashboard() },
                        )
                    } else {
                        uiState.error?.let { warn ->
                            AppMessageBanner(text = warn, type = AppMessageType.Error)
                        }

                        DashboardMoodCheckInCard(
                            state = uiState.moodCheckIn,
                            onMoodChange = dashboardViewModel::updateMood,
                            onEnergyChange = dashboardViewModel::updateEnergy,
                            onStressChange = dashboardViewModel::updateStress,
                            onWellbeingChange = dashboardViewModel::updateWellbeing,
                            onSubmit = dashboardViewModel::submitMoodCheckIn,
                        )

                        uiState.quickActionMessage?.let { message ->
                            AppMessageBanner(text = message, type = AppMessageType.Success)
                        }

                        DashboardQuickLinksRow(
                            onOpenAi = onOpenAiAssistant,
                            onOpenWeeklyReview = onOpenWeeklyReview,
                            onOpenInfluenceFactors = onOpenInfluenceFactors,
                        )

                        TodayMetricGrid(
                            uiState = uiState,
                            onOpenSleep = onOpenSleep,
                            onOpenHydration = { dashboardViewModel.setWaterAmountSheetVisible(true) },
                            onOpenNutrition = onOpenNutrition,
                            onOpenActivity = onOpenActivity,
                        )

                        val records by dashboardViewModel.calendarRecords.collectAsStateWithLifecycle()
                        DashboardGoalsCalendarBlock(
                            calorieTarget = uiState.caloriesTarget,
                            records = records,
                            onSave = dashboardViewModel::saveCalendarRecord,
                            onShowWeek = { month ->
                                val delta = uiState.goalsCalendarMonth.until(month, java.time.temporal.ChronoUnit.MONTHS)
                                if (delta != 0L) dashboardViewModel.shiftGoalsCalendarMonth(delta.toInt())
                            },
                            yearMonth = uiState.goalsCalendarMonth,
                            days = uiState.goalsCalendarDays,
                            isLoading = uiState.goalsCalendarLoading,
                            selectedDate = uiState.goalsCalendarSelectedDate,
                            detailDate = uiState.goalsCalendarDetailDate,
                            onPrevMonth = { dashboardViewModel.shiftGoalsCalendarMonth(-1) },
                            onNextMonth = { dashboardViewModel.shiftGoalsCalendarMonth(1) },
                            onDayClick = dashboardViewModel::onGoalsCalendarDayClick,
                            onDismissDetail = dashboardViewModel::dismissGoalsCalendarDayDetail,
                            cyclePhaseTitle = uiState.cyclePhaseTitle,
                        )

                        DashboardVitalsStrip(
                                heartRateBpm = uiState.heartRateBpm,
                                spo2Percent = uiState.spo2Percent,
                                onOpenVitals = onOpenHealthVitals,
                            )

                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
                            Text("Персонально для вас", style = MaterialTheme.typography.titleLarge)
                            uiState.recommendations.forEach { recommendation ->
                                DashboardRecommendationCard(recommendation, compact = true)
                            }
                            uiState.recommendationsError?.let {
                                ErrorStateView(message = it, onRetry = { dashboardViewModel.refresh() })
                            }
                            if (uiState.recommendationsLoading) {
                                androidx.compose.material3.LinearProgressIndicator()
                            } else if (uiState.recommendations.isEmpty() && uiState.recommendationsError == null) {
                                Text(
                                    "Добавьте записи в дневники, чтобы получить рекомендации.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                    }

                }
            }

            if (showGarland) {
                FestiveGarland(appearance = seasonal, modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = Dimens.ScreenPadding))
            }

            FeatureGuideOverlay(
                visible = showGuide,
                pages = FeatureGuideContent.dashboard,
                sectionLabel = "Главная",
                onDismiss = {
                    FeatureGuidePrefs.markSeen(context, FeatureGuideScreen.Dashboard)
                    showGuide = false
                },
            )
        }
    }
}

@Composable
private fun DashboardEveningContext(
    uiState: DashboardUiState,
    onOpenTimeline: () -> Unit,
    dashboardViewModel: DashboardViewModel,
) {
    uiState.habitExperiment?.let { experiment ->
        DashboardHabitExperimentCard(
            experiment = experiment,
            checkedToday = uiState.experimentCheckedToday,
            keptCount = uiState.experimentKeptCount,
            onCheckin = dashboardViewModel::markExperimentToday,
            onOpenFriends = onOpenTimeline,
        )
    }
}
