package com.example.healtapp.features.meal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.EmptyStateCard
import com.example.healtapp.core.ui.components.SectionHeader
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.core.ui.theme.heroBlockGradient
import com.example.healtapp.core.ui.theme.heroContentColor
import com.example.healtapp.data.network.dto.meal.SavedDishDto
import com.example.healtapp.features.meal.DishIngredient
import com.example.healtapp.features.meal.DishIngredientsJson
import com.example.healtapp.features.meal.DishIngredientsPayload
import com.example.healtapp.features.meal.presentation.MealViewModel
import com.example.healtapp.features.meal.ui.components.DishBuilderSheet
import com.example.healtapp.features.meal.ui.components.MealSheetHeader
import com.example.healtapp.features.meal.ui.components.MealLibraryRow
import java.time.LocalDate
import com.example.healtapp.features.meal.ui.components.SavedDishApplyDialog

@Composable
fun MyDishesTab(
    snackbarHostState: SnackbarHostState,
    diaryDate: LocalDate,
    mealSlotLabel: String,
    onBack: () -> Unit,
) {
    val viewModel: MealViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showBuilder by remember { mutableStateOf(false) }
    var editingDishId by remember { mutableStateOf<Int?>(null) }
    var dishName by remember { mutableStateOf("") }
    var builderIngredients by remember { mutableStateOf<List<DishIngredient>>(emptyList()) }
    var savedDishToApply by remember { mutableStateOf<SavedDishDto?>(null) }
    var dishToDelete by remember { mutableStateOf<SavedDishDto?>(null) }

    LaunchedEffect(uiState.snackMessage) {
        uiState.snackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackMessage()
        }
    }

    fun openBuilder(dish: SavedDishDto? = null) {
        dishName = dish?.name.orEmpty()
        builderIngredients = DishIngredientsJson.decode(dish?.notes)
        editingDishId = dish?.id
        viewModel.clearMealSearchSelection()
        viewModel.updateFoodSearchQuery("")
        showBuilder = true
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MealSheetHeader(
            title = "Мои блюда",
            onDismiss = onBack,
            trailing = { IconButton(onClick = { openBuilder() }) {
                Icon(Icons.Filled.Add, contentDescription = "Новое блюдо")
            } },
        )
        if (uiState.savedDishes.isEmpty()) {
            Text(
                if (uiState.isLoading) "Загружаем блюда…" else "Здесь появятся ваши блюда.",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            AppCard(animateEnter = false, quiet = true, contentPadding = PaddingValues(0.dp)) {
                uiState.savedDishes.forEachIndexed { index, dish ->
                    if (index > 0) HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                    SavedDishListCard(
                        dish = dish,
                        onAddToDiary = { savedDishToApply = dish },
                        onEdit = { openBuilder(dish) },
                        onDuplicate = { viewModel.duplicateSavedDish(dish) },
                        onDelete = { dishToDelete = dish },
                    )
                }
            }
        }
    }

    dishToDelete?.let { dish ->
        AlertDialog(
            onDismissRequest = { dishToDelete = null },
            title = { Text("Удалить блюдо?") },
            text = { Text(dish.name) },
            dismissButton = { TextButton(onClick = { dishToDelete = null }) { Text("Отмена") } },
            confirmButton = { TextButton(onClick = {
                dishToDelete = null
                viewModel.deleteSavedDish(dish.id)
            }) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
        )
    }

    savedDishToApply?.let { dish ->
        val ings = DishIngredientsJson.decode(dish.notes)
        SavedDishApplyDialog(
            dishName = dish.name,
            initialIngredients = ings,
            mealSlotLabel = mealSlotLabel,
            onDismiss = { savedDishToApply = null },
            onConfirm = { cleaned, slot ->
                viewModel.addSavedDishToDiaryFromIngredients(dish.name, slot, cleaned, date = diaryDate) {
                    savedDishToApply = null
                }
            },
        )
    }

    DishBuilderSheet(
        visible = showBuilder,
        uiState = uiState,
        ingredients = builderIngredients,
        dishName = dishName,
        isEditing = editingDishId != null,
        onDismiss = { showBuilder = false },
        onDishNameChange = { dishName = it },
        onIngredientsChange = { builderIngredients = it },
        onQueryChange = viewModel::updateFoodSearchQuery,
        onSearchDebounced = viewModel::searchFoodByNameDebounced,
        onSearchNow = viewModel::searchFoodByNameNow,
        onLoadMore = viewModel::loadMoreFoodResults,
        onFetchFood = viewModel::fetchIngredientTemplate,
        onBarcodeLookup = { code, onFound ->
            viewModel.searchBarcodeForDishTemplate(code, onFound)
        },
        onSave = {
            val name = dishName.trim().ifBlank { "Моё блюдо" }
            if (builderIngredients.isEmpty()) return@DishBuilderSheet
            if (editingDishId != null) {
                viewModel.updateDishWithIngredients(editingDishId!!, name, null, builderIngredients)
            } else {
                viewModel.saveDishWithIngredients(name, null, builderIngredients)
            }
            showBuilder = false
            dishName = ""
            builderIngredients = emptyList()
            editingDishId = null
        },
    )
}

@Composable
private fun SavedDishListCard(
    dish: SavedDishDto,
    onAddToDiary: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val ingredients = remember(dish.notes) { DishIngredientsJson.decode(dish.notes) }
    val per100 = ingredients.any { it.isTemplate }
    val ref = if (per100) DishIngredientsPayload(ingredients).referencePer100g()
        else DishIngredientsPayload(ingredients).totals()
    val kcal = ref.calories.takeIf { it > 0f } ?: dish.calories.takeUnless { per100 }
    val protein = ref.protein.takeIf { it > 0f } ?: dish.protein_g.takeUnless { per100 }
    val fat = ref.fat.takeIf { it > 0f } ?: dish.fat_g.takeUnless { per100 }
    val carbs = ref.carbs.takeIf { it > 0f } ?: dish.carbs_g.takeUnless { per100 }
    val subtitle = if (listOf(kcal, protein, fat, carbs).any { it != null }) {
        val scope = if (per100) " / 100 г" else ""
        "${kcal?.toInt() ?: "—"} ккал$scope · Б ${protein?.toInt() ?: "—"} · Ж ${fat?.toInt() ?: "—"} · У ${carbs?.toInt() ?: "—"}"
    } else if (ingredients.isEmpty()) "Без состава" else "${ingredients.size} в составе"
    var menuOpen by remember { mutableStateOf(false) }
    MealLibraryRow(
        title = dish.name,
        subtitle = subtitle,
        icon = Icons.Filled.MenuBook,
        onClick = if (ingredients.isNotEmpty()) onAddToDiary else onEdit,
        trailing = {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Действия с блюдом")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (ingredients.isNotEmpty()) DropdownMenuItem(
                        text = { Text("В дневник") },
                        onClick = { menuOpen = false; onAddToDiary() },
                    )
                    DropdownMenuItem(text = { Text("Изменить") }, onClick = { menuOpen = false; onEdit() })
                    DropdownMenuItem(text = { Text("Копия") }, onClick = { menuOpen = false; onDuplicate() })
                    DropdownMenuItem(
                        text = { Text("Удалить", color = MaterialTheme.colorScheme.error) },
                        onClick = { menuOpen = false; onDelete() },
                    )
                }
            }
        },
    )
}
