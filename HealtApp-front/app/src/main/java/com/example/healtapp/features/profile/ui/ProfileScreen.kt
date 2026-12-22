package com.example.healtapp.features.profile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.style.TextAlign
import com.example.healtapp.core.ui.theme.Dimens
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.healtapp.data.preferences.ProfileLayoutStyle
import com.example.healtapp.features.profile.ui.components.ProfileLayoutPicker
import android.content.pm.PackageManager
import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.BuildConfig
import com.example.healtapp.core.common.Constants
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppMessageBanner
import com.example.healtapp.core.ui.components.AppMessageType
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.components.FeatureGuideContent
import com.example.healtapp.core.ui.components.FeatureGuideOverlay
import com.example.healtapp.core.ui.components.FeatureGuidePrefs
import com.example.healtapp.core.ui.components.FeatureGuideScreen
import com.example.healtapp.core.ui.components.RoundedSectionTabs
import com.example.healtapp.core.ui.components.RoundedTabItem
import com.example.healtapp.core.ui.theme.ThemeMode
import com.example.healtapp.di.ApiServerConfigEntryPoint
import com.example.healtapp.di.ImageLoaderEntryPoint
import com.example.healtapp.features.auth.ui.components.ChangePasswordForm
import com.example.healtapp.features.auth.ui.components.ChangePasswordFormHeader
import com.example.healtapp.features.profile.ProfileRus
import com.example.healtapp.features.profile.presentation.ProfileEditUiState
import com.example.healtapp.features.profile.presentation.ProfileEditViewModel
import com.example.healtapp.features.profile.presentation.ProfileEditViewModel.Companion.PROFILE_SAVE_SUCCESS
import com.example.healtapp.features.profile.ui.components.ProfileWeightAddButton
import com.example.healtapp.core.ui.components.LocalFloatingNavPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import com.example.healtapp.features.profile.ui.components.ProfileWeightDetail
import com.example.healtapp.features.profile.ui.components.ProfileBodyStatsCard
import com.example.healtapp.features.profile.ui.components.ProfileFormSheet
import com.example.healtapp.features.profile.ui.components.ProfileGoalsEditSheet
import com.example.healtapp.features.profile.ui.components.ProfileGoalsStrip
import com.example.healtapp.features.profile.ui.components.ProfileHeroBlock
import com.example.healtapp.features.profile.ui.components.ProfileLogoutCard
import com.example.healtapp.features.profile.ui.components.GentleModeRow
import com.example.healtapp.features.profile.ui.components.ProfileNavLink
import com.example.healtapp.features.profile.ui.components.ProfilePersonalDataFields
import com.example.healtapp.features.profile.ui.components.ProfileSaveSuccessOverlay
import com.example.healtapp.features.profile.ui.components.ProfileThemeSelector
import com.example.healtapp.features.profile.ui.components.ProfileSeasonalSelector
import com.example.healtapp.data.preferences.AccentAppearance
import com.example.healtapp.data.preferences.SeasonalAppearance
import com.example.healtapp.features.profile.ui.components.ProfileAccentSelector
import com.example.healtapp.features.profile.ui.components.profileAccentLabel
import androidx.compose.material.icons.filled.AutoAwesome
import dagger.hilt.android.EntryPointAccessors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onOpenDataPrivacy: () -> Unit = {},
    onOpenIntegrations: () -> Unit = {},
    onOpenServerConnection: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenAchievements: () -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onOpenClubs: () -> Unit = {},
    onOpenPills: () -> Unit = {},
    onOpenCycle: () -> Unit = {},
    onLogout: () -> Unit = {},
    rootRequested: Boolean = false,
    onRootRequestHandled: () -> Unit = {},
) {
    val viewModel: ProfileEditViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val profileLayout by viewModel.profileLayout.collectAsStateWithLifecycle(initialValue = ProfileLayoutStyle.HYBRID)

    val imageLoader = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ImageLoaderEntryPoint::class.java,
        ).imageLoader()
    }

    val displayName = uiState.publicDisplayName.ifBlank {
        listOf(uiState.firstName, uiState.lastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { uiState.nickname }
    }

    val initial = when {
        displayName.isNotBlank() -> displayName.first().uppercaseChar().toString()
        uiState.goal.isNotBlank() -> uiState.goal.first().uppercaseChar().toString()
        uiState.age.isNotBlank() -> uiState.age.first().toString()
        else -> "Я"
    }

    var showAvatarSheet by remember { mutableStateOf(false) }
    var showGoalsSheet by rememberSaveable { mutableStateOf(false) }
    var showProfileDataSheet by rememberSaveable { mutableStateOf(false) }
    var showDietSheet by rememberSaveable { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showAccentSheet by rememberSaveable { mutableStateOf(false) }
    val accent by viewModel.accentAppearance.collectAsStateWithLifecycle(initialValue = AccentAppearance())
    var showSeasonalSheet by rememberSaveable { mutableStateOf(false) }
    val seasonal by viewModel.seasonalAppearance.collectAsStateWithLifecycle(initialValue = SeasonalAppearance())
    var showPasswordSheet by remember { mutableStateOf(false) }
    var goalsSavePending by rememberSaveable { mutableStateOf(false) }
    var pendingFormSheet by rememberSaveable { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showGuide by remember { mutableStateOf(false) }
    var showSaveSuccessAnim by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showGuide = FeatureGuidePrefs.shouldShow(context, FeatureGuideScreen.Profile)
    }

    LaunchedEffect(uiState.success) {
        if (uiState.success == PROFILE_SAVE_SUCCESS || uiState.success == "Вес сохранён") {
            showSaveSuccessAnim = true
            delay(1800)
            showSaveSuccessAnim = false
            viewModel.dismissSuccess()
        } else {
            showSaveSuccessAnim = false
        }
    }

    LaunchedEffect(uiState.isSaving, uiState.success) {
        if (goalsSavePending && !uiState.isSaving && uiState.success == PROFILE_SAVE_SUCCESS) {
            showGoalsSheet = false
            goalsSavePending = false
        }
        if (pendingFormSheet && !uiState.isSaving && uiState.success == PROFILE_SAVE_SUCCESS) {
            showProfileDataSheet = false
            showDietSheet = false
            pendingFormSheet = false
        }
    }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> uri?.let { viewModel.uploadAvatarFromUri(it) } }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) viewModel.uploadAvatarFromUri(uri)
    }

    val requestCameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) launchCamera(context) { uri ->
            pendingCameraUri = uri
            takePicture.launch(uri)
        }
    }

    val apiServerConfig = remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ApiServerConfigEntryPoint::class.java,
        ).apiServerConfig()
    }
    val avatarUrl = remember(uiState.hasAvatar, uiState.avatarLoadNonce, apiServerConfig.baseUrl()) {
        if (!uiState.hasAvatar) null
        else "${apiServerConfig.avatarBase()}/profile/me/avatar?v=${uiState.avatarLoadNonce}"
    }

    if (showAvatarSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAvatarSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Фото профиля",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                AvatarSheetRow(Icons.Outlined.PhotoLibrary, "Галерея") {
                    showAvatarSheet = false
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                AvatarSheetRow(Icons.Outlined.PhotoCamera, "Сделать фото") {
                    showAvatarSheet = false
                    when {
                        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                            PackageManager.PERMISSION_GRANTED -> {
                            launchCamera(context) { uri ->
                                pendingCameraUri = uri
                                takePicture.launch(uri)
                            }
                        }
                        else -> requestCameraPermission.launch(Manifest.permission.CAMERA)
                    }
                }
                if (uiState.hasAvatar) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    AvatarSheetRow(
                        Icons.Outlined.DeleteOutline,
                        "Удалить фото",
                        iconTint = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.error,
                    ) {
                        showAvatarSheet = false
                        viewModel.deleteAvatar()
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    var page by rememberSaveable { mutableStateOf("home") }
    var weightTab by rememberSaveable { mutableStateOf(0) }
    var weightPeriod by rememberSaveable { mutableStateOf(30) }
    var weightPeriodMenu by remember { mutableStateOf(false) }
    LaunchedEffect(rootRequested) {
        if (rootRequested) {
            page = "home"
            weightPeriodMenu = false
            onRootRequestHandled()
        }
    }
    BackHandler(enabled = page != "home") { page = if (page == "weight") "body" else "home" }
    val avatarEnabled = !uiState.isLoading && !uiState.isUploadingAvatar

    Box(modifier = Modifier.fillMaxSize()) {
        AppScreen(
            scrollable = true,
            scrollStateKey = "profile_$page",
            extraBottomPadding = if (page == "weight") 88.dp else 0.dp,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (page != "home") {
                    IconButton(onClick = { page = if (page == "weight") "body" else "home" }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                } else Spacer(Modifier.size(48.dp))
                Text(when (page) {
                    "body" -> "Показатели здоровья"
                    "weight" -> "Вес"
                    "health" -> "Здоровье"
                    "community" -> "Сообщество"
                    else -> "Профиль"
                }, Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(48.dp))
            }
            if (page == "weight" && weightTab == 1) {
                val end = java.time.LocalDate.now()
                val start = end.minusDays(weightPeriod.toLong() - 1)
                val locale = java.util.Locale.forLanguageTag("ru-RU")
                val format = java.time.format.DateTimeFormatter.ofPattern("d MMMM", locale)
                val startFormat = if (start.year != end.year) java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", locale) else format
                val endFormat = if (start.year != end.year) java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", locale) else format
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier.clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .55f))
                            .clickable { weightPeriodMenu = true }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("${start.format(startFormat)} – ${end.format(endFormat)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Icon(Icons.Filled.KeyboardArrowDown, "Выбрать период", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                if (weightPeriodMenu) {
                    ModalBottomSheet(
                        onDismissRequest = { weightPeriodMenu = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Период", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            Text("Выберите диапазон измерений", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            listOf(Triple(7, "Неделя", "Последние 7 дней"), Triple(30, "Месяц", "Последние 30 дней"), Triple(365, "Год", "Последние 365 дней")).forEach { (days, label, subtitle) ->
                                val selected = weightPeriod == days
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f))
                                    .clickable { weightPeriod = days; weightPeriodMenu = false }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (selected) Icon(Icons.Filled.Check, "Выбрано", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }
            }
            uiState.error?.let { AppMessageBanner(text = it, type = AppMessageType.Error) }
            uiState.success?.takeIf { it != PROFILE_SAVE_SUCCESS && it != "Вес сохранён" }?.let { AppMessageBanner(text = it, type = AppMessageType.Success) }
            when (page) {
                "home" -> {
                    AppCard {
                        ProfileHeroBlock(
                            initial = initial, displayName = displayName, avatarUrl = avatarUrl,
                            imageLoader = imageLoader, age = uiState.age, nickname = uiState.nickname,
                            isUploadingAvatar = uiState.isUploadingAvatar, enabled = avatarEnabled,
                            onAvatarClick = { showAvatarSheet = true },
                            avatarSize = when (profileLayout) {
                                ProfileLayoutStyle.MINIMAL -> 56.dp
                                ProfileLayoutStyle.HYBRID -> 64.dp
                                else -> 92.dp
                            },
                            centered = profileLayout == ProfileLayoutStyle.HEALTH_CENTER,
                            onEdit = { showProfileDataSheet = true },
                        )
                    }
                    if (profileLayout == ProfileLayoutStyle.HEALTH_CENTER) {
                        ProfileBodyStatsCard(heightCm = uiState.height, weightKg = uiState.weight, weightHistory = uiState.weightHistory, weightWeeklyReminder = uiState.weightWeeklyReminder, age = uiState.age, onOpenWeight = { weightTab = 0; page = "weight" })
                        ProfileGoalsStrip(targetSleep = uiState.targetSleep, targetWater = uiState.targetWater, targetSteps = uiState.targetSteps, onEditClick = { showGoalsSheet = true })
                    }
                    ProfileSectionTitle("Моё здоровье")
                    AppCard {
                        ProfileNavLink(Icons.Outlined.FavoriteBorder, "Показатели и история", onClick = { page = "body" }, showDivider = false, grouped = true)
                        ProfileNavLink(Icons.Filled.Tune, "Цели здоровья", onClick = { showGoalsSheet = true }, showDivider = false, grouped = true)
                        ProfileNavLink(Icons.Filled.Restaurant, "Пищевые предпочтения", onClick = { showDietSheet = true }, showDivider = false, grouped = true)
                        ProfileNavLink(Icons.Filled.Medication, "Здоровье и привычки", onClick = { page = "health" }, showDivider = false, grouped = true)
                    }
                    ProfileSectionTitle("Связь и прогресс")
                    AppCard {
                        ProfileNavLink(Icons.Filled.Watch, "Устройства и интеграции", onClick = onOpenIntegrations, showDivider = false, grouped = true)
                        ProfileNavLink(Icons.Filled.Group, "Сообщество", onClick = { page = "community" }, showDivider = false, grouped = true)
                        ProfileNavLink(Icons.Filled.EmojiEvents, "Достижения", onClick = onOpenAchievements, showDivider = false, grouped = true)
                    }
                    ProfileSectionTitle("Персонализация")
                    AppCard {
                        ProfileNavLink(Icons.Filled.Palette, "Оформление", profileLayout.title, onClick = { showThemeSheet = true }, showDivider = false, grouped = true)
                        ProfileNavLink(
                            Icons.Filled.Palette, "Единый акцент", profileAccentLabel(accent),
                            onClick = { showAccentSheet = true },
                            showDivider = false,
                            grouped = true,
                        )
                        ProfileNavLink(
                            Icons.Filled.AutoAwesome, "Праздничное оформление",
                            when {
                                !seasonal.enabled -> "Выключено"
                                !seasonal.hat && !seasonal.garland -> "Украшения скрыты"
                                seasonal.garland -> seasonal.palette.title + " гирлянда"
                                else -> "Праздничные шапки"
                            },
                            onClick = { showSeasonalSheet = true },
                            showDivider = false,
                            grouped = true,
                        )
                        ProfileNavLink(Icons.Filled.Notifications, "Уведомления", onClick = onOpenNotifications, showDivider = false, grouped = true)
                    }
                    ProfileSectionTitle("Безопасность и данные")
                    ProfileAccountGroup(
                        uiState, onOpenDataPrivacy, { showPasswordSheet = true }, onOpenServerConnection,
                        { FeatureGuidePrefs.requestShowAllAgain(context); showGuide = true },
                        { viewModel.logout(onLogout) },
                    )
                }
                "body" -> ProfileBodyStatsCard(heightCm = uiState.height, weightKg = uiState.weight, weightHistory = uiState.weightHistory, weightWeeklyReminder = uiState.weightWeeklyReminder, age = uiState.age, onOpenWeight = { weightTab = 0; page = "weight" })
                "weight" -> ProfileWeightDetail(uiState.weight, uiState.weightHistory, uiState.height, uiState.age, weightTab, { weightTab = it }, weightPeriod)
                "health" -> ProfileHealthTab(uiState, onOpenPills, onOpenCycle)
                "community" -> ProfileCircleTab(onOpenCommunity, onOpenFriends, onOpenClubs)
            }
        }

        if (page == "weight") {
            ProfileWeightAddButton(
                uiState.weight, uiState.isSaving, viewModel::saveWeightMeasurement,
                Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(end = 20.dp, bottom = LocalFloatingNavPadding.current + 20.dp),
                saveConfirmed = uiState.success == PROFILE_SAVE_SUCCESS,
                saveError = uiState.error,
                canRetry = uiState.saveRetryAvailable,
            )
        }

        ProfileGoalsEditSheet(
            visible = showGoalsSheet,
            targetSleep = uiState.targetSleep,
            targetWater = uiState.targetWater,
            targetSteps = uiState.targetSteps,
            isSaving = uiState.isSaving,
            error = uiState.error.takeIf { goalsSavePending },
            canRetry = uiState.saveRetryAvailable,
            onDismiss = { if (!uiState.isSaving) { showGoalsSheet = false; goalsSavePending = false } },
            onSleepChange = viewModel::updateTargetSleep,
            onWaterChange = viewModel::updateTargetWater,
            onStepsChange = viewModel::updateTargetSteps,
            onSave = {
                goalsSavePending = true
                viewModel.saveHealthTargets()
            },
        )

        ProfileFormSheet(
            visible = showProfileDataSheet,
            title = "Основные данные",
            limitHeight = true,
            submitError = uiState.error.takeIf { pendingFormSheet },
            onDismiss = { if (!uiState.isSaving) { showProfileDataSheet = false; pendingFormSheet = false } },
        ) {
            ProfilePersonalDataFields(
                uiState = uiState,
                onFirstNameChange = viewModel::updateFirstName,
                onLastNameChange = viewModel::updateLastName,
                onNicknameChange = viewModel::updateNickname,
                onBirthDateChange = viewModel::updateBirthDate,
                onHeightChange = viewModel::updateHeight,
                onWeightChange = viewModel::updateWeight,
                onSexChange = viewModel::updateSex,
                onIsVegetarianChange = viewModel::updateIsVegetarian,
                onHasAllergiesChange = viewModel::updateHasAllergies,
                onAllergiesTextChange = viewModel::updateAllergiesText,
                onSave = {
                    pendingFormSheet = true
                    viewModel.savePersonalData()
                },
            )
        }

        ProfileFormSheet(
            visible = showDietSheet,
            title = "Пищевые предпочтения",
            submitError = uiState.error.takeIf { pendingFormSheet },
            onDismiss = { if (!uiState.isSaving) { showDietSheet = false; pendingFormSheet = false } },
        ) {
            com.example.healtapp.features.profile.ui.components.ProfileDietFields(
                uiState = uiState,
                onIsVegetarianChange = viewModel::updateIsVegetarian,
                onHasAllergiesChange = viewModel::updateHasAllergies,
                onAllergiesTextChange = viewModel::updateAllergiesText,
                onSave = { pendingFormSheet = true; viewModel.saveDiet() },
            )
        }

        ProfileFormSheet(
            visible = showThemeSheet,
            title = "Оформление",
            subtitle = "Дизайн профиля, тема и навигация",
            onDismiss = { showThemeSheet = false },
            limitHeight = true,
        ) {
            val whiteBar by viewModel.whiteBottomBar.collectAsStateWithLifecycle(initialValue = false)
            val charts by viewModel.charts.collectAsStateWithLifecycle(initialValue = emptyMap())
            ProfileLayoutPicker(selected = profileLayout, onSelected = viewModel::setProfileLayout)
            ProfileThemeSelector(
                charts = charts,
                onChartSelected = viewModel::setChart,
                whiteBar = whiteBar,
                onBarSelected = viewModel::setWhiteBottomBar,
                selected = uiState.themeMode,
                onSelected = viewModel::setThemeMode,
            )
        }

        ProfileFormSheet(
            visible = showAccentSheet,
            title = "Единый акцент",
            onDismiss = { showAccentSheet = false },
            limitHeight = true,
        ) {
            ProfileAccentSelector(
                appearance = accent,
                onEnabled = viewModel::setAccentEnabled,
                onColor = viewModel::setAccentColor,
            )
        }

        ProfileFormSheet(
            visible = showSeasonalSheet,
            title = "Праздничное оформление",
            onDismiss = { showSeasonalSheet = false },
            limitHeight = true,
        ) {
            ProfileSeasonalSelector(
                appearance = seasonal,
                onEnabled = viewModel::setSeasonalEnabled,
                onHat = viewModel::setSeasonalHat,
                onGarland = viewModel::setSeasonalGarland,
                onPalette = viewModel::setSeasonalPalette,
                onMode = viewModel::setSeasonalMode,
            )
        }

        ProfileFormSheet(
            visible = showPasswordSheet,
            title = "Пароль",
            subtitle = "Смена пароля аккаунта",
            onDismiss = { showPasswordSheet = false },
        ) {
            ChangePasswordFormHeader()
            ChangePasswordForm(
                currentPassword = uiState.currentPassword,
                newPassword = uiState.newPassword,
                confirmPassword = uiState.confirmPassword,
                isChanging = uiState.isChangingPassword,
                enabled = !uiState.isLoading && !uiState.isSaving,
                error = uiState.error,
                success = uiState.success?.takeIf { it == "Пароль обновлён" },
                onCurrentChange = viewModel::updateCurrentPassword,
                onNewChange = viewModel::updateNewPassword,
                onConfirmChange = viewModel::updateConfirmPassword,
                onSubmit = viewModel::changeAccountPassword,
            )
        }

        ProfileSaveSuccessOverlay(
            visible = showSaveSuccessAnim,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp),
        )

        FeatureGuideOverlay(
            visible = showGuide,
            pages = FeatureGuideContent.profile,
            sectionLabel = "Профиль",
            onDismiss = {
                FeatureGuidePrefs.markSeen(context, FeatureGuideScreen.Profile)
                showGuide = false
            },
        )
    }
}

@Composable
private fun ProfileSectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun ProfileHealthTab(
    uiState: ProfileEditUiState,
    onOpenPills: () -> Unit,
    onOpenCycle: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ProfileNavLink(
            icon = Icons.Filled.Medication,
            title = "Витамины и таблетки",
            subtitle = "Напоминания о приёме",
            onClick = onOpenPills,
            showDivider = false,
        )
        if (uiState.sex == Constants.Sex.FEMALE) {
            ProfileNavLink(
                icon = Icons.Filled.CalendarMonth,
                title = "Женское здоровье",
                subtitle = "Менструальный календарь и цикл",
                onClick = onOpenCycle,
                showDivider = false,
            )
        }
    }
}

@Composable
private fun ProfileCircleTab(
    onOpenCommunity: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenClubs: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfileNavLink(
                icon = Icons.Filled.DynamicFeed,
                title = "Сообщество",
                subtitle = "Лента постов, истории и реакции",
                onClick = onOpenCommunity,
                showDivider = false,
            )
            ProfileNavLink(
                icon = Icons.Filled.Group,
                title = "Друзья",
                subtitle = "Поиск, заявки и челлендж",
                onClick = onOpenFriends,
                showDivider = false,
            )
            ProfileNavLink(
                icon = Icons.Filled.Groups,
                title = "Каналы",
                subtitle = "Обсуждения, опросы и достижения",
                onClick = onOpenClubs,
                showDivider = false,
            )
    }
}

@Composable
private fun ProfileAccountGroup(
    uiState: ProfileEditUiState,
    onOpenDataPrivacy: () -> Unit,
    onChangePassword: () -> Unit,
    onOpenServerConnection: () -> Unit,
    onShowGuides: () -> Unit,
    onLogout: () -> Unit,
) {
    AppCard {
            ProfileNavLink(
                icon = Icons.Filled.Description,
                title = "Конфиденциальность",
                subtitle = "Политика, разрешения и удаление аккаунта",
                onClick = onOpenDataPrivacy,
                showDivider = false,
                grouped = true,
            )
            ProfileNavLink(
                icon = Icons.Filled.Lock,
                title = "Пароль",
                onClick = onChangePassword,
                showDivider = false,
                grouped = true,
            )
            if (BuildConfig.SERVER_OVERRIDE_ENABLED) {
                ProfileNavLink(
                    icon = Icons.Filled.Cloud,
                    title = "Сервер",
                    subtitle = "Адрес API для локальной разработки",
                    onClick = onOpenServerConnection,
                    showDivider = false,
                    grouped = true,
                )
            }
            ProfileNavLink(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = "Обучение по разделам",
                subtitle = "Показать подсказки снова на всех экранах",
                onClick = onShowGuides,
                showDivider = false,
                grouped = true,
            )
    }

    ProfileLogoutCard(
        enabled = !uiState.isLoading && !uiState.isSaving &&
            !uiState.isUploadingAvatar && !uiState.isChangingPassword,
        onLogout = onLogout,
    )
}

private fun personalSummary(uiState: ProfileEditUiState): String {
    val parts = buildList {
        val name = listOf(uiState.firstName, uiState.lastName).filter { it.isNotBlank() }.joinToString(" ")
        if (name.isNotBlank()) add(name)
        if (uiState.age.isNotBlank()) add("${uiState.age} лет")
        add(dietSummary(uiState))
    }
    return parts.joinToString(" · ").ifBlank { "Имя, тело и питание" }
}

private fun dietSummary(uiState: ProfileEditUiState): String = buildList {
    add(if (uiState.isVegetarian) "Вегетарианство" else "Без ограничений по мясу")
    if (uiState.hasAllergies) add("есть аллергии")
}.joinToString(" · ")

private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.LIGHT -> "Светлая тема"
    ThemeMode.DARK -> "Тёмная тема"
    ThemeMode.SYSTEM -> "Как в системе"
}

private fun launchCamera(context: android.content.Context, onUri: (Uri) -> Unit) {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
    val uri = FileProvider.getUriForFile(
        context,
        "${BuildConfig.APPLICATION_ID}.fileprovider",
        file,
    )
    onUri(uri)
}

@Composable
private fun ProfileCardDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 4.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
    )
}

@Composable
private fun AvatarSheetRow(
    icon: ImageVector,
    label: String,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = contentColor,
        )
    }
}
