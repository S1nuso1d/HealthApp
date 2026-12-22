package com.example.healtapp.features.sleep.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.layout.Arrangement
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.healtapp.features.sleep.presentation.sleepDraftForWakeDay
import java.time.LocalDate
import com.example.healtapp.features.sleep.presentation.SleepHelper
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.rememberPagerState
import com.example.healtapp.features.sleep.presentation.sleepHistoryStart
import com.example.healtapp.features.sleep.presentation.sleepWeekPage
import com.example.healtapp.features.sleep.presentation.sleepWeekPageCount
import com.example.healtapp.features.sleep.ui.components.SleepHistoryCalendar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.example.healtapp.core.ui.components.LocalSleepChartDismiss
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.components.CollapsibleAppCard
import com.example.healtapp.core.ui.components.FeatureGuideContent
import com.example.healtapp.core.ui.components.FeatureGuideOverlay
import com.example.healtapp.core.ui.components.FeatureGuidePrefs
import com.example.healtapp.core.ui.components.FeatureGuideScreen
import com.example.healtapp.core.ui.components.SectionHeader
import com.example.healtapp.core.ui.components.AppDialogMessage
import com.example.healtapp.core.ui.components.AppMessageBanner
import com.example.healtapp.core.ui.components.AppMessageType
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.features.sleep.presentation.SleepRecordUi
import com.example.healtapp.features.sleep.presentation.SleepViewModel
import com.example.healtapp.features.sleep.ui.components.SleepFormFields
import com.example.healtapp.features.sleep.ui.components.SleepHeroCard
import com.example.healtapp.features.sleep.ui.components.SleepHistoryRow
import com.example.healtapp.features.sleep.ui.components.SleepSoundRecorderCard
import com.example.healtapp.features.sleep.ui.components.SleepScreenSkeleton
import com.example.healtapp.features.sleep.ui.components.WeeklySleepBarChart
import com.example.healtapp.notifications.HealthNotificationHelper

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SleepScreen(
    onOpenProfile: () -> Unit = {},
) {
    val viewModel: SleepViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingTrackingStart by remember { mutableStateOf(false) }
    var sleepFormRevision by rememberSaveable { mutableStateOf(0) }
    var showGuide by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showGuide = FeatureGuidePrefs.shouldShow(context, FeatureGuideScreen.Sleep)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.startSleepSoundTracking()
        }
        pendingTrackingStart = false
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchMicPermissionOrStart(context, micPermissionLauncher) {
                viewModel.startSleepSoundTracking()
            }
        }
        pendingTrackingStart = false
    }

    fun requestTrackingStart() {
        pendingTrackingStart = true
        val needsNotification = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !HealthNotificationHelper.canPost(context)
        if (needsNotification) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        launchMicPermissionOrStart(context, micPermissionLauncher) {
            viewModel.startSleepSoundTracking()
            pendingTrackingStart = false
        }
    }
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    var calendarDateKey by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedPage by remember { mutableStateOf<Int?>(null) }
    val earliest = uiState.records.mapNotNull {
        runCatching { LocalDate.parse(SleepHelper.wakeDateKey(it.sleepEndIso)) }.getOrNull()
    }.minOrNull()
    val oldest = sleepHistoryStart(today, earliest, calendarDateKey?.let(LocalDate::parse))
    val pageCount = sleepWeekPageCount(today, oldest)
    val sleepPager = rememberPagerState(pageCount = { pageCount })
    val weekEnd = today.minusWeeks(sleepPager.settledPage.toLong())
    LaunchedEffect(requestedPage, pageCount) {
        requestedPage?.let { page ->
            sleepPager.scrollToPage(page.coerceIn(0, pageCount - 1))
            requestedPage = null
        }
    }
    var recordToEdit by remember { mutableStateOf<SleepRecordUi?>(null) }
    var editDate by remember { mutableStateOf("") }
    var editStart by remember { mutableStateOf("") }
    var editEnd by remember { mutableStateOf("") }
    var editQuality by remember { mutableStateOf("") }

    LaunchedEffect(uiState.editRevision) { recordToEdit = null }

    LaunchedEffect(uiState.snackMessage) {
        uiState.snackMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackMessage()
        }
    }

    var chartDismissSignal by remember { mutableStateOf(0) }
    CompositionLocalProvider(LocalSleepChartDismiss provides chartDismissSignal) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        chartDismissSignal++
                    }
                }
                .padding(padding),
        ) {
            AppScreen(
                title = "Сон",
                subtitle = "Ночи и цель из профиля",
                headerLeading = {
    val accent = com.example.healtapp.core.ui.theme.areaSleepColor()
    Surface(
        shape = RoundedCornerShape(
            com.example.healtapp.core.ui.theme.Dimens.RadiusS
        ),
        color = accent.copy(alpha = 0.13f),
    ) {
        androidx.compose.material3.Icon(
            imageVector = Icons.Filled.Bedtime,
            contentDescription = null,
            modifier = Modifier.size(36.dp).padding(8.dp),
            tint = accent,
        )
    }
},
                scrollable = true,
                scrollStateKey = "sleep",
            ) {
                if (uiState.isLoading && uiState.records.isEmpty()) {
                    SleepScreenSkeleton()
                } else {
                    SleepHeroCard(
                        todaySleepHours = uiState.todaySleepHours,
                        averageSleepHours = uiState.averageSleepHours,
                        targetSleepHours = uiState.targetSleepHours,
                        sleepQualityAverage = uiState.sleepQualityAverage,
                        consistencyPercent = uiState.consistencyPercent,
                    )

                    WeeklySleepBarChart(
                        today = today,
                        pagerState = sleepPager,
                        records = uiState.records,
                        goalHours = uiState.targetSleepHours,
                        onEditGoalInProfile = onOpenProfile,
                        onOpenCalendar = { showCalendar = true },

                    )
                }

                SleepSoundRecorderCard(
                    isTracking = uiState.isSoundTracking,
                    clipsThisSession = uiState.soundClipsThisSession,
                    isRecordingClip = uiState.isRecordingSoundClip,
                    sessionClips = uiState.sessionClips,
                    lastSessionClips = uiState.lastSessionClips,
                    clipGroups = uiState.soundClipGroups,
                    canPlayback = uiState.canPlaybackSounds,
                    playingClipId = uiState.playingSoundClipId,
                    showPlaybackHint = uiState.showSoundPlaybackHint,
                    aiSummary = uiState.aiSummary,
                    isGeneratingSummary = uiState.isGeneratingSummary,
                    onStartClick = { requestTrackingStart() },
                    onStopClick = viewModel::stopSleepSoundTracking,
                    onPlayClick = viewModel::toggleSleepSoundPlayback,
                    onDeleteClick = viewModel::deleteSleepSoundClip,
                )

                key(sleepFormRevision) {
                    CollapsibleAppCard(
                        title = "Добавить ночь",
                        scrollOnExpand = true,
                        initiallyExpanded = false,
                    ) {
                        SleepFormFields(
                            sleepDate = uiState.sleepDateInput,
                            sleepStart = uiState.sleepStartInput,
                            sleepEnd = uiState.sleepEndInput,
                            quality = uiState.qualityInput,
                            isSaving = uiState.isSaving,
                            onSleepDateChange = viewModel::updateSleepDate,
                            onSleepStartChange = viewModel::updateSleepStart,
                            onSleepEndChange = viewModel::updateSleepEnd,
                            onQualityChange = viewModel::updateQuality,
                            onSaveClick = viewModel::saveSleepRecord,
                            saveError = uiState.draftError,
                            onCancelClick = {
                                viewModel.cancelSleepDraft()
                                sleepFormRevision++
                            },
                        )
                    }
                }

                uiState.error?.let { err ->
                    AppMessageBanner(text = err, type = AppMessageType.Error)
                }


            }

            if (showCalendar) {
                SleepHistoryCalendar(
                    records = uiState.records,
                    goal = uiState.targetSleepHours,
                    initialDate = weekEnd,
                    earliestDate = oldest,
                    onDismiss = { showCalendar = false },
                    onSelect = { day ->
                        calendarDateKey = minOf(day, calendarDateKey?.let(LocalDate::parse) ?: today).toString()
                        requestedPage = sleepWeekPage(today, day)
                    },
                    onDelete = { record -> viewModel.deleteSleepRecord(record.id) },
                    onEdit = { record ->
                        showCalendar = false
                        recordToEdit = record
                        editDate = record.date
                        editStart = record.startTime
                        editEnd = record.endTime
                        editQuality = if (record.hasQuality) record.qualityScore.toString() else ""
                    },
                )
            }
            recordToEdit?.let { rec ->
                Dialog(
                    onDismissRequest = { if (!uiState.isSaving) recordToEdit = null },
                    properties = DialogProperties(
                        usePlatformDefaultWidth = false,
                        dismissOnBackPress = !uiState.isSaving,
                        dismissOnClickOutside = !uiState.isSaving,
                    ),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                            .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.9f),
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Редактировать сон", style = MaterialTheme.typography.titleLarge)
                            SleepFormFields(
                                sleepDate = editDate,
                                sleepStart = editStart,
                                sleepEnd = editEnd,
                                quality = editQuality,
                                isSaving = uiState.isSaving,
                                onSleepDateChange = { value ->
                                    val draft = sleepDraftForWakeDay(LocalDate.parse(value), editStart, editEnd)
                                    editDate = draft.day
                                    editStart = draft.start
                                    editEnd = draft.end
                                },
                                onSleepStartChange = { editStart = it },
                                onSleepEndChange = { editEnd = it },
                                onQualityChange = { editQuality = it },
                                onCancelClick = { recordToEdit = null },
                                onSaveClick = {
                                    viewModel.updateSleepRecord(
                                        id = rec.id,
                                        sleepDate = editDate,
                                        sleepStart = editStart,
                                        sleepEnd = editEnd,
                                        quality = editQuality.toIntOrNull(),
                                        note = rec.note,
                                    )
                                },
                            )
                            uiState.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }

            FeatureGuideOverlay(
                visible = showGuide,
                pages = FeatureGuideContent.sleep,
                sectionLabel = "Сон",
                onDismiss = {
                    FeatureGuidePrefs.markSeen(context, FeatureGuideScreen.Sleep)
                    showGuide = false
                },
            )
        }
    }
    }
}

private fun launchMicPermissionOrStart(
    context: Context,
    micLauncher: ActivityResultLauncher<String>,
    onGranted: () -> Unit,
) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    ) {
        onGranted()
    } else {
        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
}
