package com.example.healtapp.features.meal.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.healtapp.features.meal.presentation.formatMealNumber
import com.example.healtapp.features.meal.presentation.isValidOptionalMealNumber
import com.example.healtapp.features.meal.presentation.parseMealNumber
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.common.LocaleRu
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppDialogMessage
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.data.network.dto.meal.SavedDishDto
import com.example.healtapp.features.meal.DishIngredientsJson
import com.example.healtapp.features.meal.ui.components.SavedDishApplyDialog
import com.example.healtapp.core.ui.components.CollapsibleAppCard
import com.example.healtapp.core.ui.components.PendingSyncBadge
import com.example.healtapp.core.ui.components.SectionHeader
import com.example.healtapp.data.network.dto.meal.MealCreateRequestDto
import com.example.healtapp.data.network.dto.meal.MealDto
import com.example.healtapp.features.meal.presentation.MealViewModel
import com.example.healtapp.features.meal.ui.components.MealDiaryCalendar
import com.example.healtapp.features.meal.ui.components.MealDiaryRowCompact
import com.example.healtapp.features.meal.ui.components.MealNutritionSummaryCard
import com.example.healtapp.features.meal.ui.components.MealNutritionTargetsSheet
import com.example.healtapp.data.preferences.MealSlotPhotoStore
import com.example.healtapp.features.meal.ui.components.MealSlotSection
import com.example.healtapp.features.social.ui.components.createSocialCameraUri
import androidx.activity.result.PickVisualMediaRequest
import android.net.Uri
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateHeaderRu = DateTimeFormatter.ofPattern("d MMMM yyyy", LocaleRu)

private val mealTypeOrder = listOf(
    "breakfast" to "Завтрак",
    "lunch" to "Обед",
    "snack" to "Перекус",
    "dinner" to "Ужин",
)

private val diarySlotApiTypes = mealTypeOrder.map { it.first }.toSet()
@Composable
fun MealTabContent(
    snackbarHostState: SnackbarHostState,
    onOpenPlanner: () -> Unit = {},
    openFoodCamera: Boolean = false,
    onManageDishes: () -> Unit,
) {
    val accent = com.example.healtapp.core.ui.theme.areaFoodColor()
    val scheme = MaterialTheme.colorScheme
    val onAccent = if (com.example.healtapp.core.ui.theme.isAppDarkTheme())
        androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White
    MaterialTheme(colorScheme = scheme.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = androidx.compose.ui.graphics.lerp(scheme.surface, accent, 0.14f),
        onPrimaryContainer = scheme.onSurface,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = androidx.compose.ui.graphics.lerp(scheme.surface, accent, 0.14f),
        onSecondaryContainer = scheme.onSurface,
    )) {
        MealTabContentBody(snackbarHostState, onOpenPlanner, openFoodCamera, onManageDishes)
    }
}

@Composable
private fun MealTabContentBody(
    snackbarHostState: SnackbarHostState,
    onOpenPlanner: () -> Unit,
    openFoodCamera: Boolean,
    onManageDishes: () -> Unit,
) {
    val water: com.example.healtapp.features.hydration.presentation.HydrationViewModel = hiltViewModel()
    val hydration by water.uiState.collectAsStateWithLifecycle()
    val mealViewModel: MealViewModel = hiltViewModel()
    val mealUiState by mealViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showSearchSheet by remember { mutableStateOf(false) }
    var activeSlotLabel by remember { mutableStateOf("Завтрак") }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var showTargetsSheet by remember { mutableStateOf(false) }
    var savedDishToApply by remember { mutableStateOf<SavedDishDto?>(null) }
    var editTargetCalories by remember { mutableStateOf("") }
    var editTargetProtein by remember { mutableStateOf("") }
    var editTargetFat by remember { mutableStateOf("") }
    var editTargetCarbs by remember { mutableStateOf("") }

    var mealToDelete by remember { mutableStateOf<MealDto?>(null) }
    var mealToEdit by remember { mutableStateOf<MealDto?>(null) }
    var editMealType by remember { mutableStateOf("") }
    var editMealName by remember { mutableStateOf("") }
    var editCal by remember { mutableStateOf("") }
    var editProt by remember { mutableStateOf("") }
    var editFat by remember { mutableStateOf("") }
    var editCarb by remember { mutableStateOf("") }
    var editCaf by remember { mutableStateOf("") }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        showBarcodeScanner = true
    }
    var coverPhotoTargetApi by remember { mutableStateOf<String?>(null) }
    var coverPhotosTick by remember { mutableStateOf(0) }
    var pendingCoverCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showCoverSourceDialog by remember { mutableStateOf(false) }
    val coverGalleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val api = coverPhotoTargetApi
        coverPhotoTargetApi = null
        if (uri != null && api != null) {
            MealSlotPhotoStore.persistFromUri(context, LocalDate.now().toString(), api, uri)
            coverPhotosTick++
        }
    }
    val coverCameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { ok ->
        val api = coverPhotoTargetApi
        val uri = pendingCoverCameraUri
        coverPhotoTargetApi = null
        pendingCoverCameraUri = null
        if (ok && uri != null && api != null) {
            MealSlotPhotoStore.persistFromUri(context, LocalDate.now().toString(), api, uri)
            coverPhotosTick++
        }
    }
    var launchedFoodCamera by remember { mutableStateOf(false) }
    var requestFoodPhoto by remember { mutableStateOf(false) }
    LaunchedEffect(openFoodCamera) {
        if (openFoodCamera && !launchedFoodCamera) {
            launchedFoodCamera = true
            requestFoodPhoto = true
            activeSlotLabel = "Перекус"
            mealViewModel.focusMealSlot("Перекус")
            showSearchSheet = true
        }
    }

    LaunchedEffect(mealUiState.snackMessage) {
        mealUiState.snackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            mealViewModel.clearSnackMessage()
        }
    }

    val todayKey = LocalDate.now().toString()
    val todayMeals = remember(mealUiState.mealHistory) {
        mealUiState.mealHistory
            .filter { it.meal_time.take(10) == todayKey }
            .sortedBy { it.meal_time }
    }
    val pastMeals = remember(mealUiState.mealHistory) {
        mealUiState.mealHistory
            .filter { it.meal_time.take(10) != todayKey }
            .sortedByDescending { it.meal_time }
    }
    val pastByDate = remember(pastMeals) {
        pastMeals.groupBy { it.meal_time.take(10) }.toList().sortedByDescending { it.first }
    }

    val kcalProgress =
        if (mealUiState.caloriesTarget > 0) {
            (mealUiState.dayCaloriesTotal / mealUiState.caloriesTarget.toFloat()).coerceIn(0f, 1.15f)
        } else {
            0f
        }

    MealNutritionTargetsSheet(
        visible = showTargetsSheet,
        targetCalories = editTargetCalories,
        targetProtein = editTargetProtein,
        targetFat = editTargetFat,
        targetCarbs = editTargetCarbs,
        isSaving = mealUiState.isSavingTargets,
        onDismiss = { showTargetsSheet = false },
        onCaloriesChange = { editTargetCalories = it },
        onProteinChange = { editTargetProtein = it },
        onFatChange = { editTargetFat = it },
        onCarbsChange = { editTargetCarbs = it },
        onSave = {
            val cal = editTargetCalories.toIntOrNull()
            val p = editTargetProtein.toFloatOrNull()
            val f = editTargetFat.toFloatOrNull()
            val c = editTargetCarbs.toFloatOrNull()
            when {
                cal == null || cal < 800 -> scope.launch {
                    snackbarHostState.showSnackbar("Укажите калории от 800")
                }
                p == null || p <= 0f -> scope.launch {
                    snackbarHostState.showSnackbar("Укажите цель по белкам")
                }
                f == null || f <= 0f -> scope.launch {
                    snackbarHostState.showSnackbar("Укажите цель по жирам")
                }
                c == null || c <= 0f -> scope.launch {
                    snackbarHostState.showSnackbar("Укажите цель по углеводам")
                }
                else -> {
                    mealViewModel.saveNutritionTargets(cal, p, f, c)
                    showTargetsSheet = false
                }
            }
        },
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PendingSyncBadge(count = mealUiState.pendingSyncCount)

        MealDiaryCalendar(
            meals = mealUiState.mealHistory,
            photoTick = coverPhotosTick,
            target = mealUiState.caloriesTarget,
        )
        MealNutritionSummaryCard(
            caloriesConsumed = mealUiState.dayCaloriesTotal,
            caloriesTarget = mealUiState.caloriesTarget,
            proteinConsumed = mealUiState.dayProteinTotal,
            proteinTarget = mealUiState.targetProteinG,
            fatConsumed = mealUiState.dayFatTotal,
            fatTarget = mealUiState.targetFatG,
            carbsConsumed = mealUiState.dayCarbsTotal,
            carbsTarget = mealUiState.targetCarbsG,
            caffeine = mealUiState.dayCaffeineTotal,
            kcalProgress = kcalProgress,
            targetsHint = mealUiState.nutritionTargetsHint?.takeUnless { it == "Ваши цели из профиля" },
            celebrateToken = mealUiState.progressCelebrateToken,
            onEditTargets = {
                editTargetCalories = mealUiState.caloriesTarget.toString()
                editTargetProtein = "%.0f".format(mealUiState.targetProteinG)
                editTargetFat = "%.0f".format(mealUiState.targetFatG)
                editTargetCarbs = "%.0f".format(mealUiState.targetCarbsG)
                showTargetsSheet = true
            },
        )

        com.example.healtapp.features.hydration.ui.components.NutritionWaterCard(
            state = hydration,
            onChoose = { water.setAmountWheelVisible(true) },
        )
        com.example.healtapp.features.hydration.ui.components.WaterAmountWheelSheet(
            visible = hydration.showAmountWheel,
            saving = hydration.savingWater,
            error = hydration.waterSaveError,
            onDismiss = { water.setAmountWheelVisible(false) },
            onConfirm = water::addWater,
        )
        AppCard(onClick = onOpenPlanner) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Персональный план питания", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Посмотреть меню и список покупок",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SectionHeader(title = "Дневник питания")
        mealTypeOrder.forEach { (apiType, titleRu) ->
                val block = todayMeals.filter { it.meal_type.equals(apiType, ignoreCase = true) }
                val coverUri = remember(todayKey, apiType, coverPhotosTick) {
                    MealSlotPhotoStore.get(context, todayKey, apiType)
                }
                MealSlotSection(
                    titleRu = titleRu,
                    meals = block,
                    timeHint = slotTimeHint(apiType, block),
                    initiallyExpanded = false,
                    coverPhotoUri = coverUri,
                    onPickCoverPhoto = {
                        coverPhotoTargetApi = apiType
                        showCoverSourceDialog = true
                    },
                    onClearCoverPhoto = {
                        MealSlotPhotoStore.clear(context, todayKey, apiType)
                        coverPhotosTick++
                    },
                    onAdd = {
                        activeSlotLabel = titleRu
                        mealViewModel.focusMealSlot(titleRu)
                        showSearchSheet = true
                    },
                    onEdit = { meal ->
                        mealToEdit = meal
                        editMealType = MealViewModel.displayMealTypeFromApi(meal.meal_type)
                        editMealName = meal.name
                        editCal = formatMealNumber(meal.calories)
                        editProt = formatMealNumber(meal.protein_g)
                        editFat = formatMealNumber(meal.fat_g)
                        editCarb = formatMealNumber(meal.carbs_g)
                        editCaf = formatMealNumber(meal.caffeine_mg)
                    },
                    onDelete = { mealToDelete = it },
                )
            }

            val otherToday = todayMeals.filter { meal ->
                meal.meal_type.lowercase() !in diarySlotApiTypes
            }
            if (otherToday.isNotEmpty()) {
                MealSlotSection(
                    titleRu = "Прочее",
                    meals = otherToday,
                    initiallyExpanded = false,
                    onAdd = {
                        activeSlotLabel = "Перекус"
                        mealViewModel.focusMealSlot("Перекус")
                        showSearchSheet = true
                    },
                    onEdit = { meal ->
                        mealToEdit = meal
                        editMealType = MealViewModel.displayMealTypeFromApi(meal.meal_type)
                        editMealName = meal.name
                        editCal = formatMealNumber(meal.calories)
                        editProt = formatMealNumber(meal.protein_g)
                        editFat = formatMealNumber(meal.fat_g)
                        editCarb = formatMealNumber(meal.carbs_g)
                        editCaf = formatMealNumber(meal.caffeine_mg)
                    },
                    onDelete = { mealToDelete = it },
                )
            }

        if (pastMeals.isNotEmpty()) {
            CollapsibleAppCard(
                title = "Ранее",
                subtitle = "${pastMeals.size} записей",
                initiallyExpanded = false,
            ) {
                pastByDate.forEach { (dateKey, meals) ->
                    val header = runCatching {
                        LocalDate.parse(dateKey).format(dateHeaderRu)
                    }.getOrDefault(dateKey)
                    SectionHeader(title = header)
                    meals.forEach { meal ->
                        MealDiaryRowCompact(
                            meal = meal,
                            onEdit = {
                                mealToEdit = meal
                                editMealType = MealViewModel.displayMealTypeFromApi(meal.meal_type)
                                editMealName = meal.name
                                editCal = formatMealNumber(meal.calories)
                                editProt = formatMealNumber(meal.protein_g)
                                editFat = formatMealNumber(meal.fat_g)
                                editCarb = formatMealNumber(meal.carbs_g)
                                editCaf = formatMealNumber(meal.caffeine_mg)
                            },
                            onDelete = { mealToDelete = meal },
                        )
                    }
                }
            }
        }
    }

    val matchingSavedDishes = remember(mealUiState.foodSearchQuery, mealUiState.savedDishes) {
        val q = mealUiState.foodSearchQuery.trim()
        if (q.length < 2) mealUiState.savedDishes
        else mealViewModel.filteredSavedDishes(q)
    }

    MealSearchSheet(
        visible = showSearchSheet,
        mealSlotLabel = activeSlotLabel,
        viewModel = mealViewModel,
        requestPhoto = requestFoodPhoto,
        onPhotoHandled = { requestFoodPhoto = false },
        onManageDishes = {
            showSearchSheet = false
            mealViewModel.clearFoodSearch()
            onManageDishes()
        },
        uiState = mealUiState,
        savedDishes = matchingSavedDishes,
        onDismiss = {
            showSearchSheet = false
            mealViewModel.clearMealSearchSelection()
            mealViewModel.clearFoodSearch()
        },
        onQueryChange = mealViewModel::updateFoodSearchQuery,
        onSearchDebounced = mealViewModel::searchFoodByNameDebounced,
        onSearchNow = mealViewModel::searchFoodByNameNow,
        onSelectFood = mealViewModel::applyFoodFromSearch,
        onSelectSavedDish = { dish ->
            savedDishToApply = dish
            mealViewModel.clearMealSearchSelection()
        },
        onOpenBarcode = {
            if (hasCameraPermission(context)) {
                showBarcodeScanner = true
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        },
        onOpenAddCustomFood = mealViewModel::openAddCustomFoodSheet,
        onOpenMacroCompletion = mealViewModel::openMacroCompletionSheet,
        onSelectServing = mealViewModel::selectServing,
        onMultiplierChange = mealViewModel::updatePortionMultiplier,
        onAddToDiary = {
            mealViewModel.addSelectedFoodToDiary {
                showSearchSheet = false
            }
        },
        onDismissMacroCompletion = mealViewModel::dismissMacroCompletionSheet,
        onMacroProteinChange = mealViewModel::updateMacroCompletionProtein,
        onMacroFatChange = mealViewModel::updateMacroCompletionFat,
        onMacroCarbsChange = mealViewModel::updateMacroCompletionCarbs,
        onSaveMacroCompletion = mealViewModel::saveMacroCompletion,
        onDismissAddCustomFood = mealViewModel::dismissAddCustomFoodSheet,
        onSaveCustomFood = { name, barcode, brand, cal, pro, fat, carb, photo ->
            mealViewModel.saveCustomFood(name, barcode, brand, cal, pro, fat, carb, photo)
        },
    )

    BarcodeScannerSheet(
        visible = showBarcodeScanner,
        onDismiss = { showBarcodeScanner = false },
        onBarcode = { code ->
            mealViewModel.clearFoodSearch()
            mealViewModel.searchFoodByBarcode(code)
            showBarcodeScanner = false
        },
    )

    if (showCoverSourceDialog) {
        AlertDialog(
            onDismissRequest = {
                showCoverSourceDialog = false
                coverPhotoTargetApi = null
            },
            title = { Text("Фото приёма пищи") },
            text = { Text("Добавьте обложку к завтраку, обеду или ужину — как к тренировке.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCoverSourceDialog = false
                        coverGalleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                ) { Text("Галерея") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCoverSourceDialog = false
                        val uri = createSocialCameraUri(context, "meal_cover")
                        pendingCoverCameraUri = uri
                        coverCameraLauncher.launch(uri)
                    },
                ) { Text("Камера") }
            },
        )
    }

    mealToDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { mealToDelete = null },
            title = { Text("Удалить приём пищи?") },
            text = {
                AppDialogMessage(
                    warning = UserFacingMessages.DELETE_RECORD_WARNING,
                    body = m.name,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        mealViewModel.deleteMeal(m.id)
                        mealToDelete = null
                    },
                ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { mealToDelete = null }) { Text("Отмена") }
            },
        )
    }

    mealToEdit?.let { m ->
        val saving = mealUiState.isSaving
        val valid = listOf(editCal, editProt, editFat, editCarb, editCaf).all(::isValidOptionalMealNumber)
        val dismissEdit: () -> Unit = { if (!saving) mealToEdit = null }
        Dialog(
            onDismissRequest = dismissEdit,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
                    Text("Редактировать приём пищи", style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(vertical = 12.dp))
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppTextField(editMealType, { editMealType = it }, label = "Тип", enabled = !saving)
                        AppTextField(editMealName, { editMealName = it }, label = "Название", enabled = !saving)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextField(editCal, { editCal = it }, label = "Ккал", keyboardType = KeyboardType.Decimal,
                                enabled = !saving, modifier = Modifier.weight(1f))
                            AppTextField(editProt, { editProt = it }, label = "Белки, г", keyboardType = KeyboardType.Decimal,
                                enabled = !saving, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextField(editFat, { editFat = it }, label = "Жиры, г", keyboardType = KeyboardType.Decimal,
                                enabled = !saving, modifier = Modifier.weight(1f))
                            AppTextField(editCarb, { editCarb = it }, label = "Углеводы, г", keyboardType = KeyboardType.Decimal,
                                enabled = !saving, modifier = Modifier.weight(1f))
                        }
                        AppTextField(editCaf, { editCaf = it }, label = "Кофеин, мг (необязательно)",
                            keyboardType = KeyboardType.Decimal, enabled = !saving)
                        if (!valid) Text("Введите неотрицательные числа. Можно использовать запятую.",
                            color = MaterialTheme.colorScheme.error)
                        mealUiState.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppButton("Отмена", dismissEdit, enabled = !saving, isSecondary = true, modifier = Modifier.weight(1f))
                        AppButton(
                            text = if (saving) "Сохраняем…" else "Сохранить",
                            enabled = valid && !saving,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val req = MealCreateRequestDto(
                                    meal_type = MealViewModel.apiMealTypeFromDisplay(
                                        editMealType.ifBlank { MealViewModel.displayMealTypeFromApi(m.meal_type) },
                                    ),
                                    name = editMealName.trim().ifBlank { m.name },
                                    calories = parseMealNumber(editCal),
                                    protein_g = parseMealNumber(editProt),
                                    fat_g = parseMealNumber(editFat),
                                    carbs_g = parseMealNumber(editCarb),
                                    fiber_g = m.fiber_g,
                                    sugar_g = m.sugar_g,
                                    caffeine_mg = parseMealNumber(editCaf),
                                    water_ml = m.water_ml,
                                    portion_g = m.portion_g,
                                    glycemic_load = m.glycemic_load,
                                    meal_category = m.meal_category,
                                    minutes_before_sleep = m.minutes_before_sleep,
                                    is_late_meal = m.is_late_meal,
                                    meal_time = m.meal_time,
                                    notes = m.notes,
                                    source = m.source,
                                )
                                mealViewModel.updateMealRecord(m.id, req) { mealToEdit = null }
                            },
                        )
                    }
                }
            }
        }
    }

    savedDishToApply?.let { dish ->
        val templates = DishIngredientsJson.decode(dish.notes)
        if (templates.isNotEmpty()) {
            SavedDishApplyDialog(
                dishName = dish.name,
                initialIngredients = templates,
                mealSlotLabel = activeSlotLabel,
                onDismiss = { savedDishToApply = null },
                onConfirm = { adjusted, _ ->
                    mealViewModel.addSavedDishToDiaryFromIngredients(dish.name, activeSlotLabel, adjusted) {
                        savedDishToApply = null
                        showSearchSheet = false
                    }
                },
            )
        }
    }
}

private fun slotTimeHint(apiType: String, meals: List<MealDto>): String {
    meals.firstOrNull()?.meal_time?.let { raw ->
        val clock = raw.substringAfter('T', missingDelimiterValue = "").take(5)
        if (clock.length == 5) return clock
    }
    return ""
}
