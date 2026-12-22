package com.example.healtapp.features.mealplanning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shoppingDays = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("ru-RU"))
private val shoppingSlots = linkedMapOf(
    "breakfast" to "Завтрак", "snack_1" to "Первый перекус", "lunch" to "Обед",
    "snack_2" to "Второй перекус", "dinner" to "Ужин",
)

@Composable
internal fun MealShoppingContent(entries: List<PlannedMeal>) {
    val vm: MealShoppingViewModel = hiltViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    if (entries.isEmpty()) {
        Text("На эту неделю пока ничего не запланировано.", style = MaterialTheme.typography.bodyMedium)
    }
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    state.notice?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    entries.groupBy(PlannedMeal::date).toSortedMap().forEach { (date, meals) ->
        val title = runCatching { LocalDate.parse(date).format(shoppingDays) }.getOrDefault(date)
        Text(title.replaceFirstChar { it.titlecase() }, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            meals.sortedBy { shoppingSlots.keys.indexOf(it.slot).takeIf { n -> n >= 0 } ?: Int.MAX_VALUE }.forEach { meal ->
                key(meal.date, meal.slot, meal.recipe.id, meal.recipe.version, meal.recipe.servings) {
                    ShoppingRecipeCard(meal, state.busy, vm::clearMessages) { indexes, onDone ->
                        vm.addFromPlan(meal, indexes, onDone)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShoppingRecipeCard(
    meal: PlannedMeal,
    busy: Boolean,
    clearMessages: () -> Unit,
    add: (List<Int>, () -> Unit) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(arrayListOf<Int>()) }
    val ingredients = meal.recipe.ingredients
    val valid = validShoppingIndexes(selected, ingredients.size)
    AppCard(animateEnter = false, quiet = true, contentPadding = PaddingValues(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RecipeImage(meal.recipe.imageKey)
            Column(Modifier.weight(1f)) {
                Text(shoppingSlots[meal.slot].orEmpty(), style = MaterialTheme.typography.labelMedium)
                Text(meal.recipe.title, style = MaterialTheme.typography.titleSmall)
            }
        }
        TextButton(onClick = { expanded = !expanded; clearMessages() }) {
            Text(if (expanded) "Скрыть ингредиенты" else "Ингредиенты · ${ingredients.size}")
        }
        if (expanded) {
            if (ingredients.isEmpty()) Text("Ингредиенты не указаны.")
            else {
                TextButton(enabled = !busy, onClick = {
                    selected = if (valid.size == ingredients.size) arrayListOf() else ArrayList(ingredients.indices.toList())
                }) { Text(if (valid.size == ingredients.size) "Снять выбор" else "Выбрать все") }
                ingredients.forEachIndexed { index, ingredient ->
                    val checked = index in valid
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(checked, enabled = !busy, role = Role.Checkbox,
                                onValueChange = { selected = ArrayList(if (checked) valid - index else valid + index) })
                            .padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(ingredient.name, style = MaterialTheme.typography.bodyMedium)
                            shoppingMeasure(ingredient.amount, ingredient.unit)?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Checkbox(checked, onCheckedChange = null, enabled = !busy)
                    }
                }
                AppButton(
                    text = if (busy) "Подождите…" else "В корзину · ${valid.size}",
                    enabled = !busy && valid.isNotEmpty(),
                    onClick = { add(valid) { selected = arrayListOf() } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

internal fun shoppingAmountText(amount: Double?): String =
    amount?.takeIf(Double::isFinite)?.let { java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }.orEmpty()

internal fun shoppingMeasure(amount: Double?, unit: String?): String? =
    listOf(shoppingAmountText(amount).replace('.', ','), unit.orEmpty()).filter { it.isNotBlank() }
        .joinToString(" ").ifBlank { null }
