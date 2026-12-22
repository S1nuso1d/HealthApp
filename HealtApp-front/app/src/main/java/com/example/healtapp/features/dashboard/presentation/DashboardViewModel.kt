package com.example.healtapp.features.dashboard.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.core.common.WeeklySummaryCalculator
import com.example.healtapp.data.healthconnect.HealthConnectReader
import com.example.healtapp.data.healthconnect.HealthConnectConsent
import com.example.healtapp.data.healthconnect.HealthConnectGrant
import kotlinx.coroutines.CancellationException
import com.example.healtapp.data.network.dto.activity.ActivityDto
import com.example.healtapp.data.network.dto.hydration.HydrationDto
import com.example.healtapp.data.preferences.TokenStorage
import com.example.healtapp.domain.repository.ActivityRepository
import com.example.healtapp.domain.repository.CycleRepository
import com.example.healtapp.domain.repository.HydrationRepository
import com.example.healtapp.domain.repository.MealRepository
import com.example.healtapp.domain.repository.ProfileRepository
import com.example.healtapp.domain.repository.SleepRepository
import com.example.healtapp.core.common.ActionPlanAutoComplete
import com.example.healtapp.core.common.CalorieBurnCalculator
import com.example.healtapp.core.common.DailyAdviceBuilder
import com.example.healtapp.core.common.HealthScoreCalculator
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.data.network.api.DashboardApi
import com.example.healtapp.data.network.api.HealthApi
import com.example.healtapp.data.network.dto.ai.AIRecommendationDto
import com.example.healtapp.domain.repository.AiRepository
import com.example.healtapp.data.preferences.DashboardCache
import com.example.healtapp.data.preferences.ProfileCache
import com.example.healtapp.data.preferences.WidgetSnapshotStore
import com.example.healtapp.wear.WearSnapshotSync
import com.example.healtapp.features.recommendations.presentation.RecommendationUiItem
import com.example.healtapp.data.network.dto.dashboard.GoalsCalendarDayDto
import com.example.healtapp.domain.repository.WellnessRepository
import com.example.healtapp.features.activity.presentation.ActivityStepsHelper
import com.example.healtapp.features.activity.presentation.DisplayedSteps
import com.example.healtapp.features.activity.presentation.displaySteps
import com.example.healtapp.features.activity.presentation.isWalkLikeApi
import com.example.healtapp.features.sleep.presentation.SleepHelper
import com.example.healtapp.features.profile.ProfileRus
import com.example.healtapp.widget.refreshAllWidgets
import com.example.healtapp.data.preferences.WidgetSnapshotScope
import com.example.healtapp.widget.withObservedSteps
import com.example.healtapp.widget.withObservedWater
import com.example.healtapp.widget.observedWaterFor
import com.example.healtapp.widget.withObservedSleep
import com.example.healtapp.widget.withObservedCalories
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.isActive
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

@HiltViewModel
class DashboardViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val tokenStorage: TokenStorage,
    private val profileRepository: ProfileRepository,
    private val sleepRepository: SleepRepository,
    private val hydrationRepository: HydrationRepository,
    private val activityRepository: ActivityRepository,
    private val mealRepository: MealRepository,
    private val wellnessRepository: WellnessRepository,
    private val aiRepository: AiRepository,
    private val dashboardApi: DashboardApi,
    private val healthApi: HealthApi,
    private val healthConnectReader: HealthConnectReader,
    private val healthConnectConsent: HealthConnectConsent,
    private val widgetSnapshotStore: WidgetSnapshotStore,
    private val dashboardCache: DashboardCache,
    private val profileCache: ProfileCache,
    private val notificationPrefs: com.example.healtapp.data.preferences.NotificationPrefs,
    private val recoveryModePrefs: com.example.healtapp.data.preferences.RecoveryModePrefs,
    private val experimentCheckinStore: com.example.healtapp.data.preferences.ExperimentCheckinStore,
    private val workoutWaterBoostPrefs: com.example.healtapp.data.preferences.WorkoutWaterBoostPrefs,
    private val cycleRepository: CycleRepository,
) : ViewModel() {

    private var calendarJob: kotlinx.coroutines.Job? = null
    private val _calendarRecords = MutableStateFlow(CalendarRecords())
    internal val calendarRecords = _calendarRecords.asStateFlow()

    private fun showRecords(date: LocalDate) {
        val key = date.toString()
        val rows = buildList {
            cachedSleepList.filter { it.sleep_end.calendarDate() == key }.forEach { add(it.calendarRow()) }
            cachedActivityHistory.filter { it.start_time.calendarDate() == key }.forEach { add(it.calendarRow()) }
            cachedHydrationHistory.filter { it.record_time.calendarDate() == key }.forEach {
                add(CalendarRecord(Diary.WATER, it.id, "Вода · ${it.record_time.drop(11).take(5)}",
                    mapOf("Объём, мл" to it.amount_ml.toString()), it.source == "manual"))
            }
            cachedMealHistory.filter { it.meal_time.calendarDate() == key }.forEach { add(it.calendarRow()) }
        }
        _calendarRecords.update { it.copy(date = date, rows = rows) }
    }

    internal fun saveCalendarRecord(row: CalendarRecord, values: List<String>) {
        val state = _calendarRecords.value
        if (state.saving || !row.editable || row !in state.rows || row.id <= 0) return
        if (state.date != _uiState.value.goalsCalendarDetailDate) return
        _calendarRecords.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            try {
                val queued = when (row.kind) {
                    Diary.SLEEP -> {
                        val record = cachedSleepList.single { it.id == row.id && it.calendarRow() == row }
                        sleepRepository.updateSleep(row.id, record.edited(values)).getOrThrow().user_id == 0
                    }
                    Diary.WATER -> {
                        require(cachedHydrationHistory.any { it.id == row.id && it.source == "manual" &&
                            it.record_time.calendarDate() == state.date.toString() })
                        val amount = values.single().toInt().also { require(it > 0) }
                        hydrationRepository.updateHydration(row.id, amount, null).getOrThrow().source == "offline"
                    }
                    Diary.ACTIVITY -> {
                        val record = cachedActivityHistory.single { it.id == row.id && it.calendarRow() == row }
                        activityRepository.updateActivity(row.id, record.edited(values)).getOrThrow().user_id == 0
                    }
                    Diary.MEAL -> {
                        val record = cachedMealHistory.single { it.id == row.id && it.calendarRow() == row }
                        mealRepository.updateMeal(row.id, record.edited(values)).getOrThrow().user_id == 0
                    }
                }
                _calendarRecords.value = CalendarRecords()
                dismissGoalsCalendarDayDetail()
                if (queued) {
                    _uiState.update { it.copy(quickActionMessage = "Изменения в очереди синхронизации") }
                } else {
                    AppRefreshBus.notifyDataChanged()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = if (e is IllegalArgumentException || e is java.time.DateTimeException)
                    "Проверьте значения и время в формате ЧЧ:ММ."
                else "Не удалось сохранить запись. Обновите данные и повторите попытку."
                _calendarRecords.update { it.copy(saving = false, message = message) }
            }
        }
    }
    private var cachedActivityHistory: List<ActivityDto> = emptyList()
    private var serverStepDays: Map<String, GoalsCalendarDayDto> = emptyMap()
    private var cachedSleepList: List<com.example.healtapp.data.network.dto.sleep.SleepDto> = emptyList()
    private var cachedHydrationHistory: List<HydrationDto> = emptyList()
    private var cachedMealHistory: List<com.example.healtapp.data.network.dto.meal.MealDto> = emptyList()

    private var dashboardLoadJob: kotlinx.coroutines.Job? = null
    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            var previous: HealthConnectGrant? = null
            healthConnectConsent.states.collect { state ->
                val next = state.account?.let { state.grantFor(it.scope.origin) }
                if (previous != null && previous != next) {
                    if (previous?.account != state.account) {
                        cachedActivityHistory = emptyList()
                        serverStepDays = emptyMap()
                        calendarJob?.cancel()
                    }
                    _uiState.update {
                        it.copy(weeklySummary = null, quickActionMessage = null, goalsCalendarDays = emptyList())
                    }
                    val date = LocalDate.now().toString()
                    val recorded = ActivityStepsHelper.sumStepsForDate(cachedActivityHistory, date)
                    applyStepsTodayUpdate(resolveStepsToday(date, recorded, null))
                    loadDashboard()
                }
                previous = next
            }
        }
        viewModelScope.launch {
            showCachedBootstrapIfAny()
            loadDashboard(showFullLoading = !_uiState.value.hasLoadedOnce)
        }
        viewModelScope.launch {
            AppRefreshBus.events
                .debounce(900)
                .collect {
                    loadDashboard(showFullLoading = false)
                }
        }
    }

    fun shiftGoalsCalendarMonth(delta: Int) {
        val currentMonth = java.time.YearMonth.now()
        val next = _uiState.value.goalsCalendarMonth.plusMonths(delta.toLong())
        if (next.isAfter(currentMonth) || next.year < 2020) return
        _uiState.update { it.copy(goalsCalendarMonth = next, goalsCalendarSelectedDate = null) }
        loadGoalsCalendar(next)
    }

    fun onGoalsCalendarDayClick(date: LocalDate) {
        if (date.isAfter(LocalDate.now()) || _calendarRecords.value.saving) return
        _calendarRecords.value = CalendarRecords()
        showRecords(date)
        _uiState.update {
            it.copy(
                goalsCalendarSelectedDate = date,
                goalsCalendarDetailDate = date,
            )
        }
    }

    fun dismissGoalsCalendarDayDetail() {
        if (_calendarRecords.value.saving) return
        _uiState.update { it.copy(goalsCalendarDetailDate = null) }
    }

    private fun loadGoalsCalendar(month: YearMonth, currentDays: List<GoalsCalendarDayDto>? = null) {
        calendarJob?.cancel()
        calendarJob = viewModelScope.launch {
            _uiState.update { it.copy(goalsCalendarLoading = true) }
            runCatching {
                val current = currentDays ?: dashboardApi.getGoalsCalendar(year = month.year, month = month.monthValue).days
                val previous = month.minusMonths(1)
                val overlap = if (previous.year >= 2020 && month.atDay(1).dayOfWeek.value > 1) {
                    runCatching { dashboardApi.getGoalsCalendar(previous.year, previous.monthValue).days }
                        .getOrDefault(emptyList()).takeLast(6)
                } else emptyList()
                overlap + current
            }.onSuccess { days ->
                if (!isActive || _uiState.value.goalsCalendarMonth != month) return@launch
                _uiState.update { state ->
                    applyLiveDashboardPatches(
                        state.copy(
                            goalsCalendarDays = days,
                            goalsCalendarLoading = false,
                        ),
                    )
                }
            }.onFailure {
                if (isActive) _uiState.update { it.copy(goalsCalendarLoading = false, error = "Не удалось обновить календарь") }
            }
        }
    }

    fun refresh() {
        loadDashboard(showFullLoading = false)
    }

    fun refreshLiveSteps(showMessage: Boolean = false) {
        viewModelScope.launch {
            val todayKey = LocalDate.now().toString()
            val fromRecords = ActivityStepsHelper.sumStepsForDate(cachedActivityHistory, todayKey)
            val (hcSteps, grant) = readConsentedSteps()
            val reading = resolveStepsToday(todayKey, fromRecords, hcSteps)
            if (showMessage) {
                val text = if (reading.recorded) {
                    "Шаги за сегодня: ${reading.count}"
                } else {
                    "Пока нет записей о шагах"
                }
                _uiState.update { it.copy(quickActionMessage = text) }
            }
            if (reading.count == _uiState.value.stepsToday && reading.recorded == _uiState.value.stepsTodayRecorded) return@launch
            applyStepsTodayUpdate(reading, grant)
        }
    }

    fun consumeQuickActionMessage() {
        _uiState.update { it.copy(quickActionMessage = null) }
    }

    fun setWaterAmountSheetVisible(visible: Boolean) {
        if (_uiState.value.isQuickWaterSaving) return
        _uiState.update { it.copy(showWaterAmountSheet = visible, waterAmountError = null) }
    }

    fun addQuickWater(amount: Int = 250) {
        if (amount !in 50..2000) return
        viewModelScope.launch {
            if (_uiState.value.isQuickWaterSaving) return@launch
            _uiState.update { it.copy(isQuickWaterSaving = true, waterAmountError = null) }
            hydrationRepository.addHydration(amount).fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(
                            isQuickWaterSaving = false,
                            waterMl = state.waterMl + amount,
                            showWaterAmountSheet = false,
                            quickActionMessage = "+$amount мл",
                        )
                    }
                    AppRefreshBus.notifyDataChanged()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isQuickWaterSaving = false,
                            waterAmountError = UserFacingMessages.fromThrowable(
                                error,
                                "Не удалось добавить воду",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun toggleRecoveryMode() {
        val next = !_uiState.value.recoveryMode
        recoveryModePrefs.setActiveToday(next)
        _uiState.update {
            it.copy(
                recoveryMode = next,
                quickActionMessage = if (next) {
                    "Сегодня день восстановления — цели мягче"
                } else {
                    "Обычные цели на сегодня"
                },
            )
        }
        loadDashboard(showFullLoading = false)
    }

    fun markExperimentToday(kept: Boolean) {
        val id = _uiState.value.habitExperiment?.id ?: return
        experimentCheckinStore.markToday(id, kept)
        _uiState.update {
            it.copy(
                experimentCheckedToday = kept,
                experimentKeptCount = experimentCheckinStore.keptCount(id),
                quickActionMessage = if (kept) "День эксперимента отмечен" else "Сегодня не получилось — ок",
            )
        }
    }

    fun deferEveningTraining() {
        _uiState.update { it.copy(quickActionMessage = "Тренировку оставляем на завтра") }
    }

    fun startSuggestedExperiment() {
        val suggested = _uiState.value.tonightRisk?.suggestedExperiment ?: return
        val factorId = suggested.factorId ?: return
        startHabitExperiment(factorId, suggested.title, suggested.action)
    }

    fun startHabitExperiment(factorId: String, title: String? = null, action: String? = null) {
        viewModelScope.launch {
            wellnessRepository.startHabitExperiment(factorId, title, action).fold(
                onSuccess = { item ->
                    _uiState.update {
                        it.copy(
                            habitExperiment = item,
                            quickActionMessage = "Эксперимент на 7 дней начат",
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            quickActionMessage = UserFacingMessages.fromThrowable(
                                error,
                                "Не удалось начать эксперимент",
                            ),
                        )
                    }
                },
            )
        }
    }

    private suspend fun loadTonightContext() {
        val risk = wellnessRepository.getTonightRisk().getOrNull()
        val experiments = wellnessRepository.getHabitExperiments().getOrNull()
        val circadian = wellnessRepository.getCircadian().getOrNull()
        if (circadian?.usualBedtimeHour != null && circadian.usualBedtimeMinute != null) {
            notificationPrefs.setUsualBedtime(circadian.usualBedtimeHour, circadian.usualBedtimeMinute)
            com.example.healtapp.notifications.ReminderScheduler.rescheduleSleepEvening(
                appContext,
                enabled = notificationPrefs.current().hydrationReminders ||
                    notificationPrefs.current().recommendationReminders,
            )
        }
        val experiment = experiments?.active
        val cycleTitle = runCatching {
            cycleRepository.getInsights().getOrNull()?.currentPhaseTitle
        }.getOrNull()
        _uiState.update {
            it.copy(
                tonightRisk = risk,
                habitExperiment = experiment,
                circadian = circadian,
                recoveryMode = recoveryModePrefs.isActiveToday(),
                experimentCheckedToday = experiment?.id?.takeIf { id -> id > 0 }
                    ?.let { id -> experimentCheckinStore.todayValue(id) },
                experimentKeptCount = experiment?.id?.takeIf { id -> id > 0 }
                    ?.let { id -> experimentCheckinStore.keptCount(id) } ?: 0,
                cyclePhaseTitle = cycleTitle,
            )
        }
    }

    private fun lifestyleWater(base: Int): Int =
        recoveryModePrefs.waterTarget(base) + workoutWaterBoostPrefs.extraMlToday()

    private fun lifestyleSteps(base: Int): Int = recoveryModePrefs.stepsGoal(base)

    fun loadDashboard(showFullLoading: Boolean = false) {
        dashboardLoadJob?.cancel()
        dashboardLoadJob = viewModelScope.launch {
            var reachability = DashboardReachability.Unknown
            val showSkeleton = (showFullLoading || !_uiState.value.hasLoadedOnce) && !_uiState.value.isOfflineCache
            _uiState.update {
                it.copy(
                    isLoading = showSkeleton,
                    isRefreshing = !showSkeleton && it.hasLoadedOnce,
                    error = null,
                )
            }

            try {
                val today = LocalDate.now()
                val widgetScope = widgetSnapshotStore.captureScope()?.takeIf { it.date == today }
                val currentMonth = YearMonth.from(today)
                val phase1 = coroutineScope {
                    val calendarDeferred = async {
                        listOf(YearMonth.from(today.minusDays(6)), currentMonth).distinct().map { month ->
                            runCatching { dashboardApi.getGoalsCalendar(year = month.year, month = month.monthValue).days }
                        }

                    }
                    val profileDeferred = async { profileRepository.getMyProfile() }
                    val hydrationTodayDeferred = async { hydrationRepository.getTodayHydrationSummary() }
                    val activityDeferred = async { activityRepository.getActivityHistory() }
                    val mealDeferred = async { mealRepository.getTodayMeal() }
                    Phase1Results(
                        profileResult = profileDeferred.await(),
                        hydrationResult = hydrationTodayDeferred.await(),
                        activityResult = activityDeferred.await(),
                        mealResult = mealDeferred.await(),
                        calendarRequests = calendarDeferred.await(),
                    )
                }

                ensureActive()
                val diaryReads = listOf(phase1.hydrationResult, phase1.activityResult, phase1.mealResult)
                reachability = dashboardReachability(diaryReads + phase1.calendarRequests)
                if (diaryReads.none { it.isSuccess }) {
                    // Profile may report cached success. Keep the existing dashboard instead
                    // of replacing it with zeros from failed diary calls.
                    throw diaryReads.firstNotNullOf { it.exceptionOrNull() }
                }

                applyPhase1(phase1, diaryReads.any { it.isFailure }, reachability)
                if (widgetScope != null) publishWidgetPhase1(widgetScope, phase1)

                launch { loadDashboardHome() }
                launch { loadAiRecommendations() }
                launch { refreshStepsFromHealthConnect() }
                launch { loadDashboardExtras(phase1.profileResult.getOrNull(), widgetScope) }
                launch { loadTonightContext() }
                val selectedMonth = _uiState.value.goalsCalendarMonth
                loadGoalsCalendar(selectedMonth, phase1.stepCalendar.filter { it.date.startsWith(selectedMonth.toString()) }
                    .takeIf { it.isNotEmpty() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        reachability = if (reachability == DashboardReachability.Unknown)
                            DashboardReachability.LoadError else reachability,
                        error = UserFacingMessages.fromThrowable(e, "Не удалось загрузить сводку"),
                    )
                }
            }
        }
    }

    private suspend fun showCachedBootstrapIfAny(): Boolean {
        val home = dashboardCache.load() ?: return false
        val profile = profileCache.load()
        val widget = widgetSnapshotStore.load()
        if (_uiState.value.hasLoadedOnce || dashboardLoadJob?.isActive == true) return false
        val summary = home.analytics.summary
        val waterTarget = profile?.target_water_ml?.toInt() ?: widget?.waterGoalMl ?: 2500
        val stepsGoal = profile?.target_steps?.takeIf { it > 0 } ?: widget?.stepsGoal ?: 10_000
        val planRaw = home.actionPlan.map {
            ActionPlanItemUi(
                id = it.id,
                title = it.title,
                description = it.description,
                category = it.category,
                status = it.status,
                priority = it.priority,
            )
        }
        _uiState.value = DashboardUiState(
            isLoading = false,
            hasLoadedOnce = true,
            reachability = DashboardReachability.Unknown,
            greetingText = DashboardGreeting.forNow(),
            headerSubtitle = "Сводка за сегодня",
            waterMl = widget?.waterMl ?: 0,
            waterTargetMl = waterTarget,
            stepsToday = 0,
            stepsGoal = stepsGoal,
            scores = ScoreBreakdownUi(
                healthScore = summary.healthScore,
                sleepScore = summary.sleepScore,
                hydrationScore = summary.hydrationScore,
                activityScore = summary.activityScore,
                nutritionScore = summary.nutritionScore,
                stateScore = summary.stateScore,
            ),
            actionPlanItems = planRaw,
            topInsights = home.analytics.insights.take(3).map {
                InsightUi(
                    title = it.title,
                    description = it.description,
                    category = it.category,
                    severity = it.severity,
                )
            },
            recommendationsLoading = true,
        )
        return true
    }

    private suspend fun applyPhase1(
        phase1: Phase1Results,
        hasPartialDiaryFailure: Boolean,
        reachability: DashboardReachability,
    ) {
        val previous = _uiState.value
        val profile = phase1.profileResult.getOrNull()
        val hydration = phase1.hydrationResult.getOrNull()
        val activityHistory = phase1.activityResult.getOrElse { cachedActivityHistory }
        cachedActivityHistory = activityHistory
        val meal = phase1.mealResult.getOrNull()
        val waterToday = hydration?.total_ml ?: previous.waterMl
        val caloriesToday = if (phase1.mealResult.isSuccess) (meal?.calories ?: 0f).toInt() else previous.caloriesToday
        val todayKey = LocalDate.now().toString()
        val todayActivities = activityHistory.filter {
            ActivityStepsHelper.activityDateKey(it.start_time) == todayKey
        }
        val stepsFromRecords = ActivityStepsHelper.sumStepsForDate(activityHistory, todayKey)
        val (hcSteps, grant) = readConsentedSteps()
        currentCoroutineContext().ensureActive()
        if (phase1.stepCalendar.isNotEmpty()) {
            serverStepDays = phase1.stepCalendar.associateBy { it.date }
        }
        if (grant != null && healthConnectConsent.grant() != grant) return
        val stepReading = resolveStepsToday(todayKey, stepsFromRecords, hcSteps)
        val stepsToday = stepReading.count

        val waterTargetBase = profile?.target_water_ml?.toInt() ?: 2500
        val stepsGoalBase = profile?.target_steps?.takeIf { it > 0 } ?: 10_000
        val caloriesTargetBase = profile?.target_daily_calories?.takeIf { it > 0 } ?: 2200
        val sleepTarget = profile?.target_sleep_hours?.takeIf { it > 0f } ?: 8f

        val waterTarget = lifestyleWater(waterTargetBase)
        val stepsGoal = lifestyleSteps(stepsGoalBase)
        val caloriesTarget = caloriesTargetBase

        val burnGoal = CalorieBurnCalculator.dailyBurnGoal(stepsGoal, profile?.goal)
        val caloriesBurned = CalorieBurnCalculator.totalBurnedToday(todayActivities, stepsToday)
        val plan = ActionPlanAutoComplete.apply(
            items = previous.actionPlanItems,
            waterMl = waterToday,
            waterTargetMl = waterTarget,
            stepsToday = stepsToday,
            stepsGoal = stepsGoal,
            caloriesBurnedToday = caloriesBurned,
            caloriesBurnGoal = burnGoal,
            sleepHours = _uiState.value.sleepHours,
            sleepTargetHours = profile?.target_sleep_hours?.takeIf { it > 0f } ?: 8f,
            caloriesToday = caloriesToday,
            caloriesTarget = caloriesTarget,
            mealCount = 0,
            activityMinutesToday = todayActivities
                .filter { !isWalkLikeApi(it.activity_type) }
                .sumOf { it.duration_minutes.toLong() }.toInt(),
            moodSavedToday = _uiState.value.moodCheckIn.savedToday,
        )

        val calendarMonth = _uiState.value.goalsCalendarMonth
        val calendarDays = _uiState.value.goalsCalendarDays
        val calendarLoading = _uiState.value.goalsCalendarLoading
        val calendarSelected = _uiState.value.goalsCalendarSelectedDate
        val calendarDetail = _uiState.value.goalsCalendarDetailDate

        _uiState.value = applyLiveDashboardPatches(
            DashboardUiState(
            isLoading = false,
            isRefreshing = false,
            hasLoadedOnce = true,
            error = if (hasPartialDiaryFailure) "Не удалось обновить часть дневника. Потяните экран вниз, чтобы повторить." else null,
            reachability = reachability,
            greetingText = DashboardGreeting.forNow(),
            headerSubtitle = "Сводка за сегодня",
            currentStreak = profile?.current_streak ?: 0,
            sleepHours = previous.sleepHours,
            sleepTargetHours = sleepTarget,
            sleepQuality = previous.sleepQuality,
            waterMl = waterToday,
            waterTargetMl = waterTarget,
            caloriesToday = caloriesToday,
            caloriesTarget = caloriesTarget,
            proteinToday = if (phase1.mealResult.isSuccess) meal?.protein_g else previous.proteinToday,
            fatToday = if (phase1.mealResult.isSuccess) meal?.fat_g else previous.fatToday,
            carbsToday = if (phase1.mealResult.isSuccess) meal?.carbs_g else previous.carbsToday,
            caffeineToday = if (phase1.mealResult.isSuccess) meal?.caffeine_mg ?: 0f else previous.caffeineToday,
            stepsToday = stepsToday,
            stepsTodayRecorded = stepReading.recorded,
            stepsGoal = stepsGoal,
            activityMinutesToday = todayActivities
                .filter { !isWalkLikeApi(it.activity_type) }
                .sumOf { it.duration_minutes.toLong() }.toInt(),
            caloriesBurnedToday = caloriesBurned,
            caloriesBurnGoal = burnGoal,
            scores = previous.scores,
            dailyBrief = buildDailyBrief(
                home = null,
                sleepHours = previous.sleepHours,
                sleepTargetHours = sleepTarget,
                waterMl = waterToday,
                waterTargetMl = waterTarget,
                caloriesToday = caloriesToday,
                caloriesTarget = caloriesTarget,
                stepsToday = stepsToday,
                stepsGoal = stepsGoal,
            ),
            heartRateBpm = previous.heartRateBpm,
            spo2Percent = previous.spo2Percent,
            actionPlanItems = plan,
            weeklySummary = previous.weeklySummary,
            topInsights = previous.topInsights,
            moodCheckIn = previous.moodCheckIn,
            waterStreakDays = previous.waterStreakDays,
            stepsStreakDays = previous.stepsStreakDays,
            isQuickWaterSaving = _uiState.value.isQuickWaterSaving,
            showWaterAmountSheet = _uiState.value.showWaterAmountSheet,
            waterAmountError = _uiState.value.waterAmountError,
            quickActionMessage = _uiState.value.quickActionMessage,
            goalsCalendarMonth = calendarMonth,
            goalsCalendarDays = calendarDays,
            goalsCalendarLoading = calendarLoading,
            goalsCalendarSelectedDate = calendarSelected,
            goalsCalendarDetailDate = calendarDetail,
            recommendations = filterAchievedRecommendations(previous.recommendations),
            recommendationsLoading = previous.recommendations.isEmpty(),
            recommendationsError = previous.recommendationsError,
            dashboardHints = previous.dashboardHints,
            hintsLoading = previous.hintsLoading,
            tonightRisk = previous.tonightRisk,
            habitExperiment = previous.habitExperiment,
            circadian = previous.circadian,
            recoveryMode = recoveryModePrefs.isActiveToday(),
            experimentCheckedToday = previous.experimentCheckedToday,
            experimentKeptCount = previous.experimentKeptCount,
            cyclePhaseTitle = previous.cyclePhaseTitle,
            ),
        )

    }

    private suspend fun readConsentedSteps(): Pair<Int?, HealthConnectGrant?> {
        val grant = healthConnectConsent.grant() ?: return null to null
        val steps = healthConnectReader.readTodaySteps()
        return if (healthConnectConsent.grant() == grant) steps to grant else null to null
    }

    private fun resolveStepsToday(day: String, fromRecords: Int, hcSteps: Int?): DisplayedSteps =
        displaySteps(hcSteps, serverStepDays[day], fromRecords, fromRecords > 0)

    private fun applyLiveDashboardPatches(state: DashboardUiState): DashboardUiState {
        val todayKey = LocalDate.now().toString()
        val patchedCalendar = GoalsCalendarLiveMerge.patchToday(
            days = state.goalsCalendarDays,
            todayKey = todayKey,
            stepsToday = state.stepsToday,
            stepsGoal = state.stepsGoal,
            stepsTodayRecorded = state.stepsTodayRecorded,
            caloriesBurnedToday = state.caloriesBurnedToday.toFloat(),
            burnGoal = state.caloriesBurnGoal.toFloat(),
        )
        val weekly = if (cachedActivityHistory.isNotEmpty() || serverStepDays.isNotEmpty()) {
            val result = WeeklySummaryCalculator.compute(
                sleeps = cachedSleepList,
                hydrationHistory = cachedHydrationHistory,
                activityHistory = cachedActivityHistory,
                mealHistory = cachedMealHistory,
                liveStepsToday = state.stepsToday.takeIf { state.stepsTodayRecorded },
                serverSteps = serverStepDays,
            )
            WeeklySummaryUi(
                periodLabel = result.periodLabel,
                metrics = result.metrics.map { m ->
                    WeeklyMetricUi(
                        key = m.key,
                        label = m.label,
                        averageDisplay = m.averageDisplay,
                        daysLogged = m.daysLogged,
                        daysInPeriod = m.daysInPeriod,
                        hint = m.hint,
                    )
                },
            )
        } else {
            state.weeklySummary
        }
        return state.copy(
            goalsCalendarDays = patchedCalendar,
            weeklySummary = weekly,
            stepsStreakDays = computeStepsStreak(
                cachedActivityHistory,
                state.stepsToday,
                state.stepsGoal,
            ),
        )
    }

    private suspend fun applyStepsTodayUpdate(reading: DisplayedSteps, grant: HealthConnectGrant? = null) {
        val stepsToday = reading.count
        val todayKey = LocalDate.now().toString()
        val todayActivities = cachedActivityHistory.filter {
            ActivityStepsHelper.activityDateKey(it.start_time) == todayKey
        }
        val profile = profileCache.load()
        if (grant != null && healthConnectConsent.grant() != grant) return
        val stepsGoal = profile?.target_steps?.takeIf { it > 0 } ?: _uiState.value.stepsGoal
        val burnGoal = CalorieBurnCalculator.dailyBurnGoal(stepsGoal, profile?.goal)
        val caloriesBurned = CalorieBurnCalculator.totalBurnedToday(todayActivities, stepsToday)
        _uiState.update { current ->
            applyLiveDashboardPatches(
                current.copy(
                    stepsToday = stepsToday,
                    stepsTodayRecorded = reading.recorded,
                    caloriesBurnedToday = caloriesBurned,
                    caloriesBurnGoal = burnGoal,
                ),
            )
        }

    }

    private suspend fun publishWidgetPhase1(scope: WidgetSnapshotScope, phase: Phase1Results) {
        val day = scope.date.toString()
        val activities = phase.activityResult.getOrNull()
        val dayActivities = activities.orEmpty().filter {
            ActivityStepsHelper.activityDateKey(it.start_time) == day
        }
        val server = phase.stepCalendar.firstOrNull { it.date == day }
        val steps = displaySteps(null, server, ActivityStepsHelper.sumStepsForDate(dayActivities, day),
            dayActivities.any { it.steps != null })
        val water = phase.hydrationResult.getOrNull()?.observedWaterFor(scope.account.userId, day)
        val profile = phase.profileResult.getOrNull()
        val snapshot = widgetSnapshotStore.update(scope) { current ->
            var next = current
            if (server != null || activities != null) {
                next = next.withObservedSteps(steps.count.takeIf { steps.recorded })
            }
            if (water != null) {
                next = next.withObservedWater(water)
            }
            if (profile != null) {
                next = next.copy(
                    stepsGoal = profile.target_steps?.takeIf { it > 0 } ?: 0,
                    waterGoalMl = profile.target_water_ml?.toInt()?.takeIf { it > 0 } ?: 0,
                    caloriesTarget = profile.target_daily_calories?.takeIf { it > 0 } ?: 0,
                    sleepTargetHours = profile.target_sleep_hours?.takeIf { it.isFinite() && it > 0 } ?: 0f,
                )
            }
            next
        } ?: return
        refreshAllWidgets(appContext)
        if (widgetSnapshotStore.captureScope() == scope) {
            runCatching { WearSnapshotSync.push(appContext, snapshot, scope.actionMarker) }
        }
    }

    private suspend fun loadDashboardHome() {
        val result = wellnessRepository.getDashboardHome(7)
        currentCoroutineContext().ensureActive()
        result.onSuccess { home ->
            val summary = home.analytics.summary
            val insights = home.analytics.insights.take(3).map {
                InsightUi(
                    title = it.title,
                    description = it.description,
                    category = it.category,
                    severity = it.severity,
                )
            }
            _uiState.update { current ->
                val planRaw = home.actionPlan.map {
                    ActionPlanItemUi(
                        id = it.id,
                        title = it.title,
                        description = it.description,
                        category = it.category,
                        status = it.status,
                        priority = it.priority,
                    )
                }
                val plan = ActionPlanAutoComplete.apply(
                    items = planRaw,
                    waterMl = current.waterMl,
                    waterTargetMl = current.waterTargetMl,
                    stepsToday = current.stepsToday,
                    stepsGoal = current.stepsGoal,
                    caloriesBurnedToday = current.caloriesBurnedToday,
                    caloriesBurnGoal = current.caloriesBurnGoal,
                    sleepHours = current.sleepHours,
                    sleepTargetHours = current.sleepTargetHours,
                    caloriesToday = current.caloriesToday,
                    caloriesTarget = current.caloriesTarget,
                    mealCount = 0,
                    activityMinutesToday = current.activityMinutesToday,
                    moodSavedToday = current.moodCheckIn.savedToday,
                )
                current.copy(
                    scores = ScoreBreakdownUi(
                        healthScore = summary.healthScore,
                        sleepScore = summary.sleepScore,
                        hydrationScore = summary.hydrationScore,
                        activityScore = summary.activityScore,
                        nutritionScore = summary.nutritionScore,
                        stateScore = summary.stateScore,
                    ),
                    dailyBrief = buildDailyBrief(
                        home = home,
                        sleepHours = current.sleepHours,
                        sleepTargetHours = current.sleepTargetHours,
                        waterMl = current.waterMl,
                        waterTargetMl = current.waterTargetMl,
                        caloriesToday = current.caloriesToday,
                        caloriesTarget = current.caloriesTarget,
                        stepsToday = current.stepsToday,
                        stepsGoal = current.stepsGoal,
                    ),
                    actionPlanItems = plan,
                    topInsights = insights,
                )
            }

        }.onFailure { e ->
            _uiState.update { current ->
                current.copy(
                    recommendationsLoading = false,
                    recommendationsError = e.message?.takeIf { current.recommendations.isEmpty() },
                )
            }
        }
    }

    private suspend fun loadDashboardExtras(
        profile: com.example.healtapp.data.network.dto.profile.ProfileDto?,
        widgetScope: WidgetSnapshotScope?,
    ) {
        val extras = coroutineScope {
            val sleepDeferred = async { sleepRepository.getSleepHistory() }
            val hydrationHistoryDeferred = async { hydrationRepository.getHydrationHistory() }
            val mealHistoryDeferred = async { mealRepository.getMealHistory() }
            val statesDeferred = async { wellnessRepository.listUserStates() }
            val vitalsDeferred = async {
                runCatching {
                    healthApi.listSamples(days = 3, metrics = "heart_rate_bpm,spo2_percent")
                }
            }
            ExtrasResults(
                sleepRead = sleepDeferred.await().getOrNull(),
                hydrationHistory = hydrationHistoryDeferred.await().getOrNull().orEmpty(),
                mealRead = mealHistoryDeferred.await().getOrNull(),
                states = statesDeferred.await().getOrNull().orEmpty(),
                vitalsSamples = vitalsDeferred.await().getOrNull().orEmpty(),
            )
        }
        val todayKey = LocalDate.now().toString()
        val latestSleep = extras.sleepList
            .filter { SleepHelper.wakeDateKey(it.sleep_end) == todayKey }
            .maxByOrNull { it.sleep_end }
        if (widgetScope != null && widgetScope.date.toString() == todayKey) {
            val owner = widgetScope.account.userId
            val updated = widgetSnapshotStore.update(widgetScope) { current ->
                var next = current
                if (extras.sleepRead != null) {
                    next = next.withObservedSleep(latestSleep?.takeIf { it.user_id == owner }?.duration_hours)
                }
                if (extras.mealRead != null) {
                    val mealsToday = extras.mealHistory.filter { it.meal_time.take(10) == todayKey }
                    val complete = mealsToday.size < 1000 && mealsToday.all { it.user_id == owner }
                    next = next.withObservedCalories(if (complete) mealsToday.map { it.calories } else emptyList())
                }
                next
            }
            if (updated != null) refreshAllWidgets(appContext)
        }
        val todayState = extras.states
            .filter { state ->
                runCatching {
                    LocalDateTime.parse(state.recordTime.take(19)).toLocalDate() == LocalDate.now()
                }.getOrElse { state.recordTime.startsWith(todayKey) }
            }
            .maxByOrNull { it.recordTime }
        val vitalsHeartRate = extras.vitalsSamples
            .filter { it.metric == "heart_rate_bpm" }
            .maxByOrNull { it.recorded_at }
            ?.value1
            ?.toInt()
            ?.takeIf { it in 30..220 }
        val vitalsSpo2 = extras.vitalsSamples
            .filter { it.metric == "spo2_percent" }
            .maxByOrNull { it.recorded_at }
            ?.value1
            ?.toFloat()
            ?.takeIf { it in 70f..100f }
        val activityHistory = cachedActivityHistory
        cachedSleepList = extras.sleepList
        cachedHydrationHistory = extras.hydrationHistory
        cachedMealHistory = extras.mealHistory
        _uiState.value.goalsCalendarDetailDate?.let(::showRecords)
        val stepsToday = _uiState.value.stepsToday
        val weekly = WeeklySummaryCalculator.compute(
            sleeps = extras.sleepList,
            hydrationHistory = extras.hydrationHistory,
            activityHistory = activityHistory,
            mealHistory = extras.mealHistory,
            liveStepsToday = stepsToday.takeIf { _uiState.value.stepsTodayRecorded },
            serverSteps = serverStepDays,
        )
        val weeklySummary = WeeklySummaryUi(
            periodLabel = weekly.periodLabel,
            metrics = weekly.metrics.map { m ->
                WeeklyMetricUi(
                    key = m.key,
                    label = m.label,
                    averageDisplay = m.averageDisplay,
                    daysLogged = m.daysLogged,
                    daysInPeriod = m.daysInPeriod,
                    hint = m.hint,
                )
            },
        )
        val waterTarget = lifestyleWater(profile?.target_water_ml?.toInt() ?: 2500)
        val stepsGoal = lifestyleSteps(profile?.target_steps?.takeIf { it > 0 } ?: 10_000)
        val mealCountToday = extras.mealHistory.count { it.meal_time.take(10) == todayKey }
        val todayActivities = activityHistory.filter {
            ActivityStepsHelper.activityDateKey(it.start_time) == todayKey
        }
        val burnGoal = CalorieBurnCalculator.dailyBurnGoal(stepsGoal, profile?.goal)
        val caloriesBurned = CalorieBurnCalculator.totalBurnedToday(todayActivities, stepsToday)
        val plan = ActionPlanAutoComplete.apply(
            items = _uiState.value.actionPlanItems,
            waterMl = _uiState.value.waterMl,
            waterTargetMl = waterTarget,
            stepsToday = stepsToday,
            stepsGoal = stepsGoal,
            caloriesBurnedToday = caloriesBurned,
            caloriesBurnGoal = burnGoal,
            sleepHours = latestSleep?.duration_hours ?: 0f,
            sleepTargetHours = profile?.target_sleep_hours?.takeIf { it > 0f } ?: 8f,
            caloriesToday = _uiState.value.caloriesToday,
            caloriesTarget = profile?.target_daily_calories?.takeIf { it > 0 } ?: 2200,
            mealCount = mealCountToday,
            activityMinutesToday = todayActivities
                .filter { !isWalkLikeApi(it.activity_type) }
                .sumOf { it.duration_minutes.toLong() }.toInt(),
            moodSavedToday = todayState != null,
        )

        _uiState.update { current ->
            applyLiveDashboardPatches(
                current.copy(
                    recommendations = filterAchievedRecommendations(current.recommendations),
                    sleepHours = latestSleep?.duration_hours ?: current.sleepHours,
                    sleepQuality = latestSleep?.quality_score?.toString() ?: current.sleepQuality,
                    actionPlanItems = plan,
                    weeklySummary = weeklySummary,
                    moodCheckIn = MoodCheckInUi(
                        mood = todayState?.mood?.coerceIn(1, 10) ?: current.moodCheckIn.mood,
                        energy = todayState?.energy?.coerceIn(1, 10) ?: current.moodCheckIn.energy,
                        stress = todayState?.stress?.coerceIn(1, 10) ?: current.moodCheckIn.stress,
                        wellbeing = todayState?.wellbeing?.coerceIn(1, 10) ?: current.moodCheckIn.wellbeing,
                        savedToday = todayState != null,
                    ),
                    waterStreakDays = computeWaterStreak(extras.hydrationHistory, waterTarget),
                    waterTargetMl = waterTarget,
                    stepsGoal = stepsGoal,
                    recoveryMode = recoveryModePrefs.isActiveToday(),
                    heartRateBpm = vitalsHeartRate,
                    spo2Percent = vitalsSpo2,
                    dailyBrief = current.dailyBrief,
                ),
            )
        }

    }

    private suspend fun refreshStepsFromHealthConnect() {
        val todayKey = LocalDate.now().toString()
        val fromRecords = ActivityStepsHelper.sumStepsForDate(cachedActivityHistory, todayKey)
        val (hcSteps, grant) = readConsentedSteps()
        val reading = resolveStepsToday(todayKey, fromRecords, hcSteps)
        if (reading.count == _uiState.value.stepsToday && reading.recorded == _uiState.value.stepsTodayRecorded) return
        applyStepsTodayUpdate(reading, grant)
    }

    private suspend fun loadAiRecommendations(days: Int = 7) {
        _uiState.update {
            it.copy(
                recommendationsLoading = it.recommendations.isEmpty(),
                recommendationsError = null,
            )
        }
        aiRepository.getRecommendations(days).onSuccess { response ->
            val mapped = mapAiRecommendations(response.recommendations)
            _uiState.update { current ->
                current.copy(
                    recommendations = filterAchievedRecommendations(mapped),
                    recommendationsLoading = false,
                    recommendationsError = null,
                )
            }
        }.onFailure { e ->
            _uiState.update { current ->
                current.copy(
                    recommendationsLoading = false,
                    recommendationsError = e.message?.takeIf { current.recommendations.isEmpty() },
                )
            }
        }
    }

    private suspend fun loadDashboardHints() {
        _uiState.update { it.copy(hintsLoading = it.dashboardHints.isEmpty()) }
        aiRepository.getDashboardHints().onSuccess { hints ->
            _uiState.update { current ->
                current.copy(
                    dashboardHints = hints,
                    hintsLoading = false,
                )
            }
        }.onFailure {
            _uiState.update { current ->
                current.copy(hintsLoading = false)
            }
        }
    }

    private fun mapAiRecommendations(items: List<AIRecommendationDto>): List<RecommendationUiItem> =
        items
            .filter { rec ->
                rec.status.equals("active", ignoreCase = true) || rec.status.isBlank()
            }
            .map { rec ->
                RecommendationUiItem(
                    category = rec.category,
                    title = rec.title,
                    description = rec.description,
                    priority = rec.priority,
                    status = rec.status,
                    confidence = rec.confidence,
                    action = rec.action,
                    personalizedTip = rec.personalized_tip,
                    progressLabel = rec.progress_label,
                )
            }

    private fun filterAchievedRecommendations(
        items: List<RecommendationUiItem>,
    ): List<RecommendationUiItem> {
        val state = _uiState.value
        return items.filter { rec ->
            if (!rec.status.equals("active", ignoreCase = true) && rec.status.isNotBlank()) {
                return@filter false
            }
            when (rec.category.lowercase()) {
                "hydration" -> state.waterMl < state.waterTargetMl
                "activity" -> state.stepsToday < state.stepsGoal
                "sleep" -> state.sleepHours < state.sleepTargetHours - 0.05f
                "meals", "nutrition" -> state.caloriesToday < (state.caloriesTarget * 0.98f).toInt()
                "state" -> !state.moodCheckIn.savedToday
                else -> true
            }
        }
    }

    private data class Phase1Results(
        val profileResult: Result<com.example.healtapp.data.network.dto.profile.ProfileDto>,
        val hydrationResult: Result<com.example.healtapp.data.network.dto.hydration.HydrationSummaryDto>,
        val activityResult: Result<List<ActivityDto>>,
        val mealResult: Result<com.example.healtapp.data.network.dto.meal.MealDto?>,
        val calendarRequests: List<Result<List<GoalsCalendarDayDto>>>,
    ) {
        val stepCalendar: List<GoalsCalendarDayDto>
            get() = calendarRequests.flatMap { it.getOrNull().orEmpty() }
    }

    private data class ExtrasResults(
        val sleepRead: List<com.example.healtapp.data.network.dto.sleep.SleepDto>?,
        val hydrationHistory: List<HydrationDto>,
        val mealRead: List<com.example.healtapp.data.network.dto.meal.MealDto>?,
        val states: List<com.example.healtapp.data.network.dto.wellness.UserStateDto>,
        val vitalsSamples: List<com.example.healtapp.data.network.dto.health.HealthSampleDto>,
    ) {
        val sleepList get() = sleepRead.orEmpty()
        val mealHistory get() = mealRead.orEmpty()
    }

    fun updateMood(mood: Int) {
        _uiState.update { it.copy(moodCheckIn = it.moodCheckIn.copy(mood = mood.coerceIn(1, 10))) }
    }

    fun updateEnergy(energy: Int) {
        _uiState.update { it.copy(moodCheckIn = it.moodCheckIn.copy(energy = energy.coerceIn(1, 10))) }
    }

    fun updateStress(stress: Int) {
        _uiState.update { it.copy(moodCheckIn = it.moodCheckIn.copy(stress = stress.coerceIn(1, 10))) }
    }

    fun updateWellbeing(wellbeing: Int) {
        _uiState.update { it.copy(moodCheckIn = it.moodCheckIn.copy(wellbeing = wellbeing.coerceIn(1, 10))) }
    }

    fun submitMoodCheckIn() {
        val check = _uiState.value.moodCheckIn
        viewModelScope.launch {
            _uiState.update { it.copy(moodCheckIn = it.moodCheckIn.copy(isSaving = true)) }
            wellnessRepository.createUserState(
                mood = check.mood,
                energy = check.energy,
                stress = check.stress,
                focus = null,
                notes = null,
                wellbeing = check.wellbeing,
            ).onSuccess {
                val stateScore = HealthScoreCalculator.computeStateScore(
                    mood = check.mood,
                    energy = check.energy,
                    stress = check.stress,
                )
                _uiState.update { current ->
                    current.copy(
                        moodCheckIn = current.moodCheckIn.copy(isSaving = false, savedToday = true),
                        scores = HealthScoreCalculator.recomputeHealthScore(
                            scores = current.scores,
                            stateScore = stateScore,
                            sleepHours = current.sleepHours,
                            waterMl = current.waterMl,
                            waterTargetMl = current.waterTargetMl,
                            stepsToday = current.stepsToday,
                            stepsGoal = current.stepsGoal,
                            caloriesToday = current.caloriesToday,
                            caloriesTarget = current.caloriesTarget,
                            moodSavedToday = true,
                        ),
                    )
                }
                loadDashboard(showFullLoading = false)
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        moodCheckIn = it.moodCheckIn.copy(isSaving = false),
                        error = e.message,
                    )
                }
            }
        }
    }

    fun toggleActionPlanStatus(item: ActionPlanItemUi) {
        val next = when (item.status) {
            "done" -> "pending"
            else -> "done"
        }
        viewModelScope.launch {
            val prev = _uiState.value.actionPlanItems
            _uiState.update { state ->
                state.copy(
                    actionPlanItems = state.actionPlanItems.map {
                        if (it.id == item.id) it.copy(status = next) else it
                    },
                )
            }
            wellnessRepository.updateActionPlanStatus(item.id, next).onFailure {
                _uiState.update { it.copy(actionPlanItems = prev) }
            }
        }
    }

    private fun computeWaterStreak(history: List<HydrationDto>, target: Int): Int {
        if (target <= 0) return 0
        val byDay = history.groupBy { it.record_time.take(10) }
        var streak = 0
        var day = LocalDate.now()
        while (true) {
            val key = day.toString()
            val total = byDay[key]?.sumOf { it.amount_ml } ?: 0
            if (total < target) break
            streak += 1
            day = day.minusDays(1)
        }
        return streak
    }

    private fun computeStepsStreak(
        activityHistory: List<ActivityDto>,
        todaySteps: Int,
        goal: Int,
    ): Int {
        if (goal <= 0 || todaySteps < goal) return 0
        var streak = 1
        var day = LocalDate.now().minusDays(1)
        while (true) {
            val fallback = ActivityStepsHelper.sumStepsForDate(activityHistory, day.toString())
            val steps = displaySteps(null, serverStepDays[day.toString()], fallback, fallback > 0).count
            if (steps >= goal) {
                streak++
                day = day.minusDays(1)
            } else {
                break
            }
        }
        return streak
    }

    private fun buildDailyBrief(
        home: com.example.healtapp.data.network.dto.wellness.DashboardHomeDto?,
        sleepHours: Float,
        sleepTargetHours: Float,
        waterMl: Int,
        waterTargetMl: Int,
        caloriesToday: Int,
        caloriesTarget: Int,
        stepsToday: Int,
        stepsGoal: Int,
    ): DailyBriefUi {
        home?.dailyBrief?.let { brief ->
            return DailyBriefUi(
                title = brief.title,
                summary = brief.summary,
                keyPoints = brief.keyPoints,
            )
        }
        val advice = DailyAdviceBuilder.build(
            DailyAdviceBuilder.Input(
                sleepHours = sleepHours,
                sleepTargetHours = sleepTargetHours,
                waterMl = waterMl,
                waterTargetMl = waterTargetMl,
                caloriesToday = caloriesToday,
                caloriesTarget = caloriesTarget,
                stepsToday = stepsToday,
                stepsGoal = stepsGoal,
            ),
        ) ?: return DailyBriefUi(
            title = "Совет дня",
            summary = "Добавьте данные за сегодня.",
            keyPoints = emptyList(),
        )
        return DailyBriefUi(
            title = advice.title,
            summary = advice.summary,
            keyPoints = advice.keyPoints,
        )
    }
}
