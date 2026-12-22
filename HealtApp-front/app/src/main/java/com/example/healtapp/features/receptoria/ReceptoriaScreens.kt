package com.example.healtapp.features.receptoria

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.*

@Composable
fun ReceptoriaEntry(onOpen: () -> Unit, vm: ReceptoriaViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.status() }
    if (state.status?.enabled == true) {
        AppCard(onClick = onOpen) {
            Text("Receptoria", style = MaterialTheme.typography.titleMedium)
            Text(if (state.status?.linked == true) "Аккаунт связан" else "Рецепты из Telegram · подключить",
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun ReceptoriaLinkScreen(onBack: () -> Unit, onRecipe: (String) -> Unit,
                         vm: ReceptoriaViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var linkText by rememberSaveable { mutableStateOf("") }
    var revoke by remember { mutableStateOf(false) }
    // Returning from Telegram must read status from the single source, not infer linking.
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) vm.refreshCatalog() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    FeatureScreenShell(title = "Receptoria", subtitle = "Ваши рецепты из Telegram", icon = Icons.Filled.Restaurant,
        onBack = onBack, compactHeader = true) {
        state.error?.let { FeatureInlineNotice(text = it, isError = true) }
        state.result?.let { FeatureInlineNotice(text = it) }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        AppCard {
            Text("Добровольная связь аккаунтов", style = MaterialTheme.typography.titleMedium)
            Text("Receptoria получает только непрозрачный идентификатор связи, не ваш профиль здоровья или дневник.")
            val info = state.status
            when {
                info == null -> AppButton("Обновить статус", onClick = vm::refreshCatalog, enabled = !state.busy)
                !info.enabled -> Text("Интеграция пока выключена.")
                !info.linked -> AppButton("Подключить в Telegram", enabled = !state.busy, onClick = {
                    vm.begin { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                })
                else -> {
                    Text("Связь активна.", style = MaterialTheme.typography.titleSmall)
                    AppButton("Отключить", onClick = { revoke = true }, isSecondary = true, enabled = !state.busy)
                }
            }
        }
        if (state.status?.linked == true) {
            Text("Мои рецепты", style = MaterialTheme.typography.titleLarge)
            state.catalogError?.let {
                FeatureInlineNotice(text = it, isError = true)
                AppButton(
                    "Повторить",
                    onClick = if (state.catalogNextOffset != null) vm::loadMoreRecipes else vm::refreshCatalog,
                    isSecondary = true,
                    enabled = !state.busy,
                )
            }
            if (state.catalogLoaded && state.catalog.isEmpty()) {
                Text("В вашей книге пока нет рецептов. Сохраните рецепт в боте Receptoria.")
            }
            state.catalog.forEach { recipe ->
                key(recipe.recipe_id) {
                    AppCard(onClick = { onRecipe(recipe.recipe_id) }) {
                        Text(recipe.title, style = MaterialTheme.typography.titleMedium)
                        val details = listOfNotNull(
                            recipe.servings?.let { "Порции: ${it}" },
                            recipe.time_minutes?.let { "Время: ${it} мин" },
                        )
                        if (details.isNotEmpty()) {
                            Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (state.catalogNextOffset != null && state.catalogError == null) {
                AppButton("Показать ещё", onClick = vm::loadMoreRecipes, isSecondary = true, enabled = !state.busy)
            }

            AppCard {
                Text("Открыть рецепт", style = MaterialTheme.typography.titleMedium)
                Text("Откройте ссылку из бота или вставьте её здесь.")
                AppTextField(value = linkText, onValueChange = { linkText = it }, label = "Ссылка на рецепт")
                val id = receptoriaRecipeFromUrl(linkText.trim())
                AppButton("Открыть", enabled = id != null && !state.busy, onClick = { id?.let(onRecipe) })
            }
        }
        if (revoke) AlertDialog(onDismissRequest = { revoke = false }, title = { Text("Отключить Receptoria?") },
            text = { Text("Новые запросы рецептов прекратятся. Ваш дневник и рецепты в боте сохранятся.") },
            confirmButton = { TextButton(onClick = { revoke = false; vm.revoke() }) { Text("Отключить") } },
            dismissButton = { TextButton(onClick = { revoke = false }) { Text("Отмена") } })
    }
}

@Composable
private fun NutritionRow(value: RecipeNutrition?) {
    if (value == null) {
        Text("КБЖУ недоступны; отсутствующие значения не считаются нулями.")
    } else {
        Text("Ккал: ${value.calories ?: "—"} · Б: ${value.protein_g ?: "—"} · Ж: ${value.fat_g ?: "—"} · У: ${value.carbs_g ?: "—"}")
        Text("Источник: ${value.source}" + if (value.estimated) " · оценка" else "",
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun ReceptoriaRecipeScreen(id: String, onBack: () -> Unit, onConnect: () -> Unit,
                           vm: ReceptoriaViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    var portions by rememberSaveable(id) { mutableStateOf("1") }
    var meal by rememberSaveable(id) { mutableStateOf("lunch") }
    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(id) { vm.load(id) }
    FeatureScreenShell(title = "Рецепт Receptoria", subtitle = "Карточка сохранённого рецепта",
        icon = Icons.Filled.Restaurant, onBack = onBack, compactHeader = true) {
        state.error?.let { FeatureInlineNotice(text = it, isError = true) }
        state.result?.let { FeatureInlineNotice(text = it) }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        val recipe = state.recipe?.takeIf { it.recipe_id == id }
        if (recipe == null && !state.busy) {
            AppButton("Повторить", onClick = { vm.load(id) })
            AppButton("Управление связью", onClick = onConnect, isSecondary = true)
        }
        recipe?.let { r ->
            r.video_url?.takeIf {
                Regex("""https://(?:www\.youtube\.com/watch\?v=[A-Za-z0-9_-]{11}|vkvideo\.ru/video-?[0-9]{1,20}_[0-9]{1,20})""")
                    .matches(it)
            }?.let { url ->
                AppButton("Открыть видео", isSecondary = true, onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                })
            }
            AppCard {
                Text(r.title, style = MaterialTheme.typography.titleLarge)
                Text(r.servings?.let { "Порций: $it" } ?: "Количество порций не указано")
                Text("На одну порцию", style = MaterialTheme.typography.labelLarge)
                NutritionRow(r.nutrition_per_serving)
            }
            AppCard {
                Text("Ингредиенты", style = MaterialTheme.typography.titleMedium)
                if (r.ingredients.isEmpty()) Text("Не указаны")
                r.ingredients.forEach { item ->
                    Text(item.name + if (item.amount == null) " · количество не указано" else " · ${item.amount} ${item.unit?.takeIf { it.isNotBlank() } ?: "единица не указана"}")
                }
            }
            AppCard {
                Text("Приготовление", style = MaterialTheme.typography.titleMedium)
                if (r.steps.isEmpty()) Text("Шаги не указаны")
                r.steps.forEachIndexed { index, step -> Text("${index+1}. $step") }
            }
            if (r.servings != null && !state.pendingImport && !state.imported) {
                AppCard {
                    Text("Ваша порция", style = MaterialTheme.typography.titleMedium)
                    AppTextField(portions, { portions = it; vm.invalidatePreview() }, "Количество порций", enabled = !state.busy, keyboardType = KeyboardType.Decimal)
                    AppButton("Предпросмотр", onClick = { vm.preview(id, portions) },
                        enabled = parseRecipeServings(portions) != null && !state.busy)
                }
            }
        }
        state.preview?.takeIf { it.recipe_id == id && recipe?.version == it.version }?.let { p ->
            AppCard {
                Text("Предпросмотр · ${p.servings} порций", style = MaterialTheme.typography.titleMedium)
                p.ingredients.forEach { i -> Text(i.name + if (i.amount == null) " · количество не указано" else " · ${i.amount} ${i.unit?.takeIf { it.isNotBlank() } ?: "единица не указана"}") }
                NutritionRow(p.nutrition)
                if (!p.import_enabled) {
                    val n = p.nutrition
                    Text(if (n == null || listOf(n.calories, n.protein_g, n.fat_g, n.carbs_g).any { it == null })
                        "Не хватает КБЖУ для точной записи. Доступен предпросмотр без добавления в дневник."
                    else "Импорт пока выключен. Карточка доступна только для чтения.")
                }
                if (p.import_enabled && !state.imported && !state.pendingImport) {
                    listOf("breakfast" to "Завтрак", "lunch" to "Обед", "dinner" to "Ужин", "snack" to "Перекус").forEach { (key,title) ->
                        FilterChip(selected = meal == key, onClick = { meal = key }, label = { Text(title) }, enabled = !state.busy)
                    }
                    AppButton("Добавить эту порцию", enabled = !state.busy, onClick = { confirm = true })
                }
            }
        }
        if (state.pendingImport && !state.imported) {
            FeatureInlineNotice(text = "Если сохранение не подтверждено, повтор использует тот же ключ и не добавит вторую запись.")
            AppButton("Повторить отправку", onClick = { vm.import(id, meal) }, enabled = !state.busy)
        }
        if (state.error != null && recipe != null && !state.pendingImport) {
            AppButton("Обновить рецепт", onClick = { vm.load(id) }, enabled = !state.busy, isSecondary = true)
        }
        val confirmedPreview = state.preview?.takeIf { it.recipe_id == id && recipe?.version == it.version }
        if (confirm && confirmedPreview != null) AlertDialog(onDismissRequest = { confirm = false },
            title = { Text("Добавить порцию в дневник?") },
            text = { Text("«" + confirmedPreview.title + "» · " + confirmedPreview.servings +
                " порций. Сохранится снимок состава. Изменения рецепта в боте не изменят запись.") },
            confirmButton = { TextButton(onClick = { confirm = false; vm.import(id, meal) }) { Text("Подтвердить") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Отмена") } })
    }
}
