package com.example.healtapp.features.sleep.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.core.common.DateRules
import com.example.healtapp.core.common.LocaleRu
import com.example.healtapp.core.common.UserFacingMessages
import android.media.MediaPlayer
import com.example.healtapp.data.healthconnect.HealthConnectForegroundSync
import com.example.healtapp.data.network.dto.sleep.CreateSleepRequestDto
import com.example.healtapp.data.network.dto.ai.SleepSoundRecordDto
import com.example.healtapp.data.network.dto.ai.SleepSummaryRequestDto
import com.example.healtapp.domain.repository.AiRepository
import com.example.healtapp.domain.repository.ProfileRepository
import com.example.healtapp.domain.repository.SleepRepository
import com.example.healtapp.features.sleep.audio.SleepSoundClip
import com.example.healtapp.features.sleep.audio.SleepSoundStorage
import com.example.healtapp.features.sleep.audio.SleepSoundSummaryStorage
import com.example.healtapp.features.sleep.audio.SleepSoundTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@HiltViewModel
class SleepViewModel @Inject constructor(
    private val repository: SleepRepository,
    private val profileRepository: ProfileRepository,
    private val aiRepository: AiRepository,
    private val healthConnectForegroundSync: HealthConnectForegroundSync,
    private val sleepSoundTracker: SleepSoundTracker,
    private val sleepSoundStorage: SleepSoundStorage,
    private val sleepSoundSummaryStorage: SleepSoundSummaryStorage,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        sleepDraftForWakeDay(LocalDate.now()).let { draft ->
            SleepUiState(sleepDateInput = draft.day, sleepStartInput = draft.start, sleepEndInput = draft.end)
        },
    )
    val uiState: StateFlow<SleepUiState> = _uiState.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null

    init {
        sleepSoundTracker.syncWithPersistedState()
        sleepSoundSummaryStorage.pruneToRetention()
        load()
        viewModelScope.launch {
            AppRefreshBus.events.collect { load() }
        }
        viewModelScope.launch {
            sleepSoundTracker.state.collect { trackerState ->
                val clipUi = trackerState.clips.map(::toClipUi)
                val groups = groupClipsByDay(clipUi)
                val sessionClips = if (trackerState.isTracking && trackerState.sessionStartedAtEpochMs != null) {
                    clipUi.filter { it.recordedAtEpochMs >= trackerState.sessionStartedAtEpochMs }
                } else {
                    emptyList()
                }
                _uiState.update { state ->
                    state.copy(
                        isSoundTracking = trackerState.isTracking,
                        soundClipsThisSession = trackerState.clipsThisSession,
                        isRecordingSoundClip = trackerState.isRecordingClip,
                        sessionClips = sessionClips,
                        soundClipGroups = groups,
                        canPlaybackSounds = !trackerState.isTracking,
                    )
                }
            }
        }
    }

    override fun onCleared() {
        stopPlayback()
        super.onCleared()
    }

    fun startSleepSoundTracking() {
        sleepSoundTracker.startTracking()
        _uiState.update {
            it.copy(
                snackMessage = "Отслеживание звуков запущено",
                showSoundPlaybackHint = false,
                lastSessionClips = emptyList(),
                aiSummary = null,
                canPlaybackSounds = false,
            )
        }
    }

    fun stopSleepSoundTracking() {
        val sessionStart = sleepSoundTracker.state.value.sessionStartedAtEpochMs ?: 0L
        val sessionCount = _uiState.value.soundClipsThisSession
        sleepSoundTracker.stopTracking()
        stopPlayback()
        val refreshed = sleepSoundStorage.loadClips().map(::toClipUi)
        val lastSession = refreshed.filter { it.recordedAtEpochMs >= sessionStart }
        _uiState.update {
            it.copy(
                snackMessage = if (lastSession.isNotEmpty()) {
                    "Запись завершена — нажмите ▶ у фрагмента, чтобы прослушать"
                } else if (sessionCount > 0) {
                    "Отслеживание остановлено"
                } else {
                    "Отслеживание остановлено"
                },
                showSoundPlaybackHint = lastSession.isNotEmpty(),
                lastSessionClips = lastSession,
                soundClipGroups = groupClipsByDay(refreshed),
                canPlaybackSounds = true,
            )
        }
        if (lastSession.isNotEmpty()) {
            generateSummary(lastSession)
        }
    }

    private fun generateSummary(clips: List<SleepSoundClipUi>) {
        if (clips.isEmpty()) return
        val dateKey = clips.maxByOrNull { it.recordedAtEpochMs }?.dateKey
            ?: SleepSoundStorage.clipDayKey(System.currentTimeMillis())
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingSummary = true, aiSummary = null) }
            val request = SleepSummaryRequestDto(
                sounds = clips.map { clip ->
                    SleepSoundRecordDto(
                        time = clip.timeLabel,
                        label = clip.label,
                        peakRms = null,
                    )
                },
            )
            aiRepository.getSleepSummary(request)
                .onSuccess { res ->
                    sleepSoundSummaryStorage.save(dateKey, res.summary)
                    val refreshed = sleepSoundStorage.loadClips().map(::toClipUi)
                    _uiState.update {
                        it.copy(
                            isGeneratingSummary = false,
                            aiSummary = res.summary,
                            soundClipGroups = groupClipsByDay(refreshed),
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isGeneratingSummary = false,
                            snackMessage = "Умный анализ недоступен — показана базовая сводка по звукам",
                        )
                    }
                }
        }
    }

    fun deleteSleepSoundClip(id: String) {
        if (_uiState.value.playingSoundClipId == id) stopPlayback()
        if (sleepSoundTracker.deleteClip(id)) {
            val refreshed = sleepSoundStorage.loadClips().map(::toClipUi)
            sleepSoundSummaryStorage.deleteOrphans(refreshed.map { it.dateKey }.toSet())
            _uiState.update {
                it.copy(
                    snackMessage = "Фрагмент удалён",
                    soundClipGroups = groupClipsByDay(refreshed),
                    lastSessionClips = it.lastSessionClips.filterNot { clip -> clip.id == id },
                    sessionClips = it.sessionClips.filterNot { clip -> clip.id == id },
                )
            }
        }
    }

    fun toggleSleepSoundPlayback(clipId: String) {
        val current = _uiState.value
        if (!current.canPlaybackSounds) return
        if (current.playingSoundClipId == clipId) {
            stopPlayback()
            return
        }
        val clip = findClipById(clipId) ?: return
        stopPlayback()
        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(clip.filePath)
                setOnCompletionListener { stopPlayback() }
                prepare()
                start()
            }
            _uiState.update { it.copy(playingSoundClipId = clipId) }
        }.onFailure {
            _uiState.update {
                it.copy(error = "Не удалось воспроизвести запись")
            }
        }
    }

    private fun stopPlayback() {
        mediaPlayer?.runCatching {
            stop()
            release()
        }
        mediaPlayer = null
        _uiState.update { it.copy(playingSoundClipId = null) }
    }

    private fun toClipUi(clip: SleepSoundClip): SleepSoundClipUi {
        val zone = ZoneId.systemDefault()
        val zoned = Instant.ofEpochMilli(clip.recordedAtEpochMs).atZone(zone)
        val time = zoned.toLocalTime()
            .format(DateTimeFormatter.ofPattern("HH:mm", LocaleRu))
        val seconds = (clip.durationMs / 1000).coerceAtLeast(1)
        return SleepSoundClipUi(
            id = clip.id,
            dateKey = SleepSoundStorage.clipDayKey(clip.recordedAtEpochMs, zone),
            recordedAtEpochMs = clip.recordedAtEpochMs,
            timeLabel = time,
            durationLabel = "$seconds сек",
            label = clip.label,
            filePath = sleepSoundStorage.clipFile(clip).absolutePath,
        )
    }

    private fun findClipById(id: String): SleepSoundClipUi? {
        val state = _uiState.value
        return state.lastSessionClips.find { it.id == id }
            ?: state.sessionClips.find { it.id == id }
            ?: state.soundClipGroups.flatMap { it.clips }.find { it.id == id }
    }

    private fun groupClipsByDay(clips: List<SleepSoundClipUi>): List<SleepSoundDayGroupUi> {
        if (clips.isEmpty()) return emptyList()
        val summaries = sleepSoundSummaryStorage.loadAll()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val dateFormatter = DateTimeFormatter.ofPattern("d MMMM", LocaleRu)
        return clips
            .groupBy { it.dateKey }
            .entries
            .sortedByDescending { it.key }
            .map { (dateKey, dayClips) ->
                val date = runCatching { LocalDate.parse(dateKey) }.getOrElse { today }
                val label = when (date) {
                    today -> "Сегодня"
                    today.minusDays(1) -> "Вчера"
                    else -> date.format(dateFormatter)
                }
                SleepSoundDayGroupUi(
                    dateKey = dateKey,
                    dayLabel = label,
                    clips = dayClips.sortedByDescending { it.recordedAtEpochMs },
                    aiSummary = summaries[dateKey]?.summary,
                )
            }
    }

    fun clearSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    fun cancelSleepDraft() {
        if (_uiState.value.isSaving) return
        val draft = sleepDraftForWakeDay(LocalDate.now())
        _uiState.update {
            it.copy(
                sleepDateInput = draft.day,
                sleepStartInput = draft.start,
                sleepEndInput = draft.end,
                qualityInput = "50",
                noteInput = "",
                draftError = null,
            )
        }
    }

    fun updateSleepDate(value: String) {
        val date = runCatching { LocalDate.parse(value.trim()) }.getOrNull() ?: return
        if (DateRules.isFuture(date)) {
            _uiState.update {
                it.copy(draftError = UserFacingMessages.FUTURE_DATE_NOT_ALLOWED)
            }
            return
        }
        _uiState.update {
            val draft = sleepDraftForWakeDay(date, it.sleepStartInput, it.sleepEndInput)
            it.copy(sleepDateInput = draft.day, sleepStartInput = draft.start, sleepEndInput = draft.end, draftError = null)
        }
    }

    fun updateSleepStart(value: String) {
        _uiState.update { it.copy(sleepStartInput = value, draftError = null) }
    }

    fun updateSleepEnd(value: String) {
        _uiState.update { it.copy(sleepEndInput = value, draftError = null) }
    }

    fun updateQuality(value: String) {
        _uiState.update { it.copy(qualityInput = value.filter { ch -> ch.isDigit() }.take(3), draftError = null) }
    }

    fun updateNote(value: String) {
        _uiState.update { it.copy(noteInput = value, draftError = null) }
    }

    fun importFromHealthConnect() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isHcImporting = true, hcImportMessage = null, error = null)
            }
            healthConnectForegroundSync.importSleep()
                .onSuccess { res ->
                    val msg = buildString {
                        if (res.warnings.isNotEmpty() || res.errors.isNotEmpty()) {
                            append("Импорт сна частичный. Добавлено записей: ${res.sleeps_created}")
                        } else if (res.sleeps_created > 0) {
                            append("Добавлено записей о сне: ${res.sleeps_created}")
                        } else {
                            append("Новых ночей из Health Connect нет")
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isHcImporting = false,
                            hcImportMessage = msg,
                            snackMessage = if (res.sleeps_created > 0) msg else null,
                        )
                    }
                    load()
                    if (res.applied > 0) AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isHcImporting = false,
                            hcImportMessage = e.message ?: "Импорт не удался",
                        )
                    }
                }
        }
    }

    private var historyJob: kotlinx.coroutines.Job? = null
    private var originals = emptyMap<Int, com.example.healtapp.data.network.dto.sleep.SleepDto>()

    fun load() {
        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            val sleepResult = repository.getSleepHistory()
            val profileResult = profileRepository.getMyProfile()
            ensureActive()

            sleepResult.onSuccess { sleepList ->
                val profile = profileResult.getOrNull()
                val targetSleep = profile?.target_sleep_hours?.takeIf { it > 0f } ?: 8f

                originals = sleepList.associateBy { it.id }
                val records = sleepList.map { dto ->
                    val duration = dto.duration_hours.takeIf { it > 0f }
                        ?: SleepHelper.computeDurationHours(dto.sleep_start, dto.sleep_end)
                    SleepRecordUi(
                        id = dto.id,
                        date = SleepHelper.bedtimeDateKey(dto.sleep_start),
                        startTime = formatTimeForDisplay(dto.sleep_start),
                        endTime = formatTimeForDisplay(dto.sleep_end),
                        durationHours = duration,
                        qualityScore = (dto.quality_score ?: 0).toInt(),
                        note = dto.notes.orEmpty(),
                        sleepStartIso = dto.sleep_start,
                        sleepEndIso = dto.sleep_end,
                        hasQuality = dto.quality_score != null,
                    )
                }.sortedByDescending { it.sleepEndIso }

                val averageSleep = SleepHelper.averageHoursLast7(records)
                val todaySleepHours = SleepHelper.todaySleepHours(records)
                val lastNightHours = SleepHelper.lastNightHours(records)
                val weekly = SleepHelper.weeklySleep(records, days = 7)

                val todayKey = LocalDate.now().toString()
                val todayQualities = records
                    .filter { SleepHelper.wakeDateKey(it.sleepEndIso) == todayKey && it.qualityScore > 0 }
                    .map { it.qualityScore }
                val averageQuality = todayQualities.average().toInt().takeIf { todayQualities.isNotEmpty() } ?: 0

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = null,
                        records = records,
                        weeklySleep = weekly,
                        averageSleepHours = averageSleep,
                        targetSleepHours = targetSleep,
                        sleepDebtHours = (targetSleep - averageSleep).coerceAtLeast(0f),
                        sleepQualityAverage = averageQuality,
                        todaySleepHours = todaySleepHours,
                        lastNightHours = lastNightHours,
                        consistencyPercent = SleepHelper.consistencyPercent(records, targetSleep),
                        insightText = SleepHelper.buildInsight(
                            records = records,
                            targetHours = targetSleep,
                            averageHours = averageSleep,
                            qualityAverage = averageQuality,
                            lastNightHours = lastNightHours,
                        ),
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = sleepErrorMessage(throwable, "Не удалось загрузить сон"),
                    )
                }
            }
        }
    }

    fun saveSleepRecord() {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            val current = _uiState.value
            if (DateRules.isFutureDateString(current.sleepDateInput)) {
                _uiState.update {
                    it.copy(draftError = UserFacingMessages.FUTURE_DATE_NOT_ALLOWED)
                }
                return@launch
            }
            val quality = current.qualityInput.toIntOrNull()
            if (current.qualityInput.isNotBlank() && (quality == null || quality !in 0..100)) {
                _uiState.update { it.copy(draftError = "Качество сна должно быть от 0 до 100") }
                return@launch
            }
            val (sleepStartIso, sleepEndIso) = sleepInterval(
                current.sleepDateInput, current.sleepStartInput, current.sleepEndInput,
            ) ?: run {
                _uiState.update { it.copy(draftError = "Проверьте время сна и дату пробуждения") }
                return@launch
            }

            val request = CreateSleepRequestDto(
                sleep_start = sleepStartIso,
                sleep_end = sleepEndIso,
                quality_score = quality,
                notes = current.noteInput.ifBlank { null },
                source = "manual",
            )

            _uiState.update { it.copy(isSaving = true, draftError = null) }

            repository.addSleep(request)
                .onSuccess {
                    val draft = sleepDraftForWakeDay(LocalDate.now())
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            draftError = null,
                            sleepDateInput = draft.day,
                            sleepStartInput = draft.start,
                            sleepEndInput = draft.end,
                            qualityInput = "50",
                            noteInput = "",
                            snackMessage = "Сон сохранён",
                        )
                    }
                    load()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            draftError = sleepErrorMessage(throwable, "Не удалось сохранить сон", savingInterval = true),
                        )
                    }
                }
        }
    }

    fun updateSleepRecord(
        id: Int,
        sleepDate: String,
        sleepStart: String,
        sleepEnd: String,
        quality: Int?,
        note: String?,
    ) {
        if (_uiState.value.isSaving) return
        val original = originals[id]
        val interval = sleepInterval(sleepDate, sleepStart, sleepEnd)
        if (original == null || interval == null || (quality != null && quality !in 0..100)) {
            _uiState.update { it.copy(error = "Проверьте время, дату и качество сна") }
            return
        }
        fun preserveTime(old: String, new: String): String {
            if (old.take(16) == new.take(16)) return old
            val offset = runCatching { java.time.OffsetDateTime.parse(old).offset.id }.getOrDefault("")
            return new + offset
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            val request = CreateSleepRequestDto(
                sleep_start = preserveTime(original.sleep_start, interval.first),
                sleep_end = preserveTime(original.sleep_end, interval.second),
                quality_score = quality,
                notes = note?.ifBlank { null },
                source = original.source ?: "manual",
                deep_sleep_minutes = original.deep_sleep_minutes,
                rem_sleep_minutes = original.rem_sleep_minutes,
                awakenings_count = original.awakenings_count,
                sleep_latency_minutes = original.sleep_latency_minutes,
                awake_time_minutes = original.awake_time_minutes,
                time_in_bed_minutes = original.time_in_bed_minutes,
                day_type = original.day_type,
            )
            repository.updateSleep(id, request)
                .onSuccess {
                    _uiState.update { it.copy(isSaving = false, editRevision = it.editRevision + 1, snackMessage = "Запись обновлена") }
                    load()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            error = sleepErrorMessage(e, "Не удалось обновить запись", savingInterval = true),
                        )
                    }
                }
        }
    }

    fun deleteSleepRecord(id: Int) {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            repository.deleteSleep(id)
                .onSuccess {
                    _uiState.update { it.copy(isSaving = false, snackMessage = "Запись удалена") }
                    load()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            error = sleepErrorMessage(e, "Не удалось удалить запись"),
                        )
                    }
                }
        }
    }

    private fun sleepErrorMessage(
        error: Throwable,
        fallback: String,
        savingInterval: Boolean = false,
    ): String {
        return when (error) {
            is retrofit2.HttpException -> when (error.code()) {
                400, 422 -> "Проверьте введённые данные сна."
                401 -> "Сессия истекла. Войдите в аккаунт повторно."
                403 -> "Недостаточно прав для выполнения операции."
                404 -> "Запись сна не найдена."
                409 -> if (savingInterval) {
                    "На выбранное время уже записан сон. Измените интервал."
                } else {
                    "Не удалось выполнить операцию из-за конфликта данных."
                }
                in 500..599 -> "Сервер временно недоступен. Попробуйте позже."
                else -> fallback
            }

            is java.io.IOException ->
                "Не удалось подключиться к серверу. Проверьте соединение."

            else -> fallback
        }
    }

    private fun formatTimeForDisplay(iso: String): String {
        val trimmed = iso.trim()
        return runCatching {
            java.time.OffsetDateTime.parse(trimmed).toLocalTime()
        }.getOrElse {
            runCatching { LocalDateTime.parse(trimmed.take(19)).toLocalTime() }
                .getOrElse {
                    if (trimmed.length >= 16) LocalTime.parse(trimmed.substring(11, 16))
                    else LocalTime.of(0, 0)
                }
        }.format(DateTimeFormatter.ofPattern("HH:mm"))
    }
}
