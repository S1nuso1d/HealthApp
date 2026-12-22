package com.example.healtapp.features.mealplanning

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.example.healtapp.R
import com.example.healtapp.core.ui.animation.appMotionEnabled
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import com.example.healtapp.features.meal.ui.components.MealTelegramBanner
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

private enum class PlannerTab(val label: String) {
    PLAN("План"), SHOPPING("Покупки"), COOKING("Готовка"),
}

@Composable
fun MealPlanningScreen(
    onBack: () -> Unit,
    onOpenReceptoria: (() -> Unit)? = null,
    onOpenPreferences: (() -> Unit)? = null,
    viewModel: MealPlanningViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.reload() }
    var tab by rememberSaveable { mutableStateOf(PlannerTab.PLAN) }
    val today = LocalDate.now()
    var dayIndex by rememberSaveable(state.start.toString()) {
        mutableStateOf((defaultPlanningDay(state.start, today).toEpochDay() - state.start.toEpochDay()).toInt())
    }
    var slot by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<PlanningRecipe?>(null) }
    var selectedIsPlanned by remember { mutableStateOf(false) }
    var cooking by remember { mutableStateOf<PlanningRecipe?>(null) }
    var scheduling by remember { mutableStateOf<PlanningRecipe?>(null) }
    var removing by remember { mutableStateOf<PlannedMeal?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var showBasket by rememberSaveable { mutableStateOf(false) }
    val date = state.start.plusDays(dayIndex.toLong())
    val editableDate = canScheduleMeal(date, today)
    val selectedEntry = state.week?.entries?.firstOrNull { it.date == date.toString() && it.slot == slot }

    if (showBasket) {
        BackHandler { showBasket = false }
        MealBasketScreen(onBack = { showBasket = false })
        return
    }
    if (creating) {
        val close = {
            if (!state.creatingPersonalRecipe) {
                creating = false
                viewModel.clearPersonalRecipeError()
            }
        }
        BackHandler(onBack = close)
        PersonalRecipeForm(
            onBack = close,
            saving = state.creatingPersonalRecipe,
            error = state.personalRecipeError,
            parsed = state.personalRecipeDraft,
            parsing = state.parsingPersonalRecipe,
            parseError = state.personalRecipeParseError,
            savedRecipe = state.personalRecipeAwaitingPhoto,
            onParse = viewModel::parsePersonalRecipe,
            onSubmit = { request, photo -> viewModel.createPersonalRecipe(request, photo) { creating = false } },
            onRetryPhoto = { photo -> viewModel.retryPersonalRecipePhoto(photo) { creating = false } },
        )
        return
    }
    cooking?.let {
        BackHandler { cooking = null }
        PlanningCookingScreen(recipe = it, onBack = { cooking = null })
        return
    }
    val exit = { if (selected != null) selected = null else onBack() }
    BackHandler(enabled = selected != null, onBack = exit)

    AppScreen(
        title = if (selected == null) "План питания" else "Готовка",
        centerTitle = true,
        onNavigateBack = exit,
        scrollable = false,
    ) {
        val recipe = selected
        if (recipe != null) {
            key(recipe.source, recipe.id, recipe.version) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    RecipeDetail(recipe, planned = selectedIsPlanned, showSchedule = tab == PlannerTab.PLAN && editableDate && slot != null) {
                        if (editableDate && slot != null) scheduling = recipe
                    }
                }
            }
        } else {
            PlannerSegments(tab) { tab = it }
            PlanningWeekStrip(
                start = state.start,
                selectedIndex = dayIndex,
                today = today,
                entries = state.week?.entries,
                busy = state.busy,
                onChangeWeek = viewModel::changeWeek,
                onSelectDay = { dayIndex = it },
            )
            key(tab) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    state.error?.let { error ->
                        Text(error, color = MaterialTheme.colorScheme.error)
                        AppButton("Обновить", viewModel::reload, enabled = !state.busy, isSecondary = true)
                    }
                    if (state.busy) CircularProgressIndicator()
                    when (tab) {
                        PlannerTab.PLAN -> {
                            PlanningMealControls(
                                date = date,
                                slot = slot,
                                onSlot = { slot = if (slot == it) null else it },
                                onOpenPreferences = onOpenPreferences,
                            )
                            if (!editableDate) Text("Запланировать блюда можно с сегодняшнего дня на 14 дней вперёд.")
                            if (selectedEntry != null) {
                                AppCard {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        RecipeImage(selectedEntry.recipe)
                                        Column(Modifier.weight(1f)) {
                                            Text(selectedEntry.recipe.title, style = MaterialTheme.typography.titleMedium)
                                            selectedEntry.recipe.servings?.let { Text("Порций: ${quantity(it)}") }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { selectedIsPlanned = true; selected = selectedEntry.recipe }) { Text("Рецепт") }
                                        TextButton(onClick = { removing = selectedEntry }, enabled = !state.busy) { Text("Убрать") }
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("Рецепты", style = MaterialTheme.typography.titleLarge)
                                IconButton(onClick = {
                                    viewModel.clearPersonalRecipeError()
                                    creating = true
                                }, enabled = !state.busy) {
                                    Icon(Icons.Filled.Add, contentDescription = "Добавить рецепт")
                                }
                            }
                            val catalog = state.recipes.orEmpty()
                            val matching = catalog.filter {
                                it.source != "personal" && it.matchesPreferences == true &&
                                    recipeMatchesSlot(it.mealCategories.orEmpty(), slot)
                            }
                            if (state.recipes != null && matching.isEmpty()) {
                                Text("Нет рецептов, подходящих по проверяемым параметрам.")
                            }
                            val addEnabled = editableDate && slot != null && state.week != null && !state.busy
                            matching.forEach { item ->
                                PlanningRecipeCard(
                                    recipe = item,
                                    canAdd = addEnabled && item.servings != null,
                                    onOpen = { selectedIsPlanned = false; selected = item },
                                    onAdd = { scheduling = item },
                                )
                            }
                            val personal = catalog.filter {
                                it.source == "personal" && recipeMatchesSlot(it.mealCategories.orEmpty(), slot)
                            }
                            if (personal.isNotEmpty()) {
                                Text("Мои рецепты", style = MaterialTheme.typography.titleLarge)
                                personal.forEach { item ->
                                    PlanningRecipeCard(
                                        recipe = item,
                                        canAdd = addEnabled && item.servings != null,
                                        onOpen = { selectedIsPlanned = false; selected = item },
                                        onAdd = { scheduling = item },
                                    )
                                }
                            }
                        }
                        PlannerTab.SHOPPING -> state.week?.let { MealShoppingContent(entries = it.entries) }
                        PlannerTab.COOKING -> {
                            onOpenReceptoria?.let { MealTelegramBanner(onOpenBot = it) }
                            Text(date.format(dayFormat), style = MaterialTheme.typography.titleMedium)
                            val entries = state.week?.entries?.filter { it.date == date.toString() }
                            if (entries?.isEmpty() == true) Text("На этот день нет запланированных блюд.")
                            slots.forEach { (key, label) ->
                                val items = entries.orEmpty().filter { it.slot == key }
                                if (items.isNotEmpty()) {
                                    Text(label, style = MaterialTheme.typography.titleMedium)
                                    items.forEach { entry ->
                                        AppCard(onClick = { cooking = entry.recipe }) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                verticalAlignment = Alignment.CenterVertically) {
                                                RecipeImage(entry.recipe)
                                                Column(Modifier.weight(1f)) {
                                                    Text(entry.recipe.title, style = MaterialTheme.typography.titleMedium)
                                                    entry.recipe.servings?.let { Text("Порций: ${quantity(it)}") }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (tab != PlannerTab.PLAN) AppButton("Корзина", { showBasket = true })
        }
    }

    val targetSlot = slot
    if (targetSlot != null) scheduling?.let { recipe ->
        ScheduleDialog(
            date = date,
            slotLabel = slots[targetSlot].orEmpty(),
            recipe = recipe,
            onDismiss = { scheduling = null },
            onSave = { servings ->
                scheduling = null
                selected = null
                viewModel.save(date, targetSlot, recipe, servings)
            },
            enabled = editableDate && state.week != null && !state.busy,
            replaced = selectedEntry,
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
private fun PlannerSegments(tab: PlannerTab, onSelect: (PlannerTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val motion = appMotionEnabled()
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(colors.surfaceVariant).padding(4.dp),
    ) {
        val width = maxWidth / PlannerTab.entries.size
        val activeOffset by animateDpAsState(
            targetValue = width * tab.ordinal,
            animationSpec = if (motion) tween(180) else snap(),
            label = "plannerTab",
        )
        Box(Modifier.offset(x = activeOffset).width(width).height(48.dp)
            .clip(MaterialTheme.shapes.medium).background(colors.primaryContainer))
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            PlannerTab.entries.forEach { item ->
                Box(
                    Modifier.weight(1f).height(48.dp).clip(MaterialTheme.shapes.medium)
                        .selectable(selected = tab == item, role = Role.Tab, onClick = { onSelect(item) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(item.label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun PlanningWeekStrip(
    start: LocalDate,
    selectedIndex: Int,
    today: LocalDate,
    entries: List<PlannedMeal>?,
    busy: Boolean,
    onChangeWeek: (Long) -> Unit,
    onSelectDay: (Int) -> Unit,
) {
    val canNext = start.plusDays(7) <= today.plusDays(14)
    AppCard {
        Column(
            Modifier.fillMaxWidth().pointerInput(start, busy, canNext) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (!busy && total < -48.dp.toPx() && canNext) onChangeWeek(7)
                        if (!busy && total > 48.dp.toPx()) onChangeWeek(-7)
                    },
                    onHorizontalDrag = { _, amount -> total += amount },
                )
            },
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onChangeWeek(-7) }, enabled = !busy) { Text("‹") }
                Text("${start.format(dayFormat)} – ${start.plusDays(6).format(dayFormat)}", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { onChangeWeek(7) }, enabled = !busy && canNext) { Text("›") }
            }
            val labels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                repeat(7) { index ->
                    val date = start.plusDays(index.toLong())
                    val planned = entries?.count { it.date == date.toString() } ?: 0
                    val active = index == selectedIndex
                    Column(
                        Modifier.weight(1f).heightIn(min = 60.dp).clip(MaterialTheme.shapes.small)
                            .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .selectable(selected = active, role = Role.RadioButton, onClick = { onSelectDay(index) }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(labels[index], style = MaterialTheme.typography.labelSmall)
                        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall)
                        if (entries != null) {
                            CircularProgressIndicator(
                                progress = { planned.toFloat() / slots.size },
                                modifier = Modifier.size(11.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanningMealControls(
    date: LocalDate,
    slot: String?,
    onSlot: (String) -> Unit,
    onOpenPreferences: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    AppCard(animateEnter = false, quiet = true) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                date.format(dayFormat).replaceFirstChar { it.titlecase(Locale.forLanguageTag("ru-RU")) },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
            )
            onOpenPreferences?.let { open ->
                IconButton(onClick = open) { Icon(Icons.Filled.Settings, contentDescription = "Параметры плана питания") }
            }
        }
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            slots.entries.chunked(3).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    group.forEach { (key, label) ->
                        val active = slot == key
                        Box(
                            Modifier.weight(1f).heightIn(min = 48.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(if (active) colors.primaryContainer else colors.surfaceVariant)
                                .selectable(selected = active, role = Role.RadioButton, onClick = { onSlot(key) })
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                color = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    repeat(3 - group.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PlanningRecipeCard(recipe: PlanningRecipe, canAdd: Boolean, onOpen: () -> Unit, onAdd: () -> Unit) {
    AppCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RecipeImage(recipe)
            Column(Modifier.weight(1f)) {
                Text(recipe.title, style = MaterialTheme.typography.titleMedium)
                val categories = recipe.mealCategories.orEmpty().mapNotNull {
                    when (it) {
                        "breakfast" -> "Завтрак"
                        "lunch" -> "Обед"
                        "dinner" -> "Ужин"
                        "snack" -> "Перекус"
                        else -> null
                    }
                }
                Text(categories.joinToString(" · ").ifBlank { "Категория не указана" }, style = MaterialTheme.typography.labelSmall)
            }
        }
        val summary = recipe.description?.takeIf(String::isNotBlank)
            ?: recipe.ingredients.take(4).joinToString(", ") { it.name }
        if (summary.isNotBlank()) Text(summary, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (recipe.matchesPreferences == true) Text("Подходит по проверяемым параметрам", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = onOpen) { Text("Рецепт") }
            if (canAdd) TextButton(onClick = onAdd) { Text("В план") }
        }
    }
}

@Composable
internal fun RecipeImage(
    recipe: PlanningRecipe,
    modifier: Modifier = Modifier.size(74.dp),
) {
    val photo = planningRecipePhoto(recipe.imageKey)
    val personalPhoto = rememberPlanningPersonalPhoto(recipe)
    Box(
        modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when {
            personalPhoto != null -> Image(
                bitmap = personalPhoto,
                contentDescription = "Фото моего рецепта",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            photo != null -> Image(
                painterResource(photo.resource),
                contentDescription = "Фото сервировки",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            else -> Text("Без фото", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal data class PlanningRecipePhoto(
    val resource: Int,
    val author: String,
    val license: String,
    val source: String?,
    val licenseUrl: String,
)

internal fun planningRecipePhoto(imageKey: String?): PlanningRecipePhoto? = when (imageKey) {
    "oatmeal-apple" -> PlanningRecipePhoto(
        R.drawable.recipe_oatmeal_apple, "Vegan Feast Catering", "CC BY 2.0",
        "https://commons.wikimedia.org/wiki/File:Steel_Cut_Oats_with_Cinnamon_Apple_(4604032489).jpg",
        "https://creativecommons.org/licenses/by/2.0/",
    )
    "spinach-omelette" -> PlanningRecipePhoto(
        R.drawable.recipe_spinach_omelette, "David Pursehouse", "CC BY 2.0",
        "https://commons.wikimedia.org/wiki/File:Spinach_omelette_(3278835124).jpg",
        "https://creativecommons.org/licenses/by/2.0/",
    )
    "rice-vegetables" -> PlanningRecipePhoto(
        R.drawable.recipe_rice_vegetables, "Gkm563", "CC0 1.0",
        "https://commons.wikimedia.org/wiki/File:Vegetable_fried_rice_with_green_peas_and_carrots.jpg",
        "https://creativecommons.org/publicdomain/zero/1.0/",
    )
    else -> null
}

@Composable
private fun ScheduleDialog(
    date: LocalDate,
    slotLabel: String,
    recipe: PlanningRecipe,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit,
    enabled: Boolean,
    replaced: PlannedMeal?,
) {
    var servings by rememberSaveable(recipe.id) { mutableStateOf(recipe.servings?.let(::quantity).orEmpty()) }
    val amount = servings.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.1..20.0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Добавить в план") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(recipe.title)
                Text("${date.format(dayFormat)} · $slotLabel")
                OutlinedTextField(
                    value = servings,
                    onValueChange = { servings = it.take(8) },
                    label = { Text("Порций (0,1–20)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = servings.isNotBlank() && amount == null,
                )
                if (replaced != null) Text("Это заменит запланированное блюдо «${replaced.recipe.title}».")
            }
        },
        confirmButton = {
            TextButton(onClick = { amount?.let(onSave) }, enabled = amount != null && recipe.servings != null && enabled) {
                Text(if (replaced == null) "Добавить" else "Заменить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun RecipeDetail(recipe: PlanningRecipe, planned: Boolean, showSchedule: Boolean, schedule: () -> Unit) {
    val context = LocalContext.current
    PlanningRecipeHero(recipe, planned = planned)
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
    if (showSchedule) {
        if (recipe.servings == null) Text("Исходное число порций не указано. Рецепт нельзя добавить в план.")
        AppButton("В план на неделю", schedule, enabled = recipe.servings != null)
    }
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
