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
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import kotlin.math.roundToInt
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppButton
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
    "Говядина", "Курица", "Индейка", "Тунец", "Лосось", "Сыр", "Йогурт", "Сметана",
    "Рис", "Перловка", "Булгур", "Макароны", "Фасоль", "Чечевица", "Нут", "Тофу",
    "Картофель", "Брокколи", "Морковь", "Кабачок", "Шпинат", "Свёкла", "Сельдерей",
    "Авокадо", "Бананы", "Яблоки", "Апельсины", "Клубника", "Миндаль", "Кунжут",
    "Мёд", "Оливки", "Горчица", "Шоколад", "Майонез", "Кокос",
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
    onEditStep: (Int) -> Unit,
    returningToReview: Boolean = false,
) {
    val final = step == MEAL_QUESTIONNAIRE_STEPS - 1
    var exclusionSearchExpanded by rememberSaveable(step) { mutableStateOf(false) }
    var exclusionSearch by rememberSaveable(step) { mutableStateOf("") }
    val slotsValid = step != 6 || draft.meal_slots.size >= MIN_PLANNED_MEAL_SLOTS
    AppScreen(scrollable = false, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        MealSheetHeader(
            title = "Анкета питания",
            onDismiss = onBack,
            backEnabled = !saving,
            trailing = { Text("${step + 1} / $MEAL_QUESTIONNAIRE_STEPS", style = MaterialTheme.typography.labelLarge) },
        )
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics {
                progressBarRangeInfo = ProgressBarRangeInfo((step + 1).toFloat(), 0f..MEAL_QUESTIONNAIRE_STEPS.toFloat(), MEAL_QUESTIONNAIRE_STEPS - 1)
            },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(MEAL_QUESTIONNAIRE_STEPS) { index ->
                Box(Modifier.weight(1f).height(5.dp).background(
                    if (index <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    CircleShape,
                ))
            }
        }
        key(step) { Column(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stepTitles[step], style = MaterialTheme.typography.headlineSmall)
            when (step) {
                0 -> {
                    SmallText("Выберите один вариант.")
                    ChoiceTiles(mealDietOptions, draft.diet_style, !saving, help = mealDietHelp) { code ->
                        onChange { it.copy(diet_style = code) }
                    }
                }
                1 -> {
                    ToggleRows(mealRestrictionOptions, draft.restrictions, !saving, descriptions = mealRestrictionDescriptions) { code ->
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
                    LiteralChoiceResults(
                        suggestions = if (exclusionSearchExpanded) exclusionSuggestions else exclusionSuggestions.take(12),
                        search = exclusionSearch, selected = draft.excluded_foods, enabled = !saving,
                        onAdd = { term ->
                            onChange { it.copy(excluded_foods = addMealLiteral(it.excluded_foods, term)) }
                            exclusionSearch = ""
                        },
                        onRemove = { term -> onChange { it.copy(excluded_foods = it.excluded_foods - term) } },
                    )
                }
                3 -> {
                    SmallText("Отметьте любимые и нелюбимые кухни. Повторное нажатие снимает оценку.")
                    mealCuisineOptions.forEach { (code, label) ->
                        CuisineRow(label, code in draft.liked_cuisines, code in draft.disliked_cuisines, !saving) { liked ->
                            onChange { it.toggleCuisine(code, liked) }
                        }
                    }
                }
                4 -> ChoiceTiles(mealSkillOptions, draft.skill, !saving, descriptions = mealSkillDescriptions) { code ->
                    onChange { it.copy(skill = code) }
                }
                5 -> {
                    SmallText("Отметьте то, чем вы можете пользоваться.")
                    ToggleRows(mealEquipmentOptions, draft.equipment, !saving) { code -> onChange { it.toggleMealEquipment(code) } }
                }
                6 -> {
                    SmallText("Выберите минимум два приёма пищи.")
                    ToggleRows(mealSlotOptions, draft.meal_slots, !saving, useSwitch = true) { code ->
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
                    SmallText("Оцените важность каждого критерия.")
                    mealPriorityOptions.forEach { (code, title) ->
                        val score = draft.priorities.getValue(code)
                        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(title, style = MaterialTheme.typography.titleSmall)
                                    SmallText(priorityLabels[score - 1])
                                }
                                Slider(
                                    value = score.toFloat(), enabled = !saving,
                                    onValueChange = { value -> onChange { it.copy(priorities = it.priorities + (code to value.roundToInt())) } },
                                    valueRange = 1f..5f, steps = 3,
                                    modifier = Modifier.semantics { contentDescription = title },
                                )
                            }
                        }
                    }
                }
                9 -> MealPreferencesSummary(draft, profile, onEditStep)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } }
        if (step == 2) {
            TextButton(
                onClick = {
                    exclusionSearchExpanded = !exclusionSearchExpanded
                    if (!exclusionSearchExpanded) exclusionSearch = ""
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (!exclusionSearchExpanded) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Text(if (exclusionSearchExpanded) "Свернуть список" else "Все продукты",
                    modifier = Modifier.padding(start = if (exclusionSearchExpanded) 0.dp else 8.dp))
            }
            if (exclusionSearchExpanded) {
                LiteralChoiceField(
                    label = "Поиск по локальным подсказкам", search = exclusionSearch,
                    selected = draft.excluded_foods, enabled = !saving,
                    onSearch = { exclusionSearch = it },
                    onAdd = {
                        onChange { it.copy(excluded_foods = addMealLiteral(it.excluded_foods, exclusionSearch)) }
                        exclusionSearch = ""
                    },
                )
            }
        }
        AppButton(
            text = when {
                saving -> "Сохраняем…"
                final -> "Сохранить параметры"
                returningToReview -> "К проверке"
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

private val priorityLabels = listOf("Неважно", "Не очень важно", "Средне", "Важно", "Очень важно")

@Composable
private fun ChoiceTiles(
    options: Map<String, String>, selected: String, enabled: Boolean,
    descriptions: Map<String, String> = emptyMap(), help: Map<String, String> = emptyMap(),
    onSelect: (String) -> Unit,
) {
    var helpCode by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (code, label) ->
            QuestionSurface(code == selected) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier.weight(1f).heightIn(min = 52.dp)
                            .selectable(code == selected, enabled = enabled, role = Role.RadioButton) { onSelect(code) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(label, style = MaterialTheme.typography.titleSmall)
                        descriptions[code]?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                    if (code in help) IconButton(onClick = { helpCode = code }, enabled = enabled) {
                        Icon(Icons.Default.HelpOutline, contentDescription = "Подробнее: $label")
                    }
                }
            }
        }
    }
    helpCode?.let { code ->
        AlertDialog(onDismissRequest = { helpCode = null },
            title = { Text(options.getValue(code)) },
            text = { Text(help.getValue(code)) },
            confirmButton = { TextButton(onClick = { helpCode = null }) { Text("Понятно") } })
    }
}

@Composable
private fun QuestionSurface(selected: Boolean, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        content = content,
    )
}

@Composable
private fun ToggleRows(
    options: Map<String, String>, selected: List<String>, enabled: Boolean,
    descriptions: Map<String, String> = emptyMap(), useSwitch: Boolean = false,
    onSelect: (String) -> Unit,
) {
    options.forEach { (code, label) ->
        val checked = code in selected
        QuestionSurface(checked) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .toggleable(checked, enabled = enabled, role = if (useSwitch) Role.Switch else Role.Checkbox,
                        onValueChange = { onSelect(code) }).padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.titleSmall)
                    descriptions[code]?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                if (useSwitch) Switch(checked, onCheckedChange = null, enabled = enabled)
                else Checkbox(checked, onCheckedChange = null, enabled = enabled)
            }
        }
    }
}

@Composable
private fun CuisineRow(label: String, liked: Boolean, disliked: Boolean, enabled: Boolean, onSelect: (Boolean) -> Unit) {
    QuestionSurface(liked || disliked) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            listOf(true, false).forEach { like ->
                val selected = if (like) liked else disliked
                IconToggleButton(
                    checked = selected, enabled = enabled, onCheckedChange = { onSelect(like) },
                    modifier = if (selected) Modifier.background(MaterialTheme.colorScheme.primary, CircleShape) else Modifier,
                ) {
                    Icon(
                        if (like) Icons.Default.ThumbUp else Icons.Default.ThumbDown,
                        contentDescription = "$label: " + if (like) "нравится" else "не нравится",
                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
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
    LiteralChoiceField(label, search, selected, enabled, { search = it }) {
        onAdd(search)
        search = ""
    }
    LiteralChoiceResults(suggestions, search, selected, enabled, onAdd = { onAdd(it); search = "" }, onRemove = onRemove)
}

@Composable
private fun LiteralChoiceField(
    label: String, search: String, selected: List<String>, enabled: Boolean,
    onSearch: (String) -> Unit, onAdd: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        AppTextField(search, onSearch, label = label, enabled = enabled, modifier = Modifier.weight(1f),
            isError = search.length > MEAL_FREE_CHOICE_LENGTH)
        TextButton(onClick = onAdd, enabled = enabled && canAddMealLiteral(selected, search)) {
            Text("Добавить")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiteralChoiceResults(
    suggestions: List<String>, search: String, selected: List<String>, enabled: Boolean,
    onAdd: (String) -> Unit, onRemove: (String) -> Unit,
) {
    val filtered = suggestions.filter { term ->
        (search.isBlank() || mealSuggestionMatches(term, search)) &&
            selected.none { it.equals(term, ignoreCase = true) }
    }
    if (selected.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        selected.forEach { term ->
            FilterChip(selected = true, onClick = { onRemove(term) }, enabled = enabled, label = { Text("$term ×") })
        }
    }
    if (filtered.isNotEmpty()) Selector(filtered.associateWith { it }, emptyList(),
        enabled && selected.size < MEAL_FREE_CHOICES_LIMIT, onSelect = onAdd)
    if (filtered.isEmpty() && search.isNotBlank()) {
        SmallText("В локальных подсказках совпадений нет. Можно добавить своё название.")
    }
    if (selected.size >= MEAL_FREE_CHOICES_LIMIT) SmallText("Достигнут лимит: $MEAL_FREE_CHOICES_LIMIT.")
}
