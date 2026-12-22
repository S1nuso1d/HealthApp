package com.example.healtapp.features.mealplanning

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.healtapp.core.legal.LegalLinks
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
internal fun PlanningCookingScreen(recipe: PlanningRecipe, onBack: () -> Unit) {
    var stepIndex by rememberSaveable(recipe.id, recipe.version) { mutableIntStateOf(-1) }
    var deadlines by rememberSaveable(recipe.id, recipe.version) { mutableStateOf(LongArray(recipe.steps.size)) }
    val step = recipe.steps.getOrNull(stepIndex)
    val isCooking = step != null
    val goBack = {
        if (isCooking) stepIndex = -1 else onBack()
    }
    BackHandler(onBack = goBack)

    Box(Modifier.fillMaxSize()) {
        AppScreen(
            title = "Готовка",
            centerTitle = true,
            onNavigateBack = goBack,
            scrollStateKey = "cook_${recipe.id}_$stepIndex",
            extraBottomPadding = 105.dp,
        ) {
            PlanningRecipeHero(recipe, planned = true, compact = isCooking)
            if (step == null) {
                recipe.description?.takeIf(String::isNotBlank)?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
                Text("Ингредиенты", style = MaterialTheme.typography.titleMedium)
                if (recipe.ingredients.isEmpty()) {
                    Text("Ингредиенты не указаны.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    AppCard(animateEnter = false, quiet = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recipe.ingredients.forEach { ingredient ->
                                val qty = ingredient.amount?.let { amount ->
                                    if (amount % 1.0 == 0.0) amount.toLong().toString()
                                    else amount.toString().replace('.', ',')
                                }
                                val amount = listOfNotNull(qty, ingredient.unit?.takeIf(String::isNotBlank)).joinToString(" ")
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(ingredient.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    if (amount.isNotBlank()) Text(amount, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                if (recipe.steps.isEmpty()) {
                    Text("Шаги приготовления не указаны.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Text("Шаг ${stepIndex + 1} из ${recipe.steps.size}", style = MaterialTheme.typography.titleMedium)
                AppCard(animateEnter = false) {
                    Text(step.text, style = MaterialTheme.typography.bodyLarge)
                }
                val duration = step.timerSeconds?.takeIf { it > 0 }
                if (duration != null) {
                    CookingTimer(
                        durationSeconds = duration,
                        deadline = deadlines.getOrElse(stepIndex) { 0L },
                        onDeadline = { next -> deadlines = deadlines.copyOf().apply { set(stepIndex, next) } },
                    )
                }
            }
        }

        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (step == null) {
                if (recipe.steps.isNotEmpty()) AppButton("Начать готовку", { stepIndex = 0 })
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppButton("Назад", { stepIndex-- }, enabled = stepIndex > 0, isSecondary = true, modifier = Modifier.weight(1f))
                    val lastStep = stepIndex == recipe.steps.lastIndex
                    AppButton(
                        if (lastStep) "Завершить" else "Далее",
                        onClick = {
                            if (lastStep) {
                                deadlines = LongArray(recipe.steps.size)
                                onBack()
                            } else stepIndex++
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

internal fun recipePortionLabel(servings: Double?, planned: Boolean): String {
    if (servings == null || !servings.isFinite() || servings <= 0.0) return "Количество порций не указано"
    val amount = java.math.BigDecimal.valueOf(servings).stripTrailingZeros().toPlainString().replace('.', ',')
    return if (planned) "Запланировано порций: $amount" else "Порций в рецепте: $amount"
}

@Composable
internal fun PlanningRecipeHero(recipe: PlanningRecipe, planned: Boolean, compact: Boolean = false) {
    val photo = planningRecipePhoto(recipe.imageKey)
    val context = LocalContext.current
    AppCard(animateEnter = false, quiet = true) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (compact) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RecipeImage(recipe.imageKey)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(recipe.title, style = MaterialTheme.typography.titleMedium)
                        Text(recipePortionLabel(recipe.servings, planned), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth().height(170.dp).clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                    if (photo != null) {
                        Image(painterResource(photo.resource), contentDescription = "Фото сервировки блюда",
                            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Text("Фото пока нет", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(recipe.title, style = MaterialTheme.typography.headlineSmall)
                Text(recipePortionLabel(recipe.servings, planned), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (photo != null) {
                    Text("Фото сервировки: ${photo.author} · ${photo.license} · размер изменён",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        photo.source?.let { url -> TextButton(onClick = { LegalLinks.openUrl(context, url) }) { Text("Источник") } }
                        TextButton(onClick = { LegalLinks.openUrl(context, photo.licenseUrl) }) { Text("Лицензия") }
                    }
                }
            }
        }
    }
}

internal fun cookingRemainingSeconds(deadline: Long, elapsedNow: Long): Long =
    (deadline - elapsedNow).coerceAtLeast(0L).let { remaining -> remaining / 1000L + if (remaining % 1000L == 0L) 0L else 1L }

@Composable
private fun CookingTimer(durationSeconds: Int, deadline: Long, onDeadline: (Long) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var now by remember(deadline) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(lifecycle, deadline) {
        if (deadline > 0L) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                now = SystemClock.elapsedRealtime()
                if (now < deadline) delay(minOf(250L, deadline - now))
            } while (now < deadline)
        }
    }
    val remaining = if (deadline > 0L) cookingRemainingSeconds(deadline, now) else durationSeconds.toLong()
    val finished = deadline > 0L && remaining == 0L
    AppCard(animateEnter = false, quiet = true) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Таймер шага", style = MaterialTheme.typography.titleMedium)
            Text(
                if (finished) "Время вышло" else String.format(Locale.ROOT, "%02d:%02d", remaining / 60L, remaining % 60L),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                "Таймер показан в приложении и не отправляет уведомлений.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppButton(if (deadline > 0L) "Запустить заново" else "Запустить таймер", {
                onDeadline(SystemClock.elapsedRealtime() + durationSeconds * 1000L)
            })
            if (deadline > 0L) AppButton("Сбросить", { onDeadline(0L) }, isSecondary = true)
        }
    }
}
