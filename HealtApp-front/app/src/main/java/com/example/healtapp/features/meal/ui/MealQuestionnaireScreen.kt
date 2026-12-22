package com.example.healtapp.features.meal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.data.network.dto.profile.MealPreferencesDto
import com.example.healtapp.data.network.dto.profile.ProfileDto
import com.example.healtapp.features.meal.presentation.*
import com.example.healtapp.features.meal.ui.components.MealSheetHeader

private val stepTitles = listOf(
    "Стиль питания", "Ограничения и аллергии", "Исключённые продукты", "Любимые кухни",
    "Навыки готовки", "Кухонная техника", "Приёмы пищи", "Время на готовку",
    "Что для вас важнее?", "Проверьте параметры",
)
private val exclusionSuggestions = listOf(
    "Лук", "Чеснок", "Грибы", "Рыба", "Яйца", "Творог", "Помидоры", "Баклажаны", "Свинина",
    "Морепродукты", "Овсянка", "Гречка", "Кинза", "Креветки", "Молоко", "Арахис",
)
private val allergySuggestions = listOf(
    "Молоко", "Яйца", "Арахис", "Орехи", "Пшеница", "Соя", "Рыба", "Моллюски", "Ракообразные", "Кунжут",
)

@Composable
internal fun MealQuestionnaireScreen(
    step: Int,
    draft: MealPreferencesDto,
    profile: ProfileDto?,
    saving: Boolean,
    error: String?,
    onChange: ((MealPreferencesDto) -> MealPreferencesDto) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    val final = step == MEAL_QUESTIONNAIRE_STEPS - 1
    val slotsValid = step != 6 || draft.meal_slots.size >= MIN_PLANNED_MEAL_SLOTS
    AppScreen(scrollable = false, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        MealSheetHeader(
            title = "Анкета питания",
            onDismiss = onBack,
            backEnabled = !saving,
            trailing = { Text("${step + 1} / $MEAL_QUESTIONNAIRE_STEPS", style = MaterialTheme.typography.labelLarge) },
        )
        LinearProgressIndicator(
            progress = { (step + 1f) / MEAL_QUESTIONNAIRE_STEPS },
            modifier = Modifier.fillMaxWidth(),
        )
        key(step) { Column(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stepTitles[step], style = MaterialTheme.typography.headlineSmall)
            when (step) {
                0 -> {
                    SmallText("Выберите один вариант.")
                    ChoiceTiles(mealDietOptions, draft.diet_style, !saving) { code ->
                        onChange { it.copy(diet_style = code) }
                    }
                }
                1 -> {
                    Selector(mealRestrictionOptions, draft.restrictions, !saving) { code ->
                        onChange { it.copy(restrictions = toggleMealChoice(it.restrictions, code)) }
                    }
                    Text("Аллергены", style = MaterialTheme.typography.titleMedium)
                    LiteralChoices("Добавить аллерген", allergySuggestions, draft.allergies, !saving,
                        onAdd = { term -> onChange { it.copy(allergies = addMealLiteral(it.allergies, term)) } },
                        onRemove = { term -> onChange { it.copy(allergies = it.allergies - term) } })
                    SmallText("Список помогает при выборе блюд, но не гарантирует безопасность. Проверяйте состав и следы аллергенов.")
                }
                2 -> {
                    SmallText("Найдите продукт в подсказках или добавьте своё название.")
                    LiteralChoices("Поиск продукта", exclusionSuggestions, draft.excluded_foods, !saving,
                        onAdd = { term -> onChange { it.copy(excluded_foods = addMealLiteral(it.excluded_foods, term)) } },
                        onRemove = { term -> onChange { it.copy(excluded_foods = it.excluded_foods - term) } })
                }
                3 -> {
                    Text("Нравятся", style = MaterialTheme.typography.titleMedium)
                    Selector(mealCuisineOptions, draft.liked_cuisines, !saving) { code ->
                        onChange { it.toggleCuisine(code, liked = true) }
                    }
                    Text("Не нравятся", style = MaterialTheme.typography.titleMedium)
                    Selector(mealCuisineOptions, draft.disliked_cuisines, !saving) { code ->
                        onChange { it.toggleCuisine(code, liked = false) }
                    }
                }
                4 -> ChoiceTiles(mealSkillOptions, draft.skill, !saving) { code -> onChange { it.copy(skill = code) } }
                5 -> {
                    SmallText("Отметьте то, чем вы можете пользоваться.")
                    Selector(mealEquipmentOptions, draft.equipment, !saving) { code -> onChange { it.toggleMealEquipment(code) } }
                }
                6 -> {
                    SmallText("Выберите минимум два приёма пищи.")
                    Selector(mealSlotOptions, draft.meal_slots, !saving) { code ->
                        onChange { it.copy(meal_slots = toggleMealChoice(it.meal_slots, code)) }
                    }
                    if (!slotsValid) Text("Нужно выбрать ещё", color = MaterialTheme.colorScheme.error)
                }
                7 -> {
                    SmallText("Максимум времени на одно блюдо.")
                    val options = mealDurationOptions.associate { minutes -> (minutes?.toString() ?: "any") to
                        (minutes?.let { "До $it мин." } ?: "Без ограничения") }
                    ChoiceTiles(options, draft.max_cooking_minutes?.toString() ?: "any", !saving) { code ->
                        onChange { it.copy(max_cooking_minutes = code.toIntOrNull()) }
                    }
                }
                8 -> {
                    SmallText("1 — неважно, 5 — максимально важно.")
                    mealPriorityOptions.forEach { (code, title) ->
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Selector((1..5).associate { it.toString() to it.toString() },
                            listOfNotNull(draft.priorities[code]?.toString()), !saving) { score ->
                            onChange { it.copy(priorities = it.priorities + (code to score.toInt())) }
                        }
                    }
                }
                9 -> MealPreferencesSummary(draft, profile)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } }
        AppButton(
            text = when {
                saving -> "Сохраняем…"
                final -> "Сохранить параметры"
                else -> "Продолжить"
            },
            onClick = onContinue,
            enabled = !saving && slotsValid && (!final || draft.mealPreferencesValid()),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SmallText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ChoiceTiles(options: Map<String, String>, selected: String, enabled: Boolean, onSelect: (String) -> Unit) {
    options.forEach { (code, label) ->
        AppCard(animateEnter = false, quiet = true, highlight = code == selected,
            modifier = Modifier.semantics { this.selected = code == selected },
            onClick = if (enabled) ({ onSelect(code) }) else null, contentPadding = PaddingValues(12.dp)) {
            Text(if (code == selected) "✓  $label" else label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Selector(options: Map<String, String>, selected: List<String>, enabled: Boolean, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (code, label) ->
            FilterChip(selected = code in selected, onClick = { onSelect(code) }, enabled = enabled, label = { Text(label) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiteralChoices(
    label: String,
    suggestions: List<String>,
    selected: List<String>,
    enabled: Boolean,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    var search by rememberSaveable(label) { mutableStateOf("") }
    val filtered = suggestions.filter { term ->
        (search.isBlank() || term.contains(search.trim(), ignoreCase = true)) &&
            selected.none { it.equals(term, ignoreCase = true) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        AppTextField(search, { search = it }, label = label, enabled = enabled, modifier = Modifier.weight(1f),
            isError = search.length > MEAL_FREE_CHOICE_LENGTH)
        TextButton(onClick = { onAdd(search); search = "" }, enabled = enabled && canAddMealLiteral(selected, search)) {
            Text("Добавить")
        }
    }
    if (selected.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        selected.forEach { term ->
            FilterChip(selected = true, onClick = { onRemove(term) }, enabled = enabled, label = { Text("$term ×") })
        }
    }
    if (filtered.isNotEmpty()) Selector(filtered.associateWith { it }, emptyList(),
        enabled && selected.size < MEAL_FREE_CHOICES_LIMIT) { onAdd(it); search = "" }
    if (selected.size >= MEAL_FREE_CHOICES_LIMIT) SmallText("Достигнут лимит: $MEAL_FREE_CHOICES_LIMIT.")
}

@Composable
internal fun MealPreferencesSummary(preferences: MealPreferencesDto, profile: ProfileDto?) {
    fun names(values: List<String>, options: Map<String, String>): String =
        values.joinToString(", ") { options[it] ?: it }.ifBlank { "Не указаны" }
    fun positive(value: Number?): String = value?.toDouble()?.takeIf { it.isFinite() && it > 0 }
        ?.let { if (it % 1.0 == 0.0) it.toLong().toString() else "%.1f".format(it) } ?: "—"

    AppCard(animateEnter = false, quiet = true) {
        Text("Текущая цель профиля", style = MaterialTheme.typography.titleMedium)
        profile?.goal?.takeIf(String::isNotBlank)?.let { goal ->
            Text(when (goal) {
                "lose_weight" -> "Снижение веса"
                "gain_muscle" -> "Набор мышечной массы"
                "improve_energy" -> "Больше энергии"
                "maintain_weight" -> "Поддержание веса"
                else -> goal
            }, style = MaterialTheme.typography.bodyMedium)
        } ?: SmallText(if (profile == null) "Цель профиля пока недоступна" else "Цель не указана")
        SmallText(
            "${positive(profile?.target_daily_calories)} ккал · Б ${positive(profile?.target_protein_g)} г · " +
                "Ж ${positive(profile?.target_fat_g)} г · У ${positive(profile?.target_carbs_g)} г",
        )
        if (profile != null && (profile.is_vegetarian == true || profile.has_allergies == true)) {
            val existing = buildList {
                if (profile.is_vegetarian == true) add("вегетарианское питание")
                if (profile.has_allergies == true) add(
                    profile.allergies_text?.takeIf(String::isNotBlank)?.let { "аллергены: $it" } ?: "указаны аллергии",
                )
            }
            SmallText("Из профиля: ${existing.joinToString(" · ")}. Эти ограничения сохранены отдельно от анкеты.")
        }
    }
    AppCard(animateEnter = false, quiet = true) {
        Text("Параметры питания", style = MaterialTheme.typography.titleMedium)
        SmallText("Стиль: ${mealDietOptions[preferences.diet_style] ?: preferences.diet_style}")
        SmallText("Ограничения: ${names(preferences.restrictions, mealRestrictionOptions)}")
        SmallText("Аллергены: ${names(preferences.allergies, emptyMap())}")
        SmallText("Исключения: ${names(preferences.excluded_foods, emptyMap())}")
        SmallText("Любимые кухни: ${names(preferences.liked_cuisines, mealCuisineOptions)}")
        SmallText("Нелюбимые кухни: ${names(preferences.disliked_cuisines, mealCuisineOptions)}")
        SmallText("Навык: ${mealSkillOptions[preferences.skill] ?: preferences.skill}")
        SmallText("Техника: ${names(preferences.equipment, mealEquipmentOptions)}")
        SmallText("Приёмы пищи: ${names(preferences.meal_slots, mealSlotOptions)}")
        SmallText("Время: ${preferences.max_cooking_minutes?.let { "до $it мин." } ?: "без ограничения"}")
        SmallText(mealPriorityOptions.entries.joinToString(" · ") { (id, label) -> "$label ${preferences.priorities[id] ?: "—"}/5" })
    }
}
