package com.example.healtapp.features.mealplanning

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.google.gson.annotations.SerializedName
import java.io.Serializable

data class PersonalRecipeRequest(
    val title: String,
    val description: String?,
    val servings: Double,
    @SerializedName("meal_categories") val mealCategories: List<String>,
    val ingredients: List<PlanningIngredient>,
    val steps: List<PlanningStep>,
)

internal data class RecipeIngredientInput(val name: String = "", val amount: String = "", val unit: String = "") : Serializable
internal data class RecipeStepInput(val text: String = "", val minutes: String = "") : Serializable

private val recipeCategories = linkedMapOf(
    "breakfast" to "Завтрак",
    "lunch" to "Обед",
    "dinner" to "Ужин",
    "snack" to "Перекус",
)

private fun recipeNumber(raw: String, maximum: Double): Double? =
    raw.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 && it <= maximum }

internal fun buildPersonalRecipe(
    title: String,
    description: String,
    servings: String,
    categories: List<String>,
    ingredients: List<RecipeIngredientInput>,
    steps: List<RecipeStepInput>,
): Pair<PersonalRecipeRequest?, String?> {
    if (title.trim().length !in 1..120) return null to "Введите название рецепта."
    val portions = recipeNumber(servings, 20.0) ?: return null to "Укажите число порций больше 0 и не больше 20."
    if (categories.isEmpty() || categories.any { it !in recipeCategories }) return null to "Выберите хотя бы один приём пищи."
    if (ingredients.size !in 1..50) return null to "Добавьте от 1 до 50 ингредиентов."
    val preparedIngredients = ingredients.mapIndexed { i, row ->
        val amount = recipeNumber(row.amount, 1_000_000.0)
        if (row.name.trim().length !in 1..120 || row.unit.trim().length !in 1..24 || amount == null) {
            return null to "Заполните название, количество и единицу ингредиента №${i + 1}."
        }
        PlanningIngredient(row.name.trim(), amount, row.unit.trim())
    }
    if (steps.size > 30) return null to "Можно добавить не больше 30 шагов."
    val preparedSteps = steps.mapIndexed { i, row ->
        val minutes = row.minutes.trim().takeIf(String::isNotEmpty)?.toIntOrNull()?.takeIf { it in 1..1440 }
        if (row.text.trim().length !in 1..800) return null to "Добавьте описание шага №${i + 1}."
        if (row.minutes.isNotBlank() && minutes == null) return null to "Время шага №${i + 1}: от 1 до 1440 минут."
        PlanningStep(row.text.trim(), minutes?.times(60))
    }
    return PersonalRecipeRequest(
        title.trim(), description.trim().takeIf(String::isNotEmpty), portions,
        recipeCategories.keys.filter { it in categories }, preparedIngredients, preparedSteps,
    ) to null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PersonalRecipeForm(
    onBack: () -> Unit,
    saving: Boolean,
    error: String?,
    onSubmit: (PersonalRecipeRequest) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var servings by rememberSaveable { mutableStateOf("2") }
    var categories by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var ingredients by rememberSaveable { mutableStateOf(arrayListOf(RecipeIngredientInput())) }
    var steps by rememberSaveable { mutableStateOf(arrayListOf<RecipeStepInput>()) }
    var validation by rememberSaveable { mutableStateOf<String?>(null) }

    fun edit(block: () -> Unit) {
        if (saving) return
        validation = null
        block()
    }
    val goBack = { if (!saving) onBack() }
    BackHandler(onBack = goBack)
    AppScreen(title = "Свой рецепт", onNavigateBack = goBack, scrollStateKey = "personal_recipe_create") {
        AppCard(animateEnter = false) {
            AppTextField(title, { edit { title = it.take(120) } }, "Название", enabled = !saving)
            AppTextField(
                description, { edit { description = it.take(400) } }, "Описание (необязательно)",
                enabled = !saving, singleLine = false, maxLines = 4,
            )
            AppTextField(servings, { edit { servings = it.take(8) } }, "Порции", enabled = !saving, keyboardType = KeyboardType.Decimal)
            Text("Приёмы пищи", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recipeCategories.forEach { (id, label) ->
                    FilterChip(
                        selected = id in categories,
                        onClick = { edit { categories = ArrayList(if (id in categories) categories - id else categories + id) } },
                        enabled = !saving,
                        label = { Text(label) },
                    )
                }
            }
        }

        Text("Ингредиенты", style = MaterialTheme.typography.titleMedium)
        ingredients.forEachIndexed { index, row ->
            AppCard(animateEnter = false, quiet = true) {
                RecipeFormRowTitle("Ингредиент ${index + 1}", !saving && ingredients.size > 1) {
                    edit { ingredients = ArrayList(ingredients.filterIndexed { at, _ -> at != index }) }
                }
                fun update(value: RecipeIngredientInput) { edit { ingredients = ArrayList(ingredients).apply { set(index, value) } } }
                AppTextField(row.name, { update(row.copy(name = it.take(120))) }, "Название", enabled = !saving)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(
                        row.amount, { update(row.copy(amount = it.take(14))) }, "Количество",
                        enabled = !saving, keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f),
                    )
                    AppTextField(row.unit, { update(row.copy(unit = it.take(24))) }, "Единица", enabled = !saving, modifier = Modifier.weight(1f))
                }
            }
        }
        AppButton("Добавить ингредиент", { edit { ingredients = ArrayList(ingredients + RecipeIngredientInput()) } },
            enabled = !saving && ingredients.size < 50, isSecondary = true)

        Text("Шаги приготовления", style = MaterialTheme.typography.titleMedium)
        steps.forEachIndexed { index, row ->
            AppCard(animateEnter = false, quiet = true) {
                RecipeFormRowTitle("Шаг ${index + 1}", !saving) {
                    edit { steps = ArrayList(steps.filterIndexed { at, _ -> at != index }) }
                }
                fun update(value: RecipeStepInput) { edit { steps = ArrayList(steps).apply { set(index, value) } } }
                AppTextField(
                    row.text, { update(row.copy(text = it.take(800))) }, "Что сделать",
                    enabled = !saving, singleLine = false, maxLines = 6,
                )
                AppTextField(
                    row.minutes, { update(row.copy(minutes = it.take(4))) }, "Минуты (необязательно)",
                    enabled = !saving, keyboardType = KeyboardType.Number,
                )
            }
        }
        AppButton("Добавить шаг", { edit { steps = ArrayList(steps + RecipeStepInput()) } },
            enabled = !saving && steps.size < 30, isSecondary = true)

        (validation ?: error)?.let { FeatureInlineNotice(text = it, isError = true) }
        AppButton(
            text = if (saving) "Сохраняем…" else "Сохранить рецепт",
            enabled = !saving,
            onClick = {
                val (request, problem) = buildPersonalRecipe(title, description, servings, categories, ingredients, steps)
                validation = problem
                if (request != null) onSubmit(request)
            },
        )
    }
}

@Composable
private fun RecipeFormRowTitle(title: String, canRemove: Boolean, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        IconButton(onClick = onRemove, enabled = canRemove) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Удалить: $title")
        }
    }
}
