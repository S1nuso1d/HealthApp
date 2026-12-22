package com.example.healtapp.features.meal.ui

import androidx.activity.compose.BackHandler
import com.example.healtapp.features.meal.presentation.isFoodProviderUnavailable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.example.healtapp.features.meal.presentation.isValidOptionalMealNumber
import com.example.healtapp.features.meal.presentation.mealPortionInput
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import com.example.healtapp.features.meal.presentation.MealViewModel
import com.example.healtapp.data.preferences.sameFood
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.BrandedFilterChipRow
import com.example.healtapp.core.ui.components.AppMessageBanner
import com.example.healtapp.core.ui.components.AppMessageType
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.core.ui.components.SectionHeader
import com.example.healtapp.core.ui.theme.accentContainerOr
import com.example.healtapp.core.ui.theme.onAccentContainerOr
import com.example.healtapp.data.network.dto.meal.FoodCatalogItemDto
import com.example.healtapp.data.network.dto.meal.SavedDishDto
import com.example.healtapp.features.meal.presentation.MealUiState
import com.example.healtapp.features.meal.ui.components.AddCustomFoodSheet
import com.example.healtapp.features.meal.ui.components.FoodMacroCompletionSheet
import com.example.healtapp.features.meal.ui.components.MealFoodCatalogHitRow
import com.example.healtapp.features.meal.ui.components.MealServingPicker
import com.example.healtapp.features.meal.ui.components.MealSheetHeader
import com.example.healtapp.features.meal.ui.components.MealLibraryRow
import java.io.File
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealSearchSheet(
    visible: Boolean,
    mealSlotLabel: String,
    viewModel: MealViewModel,
    requestPhoto: Boolean,
    onPhotoHandled: () -> Unit,
    onManageDishes: () -> Unit,
    uiState: MealUiState,
    savedDishes: List<SavedDishDto> = emptyList(),
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearchDebounced: () -> Unit,
    onSearchNow: () -> Unit,
    onSelectFood: (FoodCatalogItemDto) -> Unit,
    onSelectSavedDish: (SavedDishDto) -> Unit = {},
    onOpenBarcode: () -> Unit,
    onOpenAddCustomFood: () -> Unit = {},
    onOpenMacroCompletion: () -> Unit = {},
    onSelectServing: (Int) -> Unit,
    onMultiplierChange: (Float) -> Unit,
    onAddToDiary: () -> Unit,
    onDismissMacroCompletion: () -> Unit = {},
    onMacroProteinChange: (String) -> Unit = {},
    onMacroFatChange: (String) -> Unit = {},
    onMacroCarbsChange: (String) -> Unit = {},
    onSaveMacroCompletion: () -> Unit = {},
    onDismissAddCustomFood: () -> Unit = {},
    onSaveCustomFood: (
        name: String,
        barcode: String?,
        brand: String?,
        calories100g: Float?,
        proteinG100g: Float?,
        fatG100g: Float?,
        carbsG100g: Float?,
        photoFile: File?,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
) {
    if (!visible) return
    var libraryTab by remember { mutableIntStateOf(-1) }
    var searching by remember { mutableStateOf(false) }
    var focusSearch by remember { mutableStateOf(false) }
    val browseScroll = rememberScrollState()
    val portionScroll = rememberScrollState()
    val retryAt = uiState.foodSearchRetryAtMillis
    var retryReady by remember(retryAt) {
        mutableStateOf(retryAt <= android.os.SystemClock.elapsedRealtime())
    }
    LaunchedEffect(retryAt) {
        delay((retryAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L))
        retryReady = true
    }
    var manual by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf(requestPhoto) }
    val selected = uiState.mealName.isNotBlank() || manual
    val query = uiState.foodSearchQuery.trim()
    val tabs = listOf("Избранное", "Мои продукты", "Мои блюда")
    val slot = when (mealSlotLabel) {
        "Перекус" -> "перекус"
        else -> mealSlotLabel.lowercase()
    }

    LaunchedEffect(requestPhoto) {
        if (requestPhoto) {
            camera = true
            onPhotoHandled()
        }
    }
    LaunchedEffect(searching, query) {
        if (searching && query.length >= 2) {
            delay(450)
            onSearchDebounced()
        }
    }
    LaunchedEffect(searching, libraryTab, query) { browseScroll.scrollTo(0) }
    LaunchedEffect(selected) { if (selected) portionScroll.scrollTo(0) }
    val providerUnavailable = isFoodProviderUnavailable(uiState.foodSearchRemoteStatus)
    fun back() {
        when {
            uiState.isSaving -> Unit
            selected -> {
                manual = false
                viewModel.clearMealSearchSelection()
            }
            searching -> {
                searching = false
                viewModel.clearFoodSearch()
            }
            libraryTab >= 0 -> libraryTab = -1
            else -> onDismiss()
        }
    }

    Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler { back() }
        val focus = LocalFocusManager.current
        val requester = remember { FocusRequester() }
        val item = uiState.selectedCatalogItem
        val serving = uiState.servingOptions.getOrNull(uiState.selectedServingIndex)
        val portionInput = serving?.let { mealPortionInput(it.description, it.metricGrams) }
        var rawPortion by rememberSaveable(item?.id, item?.barcode, uiState.mealName, serving) {
            mutableStateOf(portionInput?.display(uiState.portionMultiplier).orEmpty())
        }
        val multiplier = portionInput?.multiplier(rawPortion)
        val portionValid = portionInput == null || multiplier != null
        LaunchedEffect(uiState.portionMultiplier) {
            if (portionInput != null && multiplier != null &&
                kotlin.math.abs(multiplier - uiState.portionMultiplier) > 0.00001f
            ) rawPortion = portionInput.display(uiState.portionMultiplier)
        }
        val validMealNumbers = listOf(uiState.calories, uiState.protein, uiState.fat, uiState.carbs)
            .all(::isValidOptionalMealNumber)
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
                MealSheetHeader(
                    title = when {
                        selected -> "Добавить в $slot"
                        searching -> "Поиск продуктов"
                        libraryTab in tabs.indices -> tabs[libraryTab]
                        else -> "Добавить в $slot"
                    },
                    onDismiss = ::back,
                    backEnabled = !uiState.isSaving,
                )
                if (!selected && searching) {
                    AppTextField(
                        value = uiState.foodSearchQuery,
                        onValueChange = onQueryChange,
                        label = "Название продукта",
                        leadingIcon = Icons.Filled.Search,
                        imeAction = ImeAction.Search,
                        keyboardActions = KeyboardActions(onSearch = {
                            focus.clearFocus()
                            onSearchNow()
                        }),
                        trailingIcon = { IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Filled.Close, "Очистить") } },
                        modifier = Modifier.focusRequester(requester).padding(bottom = 8.dp),
                    )
                    if (!providerUnavailable) AppButton(
                        text = "Искать во внешнем каталоге",
                        onClick = { focus.clearFocus(); onSearchNow() },
                        enabled = query.length >= 2 && !uiState.isFoodSearchLoading && retryReady,
                        isSecondary = true,
                    )
                    LaunchedEffect(focusSearch) {
                        if (focusSearch) {
                            requester.requestFocus()
                            focusSearch = false
                        }
                    }
                }
                val scroll = if (selected) portionScroll else browseScroll
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (uiState.isFoodSearchLoading || uiState.loadingLibrary) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    if (searching && !selected && providerUnavailable) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (uiState.foodSearchRemoteStatus == "rate_limited" && !retryReady)
                                    "Лимит внешнего поиска. Повтори через минуту."
                                else "Внешний каталог временно недоступен.",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                enabled = retryReady && !uiState.isFoodSearchLoading,
                                onClick = {
                                    if (uiState.foodSearchNextOffset != null) viewModel.loadMoreFoodResults()
                                    else onSearchNow()
                                },
                            ) { Text("Повторить") }
                        }
                    } else {
                        uiState.foodSearchError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                    uiState.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (selected) {
                        if (item?.source == "ai_photo") {
                            Text("Оценка по фото приблизительная. Проверьте название, порцию и КБЖУ.")
                        }
                        if (item == null || item.source == "ai_photo") {
                            AppTextField(uiState.mealName, viewModel::updateMealName, "Название")
                        } else {
                            AppCard(animateEnter = false) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                                        Text(item.macroSubtitle(), style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    FavoriteButton(item, uiState, viewModel)
                                }
                            }
                        }
                        if (uiState.servingOptions.isNotEmpty()) {
                            MealServingPicker(
                                servings = uiState.servingOptions,
                                selectedIndex = uiState.selectedServingIndex,
                                portionInput = portionInput,
                                amount = rawPortion,
                                isError = !portionValid,
                                enabled = !uiState.isSaving && !uiState.isFoodSearchLoading,
                                onSelectServing = onSelectServing,
                                onAmountChange = { value ->
                                    rawPortion = value
                                    portionInput?.multiplier(value)?.let(onMultiplierChange)
                                },
                            )
                        }
                        if (item == null || item.source == "ai_photo") {
                            AppTextField(uiState.calories, viewModel::updateCalories, "Ккал за порцию", keyboardType = KeyboardType.Decimal)
                            AppTextField(uiState.protein, viewModel::updateProtein, "Белки, г", keyboardType = KeyboardType.Decimal)
                            AppTextField(uiState.fat, viewModel::updateFat, "Жиры, г", keyboardType = KeyboardType.Decimal)
                            AppTextField(uiState.carbs, viewModel::updateCarbs, "Углеводы, г", keyboardType = KeyboardType.Decimal)
                        } else if (portionValid) {
                            AppCard(animateEnter = false) {
                                Text("На эту порцию", style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${uiState.calories.ifBlank { "—" }} ккал", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Б ${uiState.protein.ifBlank { "—" }} · Ж ${uiState.fat.ifBlank { "—" }} · У ${uiState.carbs.ifBlank { "—" }} г",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        if (item?.needsCompletion == true) {
                            AppButton("Дополнить БЖУ", onOpenMacroCompletion, isSecondary = true)
                        }
                        if (!validMealNumbers) Text("Введите неотрицательные числа. Можно использовать запятую.", color = MaterialTheme.colorScheme.error)
                    } else {
                        if (uiState.libraryError != null) {
                            TextButton(onClick = viewModel::refreshFoodLibrary) { Text("${uiState.libraryError} · Повторить") }
                        }
                        val items = when {
                            searching -> uiState.foodSearchResults
                            libraryTab == 0 -> uiState.favoriteFoods
                            libraryTab == 1 -> uiState.myFoods
                            else -> emptyList()
                        }
                        if (searching && query.isEmpty() && uiState.recentQueries.isNotEmpty()) {
                            SectionHeader("Недавние запросы")
                            BrandedFilterChipRow(
                                items = uiState.recentQueries,
                                selected = "",
                                onSelect = { term ->
                                    onQueryChange(term)
                                    focus.clearFocus()
                                    onSearchNow()
                                },
                            )
                        }
                        if (items.isNotEmpty()) {
                            if (searching) SectionHeader(
                                if (uiState.foodSearchRemoteStatus == "local_only") "В локальном каталоге: ${items.size}"
                                else "Результаты поиска",
                            )
                            if (searching && uiState.foodSearchRemoteStatus == "local_only") {
                                Text("Чтобы искать среди большего числа продуктов, откройте внешний каталог.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (items.isNotEmpty()) AppCard(animateEnter = false, quiet = true, contentPadding = PaddingValues(0.dp)) {
                            items.forEachIndexed { index, item ->
                                if (index > 0) HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                                MealFoodCatalogHitRow(item) { focus.clearFocus(); onSelectFood(item) }
                            }
                        }
                        if (searching && !providerUnavailable && uiState.foodSearchNextOffset != null) {
                            TextButton(
                                onClick = viewModel::loadMoreFoodResults,
                                enabled = !uiState.isFoodSearchLoading,
                            ) {
                                Text(if (uiState.foodSearchError != null) "Повторить загрузку" else "Показать ещё")
                            }
                        }
                        if (items.isEmpty() && !searching && libraryTab in 0..1 &&
                            !uiState.loadingLibrary && !uiState.isFoodSearchLoading && uiState.libraryError == null) {
                            Text(if (libraryTab == 0) "Избранное пока пусто" else "Своих продуктов пока нет")
                        }
                        if (!searching && libraryTab == -1) {
                            val recent = uiState.mealHistory.distinctBy { it.name.lowercase() }.take(8)
                            if (recent.isNotEmpty()) SectionHeader("Недавние продукты")
                            if (recent.isNotEmpty()) AppCard(animateEnter = false, quiet = true, contentPadding = PaddingValues(0.dp)) {
                                recent.forEachIndexed { index, meal ->
                                    if (index > 0) HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                                    MealLibraryRow(
                                        title = meal.name,
                                        subtitle = meal.calories?.let { "${it.toInt()} ккал за порцию" } ?: "Калорийность не указана",
                                        icon = Icons.Filled.Restaurant,
                                        onClick = { viewModel.selectRecentMeal(meal) },
                                    )
                                }
                            }
                        }
                        if (!searching && libraryTab == 2) {
                            if (savedDishes.isEmpty()) {
                                Text("Своих блюд пока нет", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else AppCard(animateEnter = false, quiet = true, contentPadding = PaddingValues(0.dp)) {
                                savedDishes.forEachIndexed { index, dish ->
                                    if (index > 0) HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                                    MealLibraryRow(dish.name, null, Icons.Filled.MenuBook, { onSelectSavedDish(dish) })
                                }
                            }
                            TextButton(onClick = onManageDishes) { Text("Управлять блюдами") }
                        } else {
                            AppButton("Создать продукт", onOpenAddCustomFood, isSecondary = true)
                            TextButton(onClick = { viewModel.clearFoodSearch(); manual = true }) { Text("Ввести калории вручную") }
                        }
                    }
                }
                if (selected) {
                    AppButton(
                        text = if (uiState.isSaving) "Добавляем…" else "Добавить в $slot",
                        onClick = {
                            val currentAmount = portionInput?.multiplier(rawPortion)
                            if (portionInput == null || currentAmount != null) {
                                currentAmount?.takeIf { it != uiState.portionMultiplier }?.let(onMultiplierChange)
                                focus.clearFocus()
                                onAddToDiary()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
                        enabled = validMealNumbers && portionValid && uiState.mealName.isNotBlank() && (!manual || uiState.calories.isNotBlank()) &&
                            !uiState.isSaving && !uiState.isFoodSearchLoading,
                    )
                } else if (!searching) {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FoodTabs(tabs, libraryTab) { index -> libraryTab = if (libraryTab == index) -1 else index }
                        FoodEntryMethods(
                            enabled = !uiState.isFoodSearchLoading,
                            onSearch = { focusSearch = true; searching = true },
                            onBarcode = onOpenBarcode,
                            onCamera = { camera = true },
                        )
                    }
                }
            }
        }
        if (camera) MealPhotoPrompt(onDismiss = { camera = false }, onPhoto = viewModel::recognizeFoodFromPhoto)
    }

    FoodMacroCompletionSheet(
        visible = uiState.showMacroCompletionSheet,
        uiState = uiState,
        onDismiss = onDismissMacroCompletion,
        onProteinChange = onMacroProteinChange,
        onFatChange = onMacroFatChange,
        onCarbsChange = onMacroCarbsChange,
        onSave = onSaveMacroCompletion,
    )

    AddCustomFoodSheet(
        visible = uiState.showAddCustomFoodSheet,
        uiState = uiState,
        onDismiss = onDismissAddCustomFood,
        onSave = onSaveCustomFood,
    )
}

@Composable
private fun FavoriteButton(item: FoodCatalogItemDto, state: MealUiState, viewModel: MealViewModel) {
    val favorite = state.favoriteFoods.any { it.sameFood(item) }
    IconButton(onClick = { viewModel.toggleFavorite(item) }, enabled = !state.loadingLibrary && state.libraryError != "Избранное недоступно") {
        Icon(if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            if (favorite) "Убрать из избранного" else "В избранное")
    }
}

@Composable
private fun FoodEntryMethods(
    enabled: Boolean,
    onSearch: () -> Unit,
    onBarcode: () -> Unit,
    onCamera: () -> Unit,
) {
    val methods = listOf(
        Triple("Поиск", Icons.Filled.Search, onSearch),
        Triple("Штрихкод", Icons.Filled.QrCodeScanner, onBarcode),
        Triple("Камера", Icons.Filled.PhotoCamera, onCamera),
    )
    val scheme = MaterialTheme.colorScheme
    val iconBackground = if (enabled) accentContainerOr(scheme.surfaceVariant) else scheme.surfaceVariant
    val iconColor = if (enabled) onAccentContainerOr(scheme.onSurfaceVariant)
        else scheme.onSurface.copy(alpha = 0.38f)
    AppCard(modifier = Modifier.fillMaxWidth(), animateEnter = false, quiet = true,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            methods.forEach { (title, icon, action) ->
                TextButton(
                    onClick = action,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = iconBackground,
                            contentColor = iconColor,
                        ) {
                            Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null) }
                        }
                        Text(title, style = MaterialTheme.typography.labelMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodTabs(labels: List<String>, index: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val selectedBackground = accentContainerOr(scheme.surfaceVariant)
    val selectedText = onAccentContainerOr(scheme.onSurface)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.forEachIndexed { i, label ->
                val selected = i == index
                Surface(
                    onClick = { onSelect(i) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        .semantics { this.selected = selected; role = Role.Tab },
                    shape = CircleShape,
                    color = if (selected) selectedBackground else scheme.surface,
                ) {
                    Box(Modifier.padding(horizontal = 4.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            color = if (selected) selectedText else scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
