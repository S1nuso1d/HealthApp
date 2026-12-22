package com.example.healtapp.features.activity.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.core.common.CalorieBurnCalculator
import com.example.healtapp.data.network.api.DashboardApi
import com.example.healtapp.data.healthconnect.HealthConnectForegroundSync
import com.example.healtapp.data.healthconnect.HealthConnectReader
import com.example.healtapp.data.healthconnect.HealthConnectConsent
import com.example.healtapp.data.healthconnect.HealthConnectConsentRequired
import com.example.healtapp.data.preferences.TrainingPrefs
import com.example.healtapp.data.network.dto.activity.ActivityCreateRequestDto
import com.example.healtapp.data.network.dto.activity.ActivityDto
import com.example.healtapp.domain.repository.ActivityRepository
import com.example.healtapp.domain.repository.ImportRepository
import com.example.healtapp.domain.repository.ServerConfirmationRequired
import com.example.healtapp.domain.repository.ProfileRepository
import com.example.healtapp.domain.repository.WellnessRepository
import com.example.healtapp.features.activity.live.LiveWorkoutSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@HiltViewModel
class ActivityViewModel @Inject constructor(
    private val repository: ActivityRepository,
    private val dashboardApi: DashboardApi,
    private val importRepository: ImportRepository,
    private val profileRepository: ProfileRepository,
    private val wellnessRepository: WellnessRepository,
    private val healthConnectReader: HealthConnectReader,
    private val healthConnectConsent: HealthConnectConsent,
    private val healthConnectForegroundSync: HealthConnectForegroundSync,
    private val trainingPrefs: TrainingPrefs,
    val liveSession: LiveWorkoutSession,
    private val workoutWaterBoostPrefs: com.example.healtapp.data.preferences.WorkoutWaterBoostPrefs,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ActivityUiState())
    val uiState: StateFlow<ActivityUiState> = _uiState.asStateFlow()

    init {
        loadAll()
        viewModelScope.launch {
            var previous: com.example.healtapp.data.healthconnect.HealthConnectGrant? = null
            healthConnectConsent.states.collect { state ->
                val next = state.account?.let { state.grantFor(it.scope.origin) }
                if (previous != null && previous != next) {
                    _uiState.update {
                        it.copy(
                            stepsToday = 0, healthConnectStepsToday = null, weeklySteps = emptyList(),
                            caloriesBurnedToday = 0, snackMessage = null,
                        )
                    }
                    loadAll()
                }
                previous = next
            }
        }
        viewModelScope.launch {
            trainingPrefs.favoritesFlow.collect { refreshQuickPicks() }
        }
        viewModelScope.launch {
            trainingPrefs.usageFlow.collect { refreshQuickPicks() }
        }
        viewModelScope.launch {
            AppRefreshBus.events.collect { loadAll() }
        }
    }

    private fun refreshQuickPicks() {
        viewModelScope.launch {
            val state = _uiState.value
            val favorites = trainingPrefs.favoritesSnapshot()
            val usage = trainingPrefs.usageSnapshot()
            val historySlugs = state.trainingHistory.map { it.activity_type.lowercase() }
            val slugs = computeQuickPickSlugs(favorites, usage, historySlugs)
            _uiState.update {
                it.copy(
                    favoriteTrainingSlugs = favorites,
                    quickPickTrainings = slugs.mapNotNull { slug -> trainingTypeBySlug(slug) },
                )
            }
        }
    }

    fun toggleTrainingFavorite(slug: String) {
        viewModelScope.launch {
            trainingPrefs.toggleFavorite(slug)
        }
    }

    fun clearSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    private var historyJob: kotlinx.coroutines.Job? = null

    fun loadAll() {
        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            val profile = profileRepository.getMyProfile().getOrNull()
            val goal = profile?.target_steps?.takeIf { it > 0 } ?: 10_000
            val burnGoal = CalorieBurnCalculator.dailyBurnGoal(
                targetSteps = goal,
                goal = profile?.goal,
            )

            val historyResult = repository.getActivityHistory()
            if (historyResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = historyResult.exceptionOrNull()?.message ?: "Ошибка загрузки",
                    )
                }
                return@launch
            }

            val all = historyResult.getOrNull().orEmpty()

            val today = LocalDate.now()
            val todayKey = today.toString()
            val calendarSteps = listOf(YearMonth.from(today.minusDays(6)), YearMonth.from(today)).distinct()
                .flatMap { month ->
                    runCatching { dashboardApi.getGoalsCalendar(year = month.year, month = month.monthValue).days }
                        .getOrDefault(emptyList())
                }.associateBy { it.date }
            ensureActive()
            val grant = healthConnectConsent.grant()
            val deviceSteps = if (grant != null) {
                try {
                    healthConnectReader.readStepsAggregatedForLastDays(7)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyMap()
                }
            } else emptyMap()
            val hcStepsByDay = deviceSteps.takeIf { grant != null && healthConnectConsent.grant() == grant }.orEmpty()
            ensureActive()
            val hcSteps = hcStepsByDay[todayKey]
            val stepsToday = displaySteps(hcSteps, calendarSteps[todayKey], ActivityStepsHelper.stepsToday(all), false).count
            val trainingToday = ActivityStepsHelper.trainingHistory(all)
                .filter { ActivityStepsHelper.activityDateKey(it.start_time) == todayKey }
            val trainingMinutes = trainingToday.sumOf { it.duration_minutes.toLong() }.toInt()
            val trainingKcal = trainingToday.sumOf { (it.calories_burned ?: 0f).toDouble() }.toInt()
            val trainingCountToday = trainingToday.size

            val weekStart = LocalDate.now().minusDays(6)
            val weekTrainings = ActivityStepsHelper.trainingHistory(all).filter { act ->
                runCatching { LocalDate.parse(ActivityStepsHelper.activityDateKey(act.start_time)) }
                    .getOrNull()
                    ?.let { !it.isBefore(weekStart) } == true
            }
            val trainingMinutesWeek = weekTrainings.sumOf { it.duration_minutes.toLong() }.toInt()
            val trainingCaloriesWeek = weekTrainings.sumOf { (it.calories_burned ?: 0f).toDouble() }.toInt()
            val trainingCountWeek = weekTrainings.size
            val totalBurned = CalorieBurnCalculator.totalBurnedToday(all, stepsToday)

            val weeklySteps = ActivityStepsHelper.weeklySteps(all, days = 7).map { day ->
                val reading = displaySteps(hcStepsByDay[day.dateKey], calendarSteps[day.dateKey], day.steps, day.recorded)
                day.copy(
                    steps = reading.count,
                    recorded = reading.recorded,
                )
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    stepsToday = stepsToday,
                    stepsGoal = goal,
                    weeklySteps = weeklySteps,
                    healthConnectStepsToday = hcSteps,
                    activityHistory = all,
                    trainingHistory = ActivityStepsHelper.trainingHistory(all),
                    healthConnectWorkouts = ActivityStepsHelper.syncedFromHealthConnect(all),
                    trainingMinutesToday = trainingMinutes,
                    trainingCaloriesToday = trainingKcal,
                    trainingCountToday = trainingCountToday,
                    trainingMinutesWeek = trainingMinutesWeek,
                    trainingCaloriesWeek = trainingCaloriesWeek,
                    trainingCountWeek = trainingCountWeek,
                    caloriesBurnedToday = totalBurned,
                    caloriesBurnGoal = burnGoal,
                    error = null,
                )
            }
            refreshQuickPicks()
            refreshCircadianHints()
        }
    }

    private fun refreshCircadianHints() {
        viewModelScope.launch {
            val circadian = wellnessRepository.getCircadian().getOrNull() ?: return@launch
            _uiState.update { state ->
                val hour = circadian.usualBedtimeHour
                val minute = circadian.usualBedtimeMinute
                state.copy(
                    usualBedtimeHour = hour,
                    usualBedtimeMinute = minute,
                    usualBedtimeLabel = circadian.usualBedtime,
                    eveningWindowHint = CircadianTiming.eveningWindowHint(hour, minute),
                    bedtimeWarning = CircadianTiming.workoutNearBedtimeWarning(
                        hour,
                        minute,
                        state.intensity,
                    ),
                )
            }
        }
    }

    private fun applyBedtimeHints(state: ActivityUiState): ActivityUiState = state.copy(
        eveningWindowHint = CircadianTiming.eveningWindowHint(
            state.usualBedtimeHour,
            state.usualBedtimeMinute,
        ),
        bedtimeWarning = CircadianTiming.workoutNearBedtimeWarning(
            state.usualBedtimeHour,
            state.usualBedtimeMinute,
            state.intensity,
        ),
    )

    fun beginTraining(typeTitleRu: String) {
        val now = LocalDateTime.now()
        _uiState.update {
            applyBedtimeHints(
                it.copy(
                    activityType = typeTitleRu,
                    durationMinutes = "",
                    caloriesBurned = "",
                    distanceKm = "",
                    trainingNotes = "",
                    perceivedExertion = "",
                    trainingStartTime = "%02d:%02d".format(now.hour, now.minute),
                    trainingPhotoUri = null,
                    error = null,
                ),
            )
        }
    }

    fun resetTrainingForm() {
        _uiState.update {
            it.copy(
                durationMinutes = "",
                caloriesBurned = "",
                distanceKm = "",
                trainingNotes = "",
                perceivedExertion = "",
                trainingStartTime = "",
                trainingPhotoUri = null,
                error = null,
            )
        }
    }

    fun syncWorkoutsFromHealthConnect() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            healthConnectForegroundSync.importWorkouts()
                .onSuccess { res ->
                    val created = res.activities_created
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            snackMessage = if (res.warnings.isNotEmpty() || res.errors.isNotEmpty()) {
                                "Импорт тренировок частичный. Добавлено: $created"
                            } else if (created > 0) {
                                "Импортировано тренировок: $created"
                            } else {
                                "Новых тренировок в Health Connect нет"
                            },
                        )
                    }
                    loadAll()
                    if (res.applied > 0) AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            error = e.message ?: "Не удалось импортировать из Health Connect",
                        )
                    }
                }
        }
    }

    fun syncStepsFromHealthConnect() {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, snackMessage = null) }
            var measurementFailure: Exception? = null
            val grant = healthConnectConsent.grant()
            importRepository.importHealthConnectSteps {
                try {
                    val observations = healthConnectReader.readStepsAggregatedForLastDays(30)
                    val today = observations[LocalDate.now().toString()]
                    if (today != null && grant != null && healthConnectConsent.grant() == grant) {
                        _uiState.update { it.copy(stepsToday = today, healthConnectStepsToday = today) }
                    }
                    observations
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    measurementFailure = e
                    throw e
                }
            }.fold(
                onSuccess = { response ->
                    val errors = response?.errors.orEmpty()
                    val warnings = response?.warnings.orEmpty()
                    if (grant == null || healthConnectConsent.grant() != grant) {
                        _uiState.update { it.copy(isSaving = false) }
                        return@fold
                    }
                    _uiState.update {
                        when {
                            response == null -> it.copy(isSaving = false, snackMessage = "Нет записей о шагах для синхронизации")
                            errors.isNotEmpty() -> it.copy(
                                isSaving = false,
                                error = "Не все данные приняты сервером: обработано ${response.applied}, ошибок ${errors.size}",
                            )
                            warnings.isNotEmpty() -> it.copy(
                                isSaving = false,
                                snackMessage = "Шаги сохранены, но сервер не обновил аналитику",
                            )
                            response.applied > 0 -> it.copy(isSaving = false, snackMessage = "Шаги синхронизированы")
                            else -> it.copy(isSaving = false, snackMessage = "Нет новых данных о шагах")
                        }
                    }
                    if ((response?.applied ?: 0) > 0) AppRefreshBus.notifyDataChanged()
                },
                onFailure = { error ->
                    val message = when {
                        error is ServerConfirmationRequired ->
                            "Выйди из HealthApp и войди снова, чтобы подтвердить сервер. Локальные шаги сохранены в Health Connect."
                        error is HealthConnectConsentRequired -> error.message.orEmpty()
                        measurementFailure is SecurityException ->
                            "Разреши HealthApp читать шаги в настройках Health Connect"
                        measurementFailure != null -> "Не удалось прочитать шаги из Health Connect"
                        else -> "Не удалось отправить шаги на сервер. Проверь подключение и повтори синхронизацию"
                    }
                    _uiState.update { it.copy(isSaving = false, error = message) }
                },
            )
        }
    }

    fun updateActivityType(value: String) {
        _uiState.update { it.copy(activityType = value) }
    }

    fun updateDuration(value: String) {
        _uiState.update { it.copy(durationMinutes = value) }
    }

    fun updateCalories(value: String) {
        _uiState.update { it.copy(caloriesBurned = value) }
    }

    fun updateDistance(value: String) {
        _uiState.update { it.copy(distanceKm = value) }
    }

    fun updateIntensity(value: String) {
        _uiState.update { applyBedtimeHints(it.copy(intensity = value)) }
    }

    fun updateTrainingNotes(value: String) {
        _uiState.update { it.copy(trainingNotes = value) }
    }

    fun updateTrainingStartTime(value: String) {
        val cleaned = value.filter { ch -> ch.isDigit() || ch == ':' }.take(5)
        _uiState.update { it.copy(trainingStartTime = cleaned) }
    }

    fun updateTrainingPhotoUri(uri: String?) {
        _uiState.update { it.copy(trainingPhotoUri = uri) }
    }

    fun updatePerceivedExertion(value: String) {
        _uiState.update { it.copy(perceivedExertion = value.filter { it.isDigit() }.take(2)) }
    }

    fun saveTraining() {
        viewModelScope.launch {
            val state = _uiState.value
            val duration = state.durationMinutes.toIntOrNull()
            if (duration == null || duration <= 0) {
                _uiState.update { it.copy(error = "Введите длительность тренировки (мин)") }
                return@launch
            }

            val now = LocalDateTime.now()
            val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
            val apiType = activityApiSlug(state.activityType.ifBlank { "Бег" })

            val start = parseTrainingStart(state.trainingStartTime, duration, now)
            val end = start.plusMinutes(duration.toLong())

            val fields = trainingFormFieldsFor(state.activityType)
            val rawDist = state.distanceKm.toFloatOrNull()
            val distanceKm = when {
                !fields.showDistance -> null
                state.activityType == "Плавание" && rawDist != null -> rawDist / 1000f
                else -> rawDist
            }
            val calories = state.caloriesBurned.toFloatOrNull()
                ?: estimateTrainingCalories(state.activityType.ifBlank { "Бег" }, duration, distanceKm)
            val notes = buildString {
                append(state.trainingNotes.trim())
                state.trainingPhotoUri?.let { uri ->
                    if (isNotEmpty()) append('\n')
                    append("[photo]$uri")
                }
            }.ifBlank { null }
            val request = ActivityCreateRequestDto(
                activity_type = apiType,
                start_time = start.format(formatter),
                end_time = end.format(formatter),
                duration_minutes = duration,
                steps = null,
                distance_km = distanceKm,
                calories_burned = calories,
                intensity = state.intensity.ifBlank { null }.takeIf { fields.showIntensity },
                perceived_exertion = state.perceivedExertion.toIntOrNull()?.coerceIn(1, 10)
                    .takeIf { fields.showExertion },
                notes = notes,
                source = "manual",
            )

            _uiState.update { it.copy(isSaving = true, error = null) }
            repository.createActivity(request)
                .onSuccess {
                    trainingPrefs.recordUsage(apiType)
                    val warning = CircadianTiming.workoutNearBedtimeWarning(
                        state.usualBedtimeHour,
                        state.usualBedtimeMinute,
                        state.intensity,
                    )
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            durationMinutes = "",
                            caloriesBurned = "",
                            distanceKm = "",
                            trainingNotes = "",
                            perceivedExertion = "",
                            trainingStartTime = "",
                            trainingPhotoUri = null,
                            snackMessage = if (warning != null) {
                                "Тренировка сохранена. $warning"
                            } else {
                                "Тренировка сохранена"
                            },
                            progressCelebrateToken = it.progressCelebrateToken + 1,
                        )
                    }
                    loadAll()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            error = e.message ?: "Не удалось сохранить",
                        )
                    }
                }
        }
    }

    private fun parseTrainingStart(
        raw: String,
        durationMinutes: Int,
        now: LocalDateTime,
    ): LocalDateTime {
        val parts = raw.trim().split(':')
        val hour = parts.getOrNull(0)?.toIntOrNull()
        val minute = parts.getOrNull(1)?.toIntOrNull()
        return if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
            now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        } else {
            now.minusMinutes(durationMinutes.toLong())
        }
    }

    fun deleteActivity(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.deleteActivity(id)
                .onSuccess {
                    _uiState.update { it.copy(snackMessage = "Запись удалена") }
                    loadAll()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isLoading = false, error = e.message ?: "Не удалось удалить")
                    }
                }
        }
    }

    fun updateTrainingRecord(
        activity: ActivityDto,
        durationMinutes: Int,
        calories: String?,
        distanceKm: String?,
        intensity: String?,
        activityType: String,
    ) {
        viewModelScope.launch {
            val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
            val start = ActivityStepsHelper.parseStartTime(activity.start_time)
            val end = start.plusMinutes(durationMinutes.toLong())
            val slug = if (activityType.isBlank() || activityType == activityTitleFromApi(activity.activity_type)) {
                activity.activity_type
            } else activityApiSlug(activityType)
            val originalOffset = runCatching { java.time.OffsetDateTime.parse(activity.start_time).offset.id }.getOrDefault("")

            val request = ActivityCreateRequestDto(
                activity_type = slug,
                start_time = activity.start_time,
                end_time = if (durationMinutes == activity.duration_minutes) activity.end_time else end.format(formatter) + originalOffset,
                duration_minutes = durationMinutes,
                steps = activity.steps,
                avg_power_w = activity.avg_power_w,
                avg_speed_m_s = activity.avg_speed_m_s,
                distance_km = distanceKm?.toFloatOrNull() ?: activity.distance_km,
                calories_burned = calories?.toFloatOrNull() ?: activity.calories_burned,
                intensity = intensity?.ifBlank { null } ?: activity.intensity,
                activity_category = activity.activity_category,
                perceived_exertion = activity.perceived_exertion,
                avg_heart_rate = activity.avg_heart_rate,
                minutes_before_sleep = activity.minutes_before_sleep,
                is_evening_activity = activity.is_evening_activity,
                notes = activity.notes,
                source = activity.source,
            )

            _uiState.update { it.copy(isSaving = true, error = null) }
            repository.updateActivity(activity.id, request)
                .onSuccess {
                    _uiState.update { it.copy(isSaving = false, snackMessage = "Тренировка обновлена") }
                    loadAll()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isSaving = false, error = e.message ?: "Не удалось обновить")
                    }
                }
        }
    }

    fun updateActivityNotes(activity: ActivityDto, notes: String) {
        viewModelScope.launch {
            val request = ActivityCreateRequestDto(
                activity_type = activity.activity_type,
                start_time = activity.start_time,
                end_time = activity.end_time,
                duration_minutes = activity.duration_minutes,
                steps = activity.steps,
                distance_km = activity.distance_km,
                calories_burned = activity.calories_burned,
                intensity = activity.intensity,
                activity_category = activity.activity_category,
                perceived_exertion = activity.perceived_exertion,
                avg_heart_rate = activity.avg_heart_rate,
                minutes_before_sleep = activity.minutes_before_sleep,
                is_evening_activity = activity.is_evening_activity,
                notes = notes,
                source = activity.source,
                avg_power_w = activity.avg_power_w,
                avg_speed_m_s = activity.avg_speed_m_s,
            )
            _uiState.update { it.copy(isSaving = true, error = null) }
            repository.updateActivity(activity.id, request)
                .onSuccess {
                    _uiState.update { it.copy(isSaving = false, snackMessage = "Тренировка обновлена") }
                    loadAll()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isSaving = false, error = e.message ?: "Не удалось обновить")
                    }
                }
        }
    }

    fun saveLiveWorkout(
        activityTitleRu: String,
        startEpochMs: Long,
        endEpochMs: Long,
        durationMinutes: Int,
        distanceKm: Float,
        calories: Float,
        avgSpeedMs: Float?,
        notes: String? = null,
    ) {
        viewModelScope.launch {
            val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
            val start = java.time.Instant.ofEpochMilli(startEpochMs)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDateTime()
            val end = java.time.Instant.ofEpochMilli(endEpochMs)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDateTime()
            val apiType = activityApiSlug(activityTitleRu)
            val request = ActivityCreateRequestDto(
                activity_type = apiType,
                start_time = start.format(formatter),
                end_time = end.format(formatter),
                duration_minutes = durationMinutes.coerceAtLeast(1),
                distance_km = distanceKm.takeIf { it > 0f },
                calories_burned = calories.takeIf { it > 0f },
                avg_speed_m_s = avgSpeedMs,
                notes = notes?.takeIf { it.isNotBlank() } ?: "GPS-запись",
                source = "gps",
            )
            _uiState.update { it.copy(isSaving = true, error = null) }
            repository.createActivity(request)
                .onSuccess {
                    trainingPrefs.recordUsage(apiType)
                    workoutWaterBoostPrefs.setFromDistanceKm(distanceKm)
                    val extra = workoutWaterBoostPrefs.extraMlToday()
                    val sleepHint = if (CircadianTiming.hitsTrainingSleepWindow(
                            _uiState.value.usualBedtimeHour,
                            _uiState.value.usualBedtimeMinute,
                        )
                    ) {
                        " · к сну без тяжёлого ужина"
                    } else {
                        ""
                    }
                    val waterHint = if (extra > 0) " · пейте ещё $extra мл" else ""
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            snackMessage = "Тренировка сохранена · ${"%.2f".format(distanceKm)} км$waterHint$sleepHint",
                            progressCelebrateToken = it.progressCelebrateToken + 1,
                        )
                    }
                    loadAll()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isSaving = false, error = e.message ?: "Не удалось сохранить GPS-тренировку")
                    }
                }
        }
    }
}
