package com.example.healtapp.features.meal.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import com.example.healtapp.features.meal.presentation.MealViewModel
import com.example.healtapp.data.preferences.sameFood
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppMessageBanner
import com.example.healtapp.core.ui.components.AppMessageType
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.core.ui.components.SectionHeader
import com.example.healtapp.data.network.dto.meal.FoodCatalogItemDto
import com.example.healtapp.data.network.dto.meal.SavedDishDto
import com.example.healtapp.features.meal.presentation.MealUiState
import com.example.healtapp.features.meal.ui.components.AddCustomFoodSheet
import com.example.healtapp.features.meal.ui.components.FoodMacroCompletionSheet
import com.example.healtapp.features.meal.ui.components.MealFoodCatalogHitRow
import com.example.healtapp.features.meal.ui.components.MealServingPicker
import com.example.healtapp.features.meal.ui.components.MealSheetHeader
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
    var libraryTab by remember { mutableIntStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    var filter by remember { mutableIntStateOf(0) }
    var manual by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf(requestPhoto) }
    val selected = uiState.mealName.isNotBlank() || manual
    val query = uiState.foodSearchQuery.trim()
    val filters = listOf("Все", "Избранное", "Мои продукты")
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
    LaunchedEffect(searching, query, filter, selected) {
        if (searching && !selected && filter == 0 && query.length >= 2) {
            delay(450)
            onSearchDebounced()
        }
    }
    fun back() {
        when {
            uiState.isSaving -> Unit
            selected -> {
                manual = false
                viewModel.clearMealSearchSelection()
            }
            searching -> {
                searching = false
                filter = 0
                viewModel.clearFoodSearch()
            }
            else -> onDismiss()
        }
    }

    Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler { back() }
        val focus = LocalFocusManager.current
        val requester = remember { FocusRequester() }
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::back) { Icon(Icons.Filled.Close, "Назад") }
                    Text(
                        if (searching && !selected) "Поиск продуктов" else "Добавить в $slot",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                if (searching && !selected) FoodTabs(filters, filter) { index ->
                    filter = index
                    onQueryChange(uiState.foodSearchQuery)
                }
                val scroll = rememberScrollState()
                LaunchedEffect(selected, searching, libraryTab, filter, query) { scroll.scrollTo(0) }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (uiState.isFoodSearchLoading || uiState.loadingLibrary) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    uiState.foodSearchError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    uiState.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (selected) {
                        val item = uiState.selectedCatalogItem
                        if (item?.source == "ai_photo") {
                            Text("Оценка по фото приблизительная. Проверьте название, порцию и КБЖУ.")
                        }
                        if (item == null || item.source == "ai_photo") {
                            AppTextField(uiState.mealName, viewModel::updateMealName, "Название")
                        } else {
                            Text(item.name, style = MaterialTheme.typography.titleMedium)
                            Text(item.macroSubtitle(), style = MaterialTheme.typography.bodyMedium)
                        }
                        if (uiState.servingOptions.isNotEmpty()) {
                            MealServingPicker(uiState.servingOptions, uiState.selectedServingIndex, uiState.portionMultiplier,
                                onSelectServing, onMultiplierChange)
                        }
                        if (item == null || item.source == "ai_photo") {
                            AppTextField(uiState.calories, viewModel::updateCalories, "Ккал за порцию")
                            AppTextField(uiState.protein, viewModel::updateProtein, "Белки, г")
                            AppTextField(uiState.fat, viewModel::updateFat, "Жиры, г")
                            AppTextField(uiState.carbs, viewModel::updateCarbs, "Углеводы, г")
                        } else {
                            Text("За порцию: ${uiState.calories.ifBlank { "—" }} ккал")
                            FavoriteButton(item, uiState, viewModel)
                        }
                        if (item?.needsCompletion == true) {
                            AppButton("Дополнить БЖУ", onOpenMacroCompletion, isSecondary = true)
                        }
                        val numbers = listOf(uiState.calories, uiState.protein, uiState.fat, uiState.carbs)
                        val valid = numbers.all { value -> value.isBlank() || value.toFloatOrNull()?.let { it.isFinite() && it >= 0 } == true }
                        if (!valid) Text("Введите неотрицательные числа через точку", color = MaterialTheme.colorScheme.error)
                        AppButton(
                            text = if (uiState.isSaving) "Добавляем…" else "Добавить в $slot",
                            onClick = onAddToDiary,
                            enabled = valid && uiState.mealName.isNotBlank() && (!manual || uiState.calories.isNotBlank()) &&
                                !uiState.isSaving && !uiState.isFoodSearchLoading,
                        )
                    } else {
                        if (uiState.libraryError != null) {
                            TextButton(onClick = viewModel::refreshFoodLibrary) { Text("${uiState.libraryError} · Повторить") }
                        }
                        val items = when {
                            searching && filter == 0 -> uiState.foodSearchResults
                            searching && filter == 1 || !searching && libraryTab == 0 -> uiState.favoriteFoods
                            searching || libraryTab == 1 -> uiState.myFoods
                            else -> emptyList()
                        }.filter { !searching || filter == 0 || it.name.contains(query, true) || it.brand.orEmpty().contains(query, true) }
                        if (searching && query.isEmpty() && filter == 0 && uiState.recentQueries.isNotEmpty()) {
                            SectionHeader("Недавние запросы")
                            uiState.recentQueries.forEach { term -> TextButton(onClick = { onQueryChange(term) }) { Text(term) } }
                        }
                        if (items.isNotEmpty()) SectionHeader(if (searching || uiState.foodSearchResults.isNotEmpty()) "Результаты" else tabs[libraryTab])
                        items.forEach { item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) { MealFoodCatalogHitRow(item) { onSelectFood(item) } }
                                FavoriteButton(item, uiState, viewModel)
                            }
                        }
                        if (searching && filter == 0 && uiState.foodSearchNextOffset != null) {
                            TextButton(
                                onClick = viewModel::loadMoreFoodResults,
                                enabled = !uiState.isFoodSearchLoading,
                            ) {
                                Text(if (uiState.foodSearchError != null) "Повторить загрузку" else "Показать ещё")
                            }
                        }
                        if (items.isEmpty() && !uiState.loadingLibrary && !uiState.isFoodSearchLoading &&
                            !(searching && filter == 0) && (searching || libraryTab != 2)) {
                            Text(if (searching) "Нет совпадений" else if (libraryTab == 0) "Отметьте продукты сердцем в поиске" else "Своих продуктов пока нет")
                        }
                        if (!searching && libraryTab == 0) {
                            val recent = uiState.mealHistory.distinctBy { it.name.lowercase() }.take(8)
                            if (recent.isNotEmpty()) SectionHeader("Недавние продукты")
                            recent.forEach { meal ->
                                AppCard(onClick = { viewModel.selectRecentMeal(meal) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(meal.name, style = MaterialTheme.typography.titleSmall)
                                            Text(meal.calories?.let { "${it.toInt()} ккал за порцию" } ?: "Калорийность не указана",
                                                style = MaterialTheme.typography.bodySmall)
                                        }
                                        Icon(Icons.Filled.Add, "Выбрать")
                                    }
                                }
                            }
                        }
                        if (!searching && libraryTab == 2 || searching && filter == 0 && query.length >= 2 && savedDishes.isNotEmpty()) {
                            SectionHeader("Мои блюда")
                            savedDishes.forEach { dish ->
                                AppCard(onClick = { onSelectSavedDish(dish) }) { Text(dish.name) }
                            }
                            AppButton("Создать или изменить блюдо", onManageDishes, isSecondary = true)
                        } else {
                            AppButton("Создать продукт", onOpenAddCustomFood, isSecondary = true)
                            TextButton(onClick = { viewModel.clearFoodSearch(); manual = true }) { Text("Ввести калории вручную") }
                        }
                    }
                }
                if (!selected && searching) {
                    AppTextField(
                        value = uiState.foodSearchQuery,
                        onValueChange = onQueryChange,
                        label = "Название продукта",
                        leadingIcon = Icons.Filled.Search,
                        imeAction = ImeAction.Search,
                        keyboardActions = KeyboardActions(onSearch = {
                            focus.clearFocus()
                            if (filter == 0) onSearchNow()
                        }),
                        trailingIcon = { IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Filled.Close, "Очистить") } },
                        modifier = Modifier.focusRequester(requester).padding(bottom = 8.dp),
                    )
                    if (filter == 0) {
                        AppButton(
                            text = "Искать в каталоге",
                            onClick = { focus.clearFocus(); onSearchNow() },
                            enabled = uiState.foodSearchQuery.trim().length >= 2 && !uiState.isFoodSearchLoading,
                            isSecondary = true,
                        )
                    }
                    LaunchedEffect(Unit) { requester.requestFocus() }
                } else if (!selected) {
                    FoodTabs(tabs, libraryTab) { libraryTab = it }
                    Row(Modifier.fillMaxWidth()) {
                        listOf("Поиск" to Icons.Filled.Search, "Штрихкод" to Icons.Filled.QrCodeScanner, "Камера" to Icons.Filled.PhotoCamera)
                            .forEachIndexed { index, (title, icon) ->
                                TextButton(modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp),
                                    enabled = !uiState.isFoodSearchLoading, onClick = {
                                        when (index) {
                                            0 -> searching = true
                                            1 -> onOpenBarcode()
                                            else -> camera = true
                                        }
                                    }) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(icon, null)
                                        Text(title, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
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
private fun FoodTabs(labels: List<String>, index: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, label ->
            Column(Modifier.weight(1f)) {
                TextButton(onClick = { onSelect(i) }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(2.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = if (i == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (i == index) HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
