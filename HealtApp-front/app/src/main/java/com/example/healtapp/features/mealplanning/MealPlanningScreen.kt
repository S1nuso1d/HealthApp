package com.example.healtapp.features.mealplanning

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.forLanguageTag("ru-RU"))
private val slots = linkedMapOf(
    "breakfast" to "Завтрак",
    "snack_1" to "Перекус 1",
    "lunch" to "Обед",
    "snack_2" to "Перекус 2",
    "dinner" to "Ужин",
)

@Composable
fun MealPlanningScreen(
    onBack: () -> Unit,
    onOpenReceptoria: (() -> Unit)? = null,
    viewModel: MealPlanningViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf("Неделя") }
    var external by rememberSaveable { mutableStateOf(false) }
    var matchingOnly by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<PlanningRecipe?>(null) }
    var scheduling by remember { mutableStateOf<PlanningRecipe?>(null) }
    var removing by remember { mutableStateOf<PlannedMeal?>(null) }
    val context = LocalContext.current
    val exit = { if (selected != null) selected = null else onBack() }
    BackHandler(enabled = selected != null, onBack = exit)
    LaunchedEffect(state.linkedSelection) {
        state.linkedSelection?.let {
            selected = it
            viewModel.consumeLinkedSelection()
        }
    }

    AppScreen(
        title = selected?.title ?: "План питания",
        subtitle = if (selected == null) "Меню отдельно от дневника питания" else null,
        onNavigateBack = exit,
    ) {
        state.error?.let { error ->
            Text(error, color = MaterialTheme.colorScheme.error)
            AppButton("Обновить", viewModel::reload, enabled = !state.busy, isSecondary = true)
        }
        if (state.busy) CircularProgressIndicator()
        val recipe = selected
        if (recipe != null) {
            RecipeDetail(recipe) { scheduling = recipe }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Неделя", "Рецепты", "Покупки").forEach { label ->
                    FilterChip(selected = tab == label, onClick = { tab = label }, label = { Text(label) })
                }
            }
            when (tab) {
                "Неделя" -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { viewModel.changeWeek(-7) }, enabled = !state.busy) { Text("‹ Неделя") }
                        TextButton(onClick = { viewModel.changeWeek(7) }, enabled = !state.busy) { Text("Неделя ›") }
                    }
                    Text(
                        "${state.start.format(dayFormat)} – ${state.start.plusDays(6).format(dayFormat)}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    state.week?.let { week ->
                        if (week.entries.isEmpty()) Text("На эту неделю ничего не запланировано.")
                        repeat(7) { index ->
                            val date = state.start.plusDays(index.toLong())
                            val meals = week.entries.filter { it.date == date.toString() }
                            AppCard {
                                Text(date.format(dayFormat), style = MaterialTheme.typography.titleMedium)
                                if (meals.isEmpty()) Text("Нет блюд")
                                meals.forEach { entry ->
                                    Text("${slots[entry.slot] ?: entry.slot} · ${entry.recipe.title}")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { selected = entry.recipe }) { Text("Открыть рецепт") }
                                        TextButton(onClick = { removing = entry }, enabled = !state.busy) { Text("Убрать") }
                                    }
                                }
                            }
                        }
                    }
                    AppButton("Выбрать рецепт", { tab = "Рецепты" }, isSecondary = true)
                }
                "Рецепты" -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !external, onClick = { external = false }, label = { Text("HealthApp") })
                        FilterChip(
                            selected = external,
                            onClick = {
                                external = true
                                if (state.linked == null) viewModel.loadLinked()
                            },
                            label = { Text("Receptoria") },
                        )
                    }
                    Text("Рецепты не проверены на соответствие вашим ограничениям. Сверяйте ингредиенты.")
                    if (external) {
                        if (state.linked == false) Text("Нет связи с Receptoria. Подключите аккаунт и обновите список.")
                        if (state.linked == true && state.linkedItems.isEmpty()) Text("В Receptoria нет сохранённых рецептов.")
                        state.linkedItems.forEach { item ->
                            AppCard(onClick = { viewModel.openLinked(item) }) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                item.servings?.let { Text("Порций: ${quantity(it)}") }
                            }
                        }
                        if (state.linkedOffset < state.linkedTotal) {
                            AppButton("Показать ещё", { viewModel.loadLinked(more = true) }, enabled = !state.busy, isSecondary = true)
                        }
                        AppButton("Обновить Receptoria", { viewModel.loadLinked() }, enabled = !state.busy, isSecondary = true)
                        if (onOpenReceptoria != null) {
                            AppButton("Управление связью с Receptoria", onOpenReceptoria, isSecondary = true)
                        }
                    } else {
                        FilterChip(
                            selected = matchingOnly,
                            onClick = { matchingOnly = !matchingOnly },
                            label = { Text("По моим предпочтениям") },
                        )
                        if (state.recipes?.isEmpty() == true) Text("Каталог пока пуст.")
                        val visibleRecipes = state.recipes.orEmpty().filter {
                            !matchingOnly || it.matchesPreferences == true
                        }
                        if (matchingOnly && !state.recipes.isNullOrEmpty() && visibleRecipes.isEmpty()) {
                            Text("Нет рецептов, подходящих по проверяемым параметрам.")
                        }
                        visibleRecipes.forEach { item ->
                            AppCard(onClick = { selected = item }) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                if (item.matchesPreferences == true) Text("Подходит по проверяемым параметрам")
                                item.servings?.let { Text("Порций: ${quantity(it)}") }
                            }
                        }
                    }
                }
                else -> {
                    val items = state.week?.groceryList
                    if (items?.isEmpty() == true) Text("Список покупок пуст. Добавьте блюда на неделю.")
                    if (!items.isNullOrEmpty()) {
                        items.forEach { line -> AppCard { Text(groceryLabel(line)) } }
                        AppButton("Поделиться списком", {
                            val intent = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(
                                    Intent.EXTRA_TEXT,
                                    items.joinToString("\n", prefix = "Список покупок HealthApp\n", transform = ::groceryLabel),
                                )
                            context.startActivity(Intent.createChooser(intent, "Поделиться списком"))
                        })
                    }
                }
            }
        }
    }

    scheduling?.let { recipe ->
        ScheduleDialog(
            start = state.start,
            recipe = recipe,
            onDismiss = { scheduling = null },
            onSave = { date, slot, servings ->
                scheduling = null
                selected = null
                tab = "Неделя"
                viewModel.save(date, slot, recipe, servings)
            },
            busy = state.busy,
            week = state.week,
        )
    }
    removing?.let { entry ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Убрать блюдо из плана?") },
            text = { Text(entry.recipe.title) },
            confirmButton = {
                TextButton(onClick = { removing = null; viewModel.remove(entry) }, enabled = !state.busy) { Text("Убрать") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun ScheduleDialog(
    start: LocalDate,
    recipe: PlanningRecipe,
    onDismiss: () -> Unit,
    onSave: (LocalDate, String, Double) -> Unit,
    busy: Boolean,
    week: PlanningWeek?,
) {
    val todayIndex = (0..6).firstOrNull { start.plusDays(it.toLong()) == LocalDate.now() } ?: 0
    var day by rememberSaveable(start, recipe.id) { mutableStateOf(todayIndex) }
    var slot by rememberSaveable(recipe.id) { mutableStateOf("dinner") }
    var servings by rememberSaveable(recipe.id) { mutableStateOf(recipe.servings?.let(::quantity).orEmpty()) }
    val amount = servings.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.1..20.0 }
    val date = start.plusDays(day.toLong())
    val replaced = week?.entries?.firstOrNull { it.date == date.toString() && it.slot == slot }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Добавить в план") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(recipe.title)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { day-- }, enabled = day > 0) { Text("‹") }
                    Text(date.format(dayFormat))
                    TextButton(onClick = { day++ }, enabled = day < 6) { Text("›") }
                }
                slots.entries.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { entry ->
                            FilterChip(selected = slot == entry.key, onClick = { slot = entry.key }, label = { Text(entry.value) })
                        }
                    }
                }
                OutlinedTextField(
                    value = servings,
                    onValueChange = { servings = it.take(8) },
                    label = { Text("Порций (0,1–20)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = servings.isNotBlank() && amount == null,
                )
                if (recipe.servings == null) Text("У рецепта не указано исходное число порций. Добавить его в план пока нельзя.")
                if (replaced != null) Text("Это заменит запланированное блюдо «${replaced.recipe.title}».")
            }
        },
        confirmButton = {
            TextButton(
                onClick = { amount?.let { onSave(date, slot, it) } },
                enabled = amount != null && recipe.servings != null && !busy && week != null,
            ) { Text(if (replaced == null) "Добавить" else "Заменить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun RecipeDetail(recipe: PlanningRecipe, schedule: () -> Unit) {
    val context = LocalContext.current
    recipe.servings?.let { Text("Порций: ${quantity(it)}") }
    Text("Ингредиенты", style = MaterialTheme.typography.titleMedium)
    if (recipe.ingredients.isEmpty()) Text("Ингредиенты не указаны.")
    recipe.ingredients.forEach { ingredient ->
        Text("${ingredient.name} · ${measurement(ingredient.amount, ingredient.unit)}")
    }
    Text("Шаги приготовления", style = MaterialTheme.typography.titleMedium)
    if (recipe.steps.isEmpty()) Text("Шаги не указаны.")
    if (recipe.steps.isNotEmpty()) Text("Таймеры видны на этом экране и не отправляют уведомления.")
    recipe.steps.forEachIndexed { index, step ->
        AppCard {
            Text("${index + 1}. ${step.text}")
            StepTimer(step.timerSeconds)
        }
    }
    val video = recipe.videoUrl?.takeIf {
        it.matches(Regex("""https://(?:www\.youtube\.com/watch\?v=[A-Za-z0-9_-]{11}|vkvideo\.ru/video-?[0-9]{1,20}_[0-9]{1,20})"""))
    }
    val uri = video?.let(android.net.Uri::parse)
    if (uri != null) {
        AppButton("Открыть видео", {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        }, isSecondary = true)
    }
    if (recipe.servings == null) Text("Исходное число порций не указано. Рецепт нельзя добавить в план.")
    AppButton("В план на неделю", schedule, enabled = recipe.servings != null)
}

@Composable
private fun StepTimer(suggested: Int?) {
    var custom by rememberSaveable { mutableStateOf("") }
    var deadline by rememberSaveable { mutableLongStateOf(0L) }
    var current by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    val running = deadline > current
    LaunchedEffect(deadline) {
        while (deadline > 0) {
            current = android.os.SystemClock.elapsedRealtime()
            if (current >= deadline) break
            delay(250)
        }
    }
    if (deadline > 0) {
        val remaining = ((deadline - current + 999) / 1000).coerceAtLeast(0)
        Text(if (running) "Осталось %d:%02d".format(remaining / 60, remaining % 60) else "Таймер завершён")
        TextButton(onClick = { deadline = 0 }) { Text(if (running) "Отменить" else "Сбросить") }
    } else {
        val seconds = suggested?.takeIf { it > 0 } ?: custom.toIntOrNull()?.takeIf { it in 1..180 }?.times(60)
        if (suggested == null || suggested <= 0) {
            OutlinedTextField(
                value = custom,
                onValueChange = { custom = it.take(3) },
                label = { Text("Минуты таймера") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        TextButton(onClick = {
            seconds?.let {
                current = android.os.SystemClock.elapsedRealtime()
                deadline = current + it * 1000L
            }
        }, enabled = seconds != null) {
            Text(if (seconds == null) "Запустить таймер" else "Запустить таймер · %d:%02d".format(seconds / 60, seconds % 60))
        }
    }
}

private fun quantity(value: Double): String =
    java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

private fun measurement(amount: Double?, unit: String?): String =
    amount?.takeIf(Double::isFinite)?.let { "${quantity(it)} ${unit.orEmpty()}".trim() } ?: "количество не указано"

private fun groceryLabel(line: GroceryLine): String =
    "${line.name} · ${measurement(line.amount, line.unit)}" + if (line.complete) "" else " (уточнить)"
