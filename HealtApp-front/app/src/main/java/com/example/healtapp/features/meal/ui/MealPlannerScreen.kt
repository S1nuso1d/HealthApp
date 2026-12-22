package com.example.healtapp.features.meal.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.animation.AppMotion
import com.example.healtapp.core.ui.animation.appMotionEnabled
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.components.FeatureScreenShell
import com.example.healtapp.features.meal.presentation.MEAL_QUESTIONNAIRE_STEPS
import com.example.healtapp.features.meal.presentation.MealCatalogCheck
import com.example.healtapp.features.meal.presentation.MealPlannerViewModel
import com.example.healtapp.features.mealplanning.MealPlanningScreen

@Composable
fun MealPlannerScreen(
    onBack: () -> Unit,
    onOpenReceptoria: (() -> Unit)? = null,
) {
    val viewModel: MealPlannerViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPreferences by rememberSaveable { mutableStateOf(false) }
    val goBack = {
        if (!viewModel.back()) {
            if (showPreferences) showPreferences = false else onBack()
        }
    }
    val step = state.step
    val draft = state.draft
    if (step != null && draft != null) {
        BackHandler(onBack = goBack)
        MealQuestionnaireScreen(
            step = step,
            draft = draft,
            profile = state.profile,
            saving = state.saving,
            error = state.saveError,
            onChange = viewModel::updateDraft,
            onBack = goBack,
            onContinue = if (step == MEAL_QUESTIONNAIRE_STEPS - 1) viewModel::confirm else viewModel::next,
            onEditStep = viewModel::editStep,
            returningToReview = state.returningToReview,
        )
        return
    }

    val catalog = state.catalogCheck
    if (!state.loading && state.loadError == null && catalog == null && state.saved != null && !showPreferences) {
        MealPlanningScreen(
            onBack = onBack,
            onOpenReceptoria = onOpenReceptoria,
            onOpenPreferences = { showPreferences = true },
        )
        return
    }
    if (catalog != null || showPreferences) BackHandler(onBack = goBack)
    FeatureScreenShell(
        title = if (showPreferences && catalog == null) "Пищевые предпочтения" else "План питания",
        subtitle = "",
        icon = Icons.Filled.Restaurant,
        onBack = goBack,
        scrollStateKey = if (catalog == null) "meal_planner" else "meal_planner_complete",
        compactHeader = true,
        centerTitle = true,
    ) {
        when {
            state.loading -> CircularProgressIndicator()
            state.loadError != null -> {
                FeatureInlineNotice(text = state.loadError.orEmpty(), isError = true)
                AppButton("Повторить", viewModel::reload)
            }
            catalog != null -> MealPreferencesCompletion(
                check = catalog,
                onRetry = viewModel::retryCatalog,
                onSummary = { showPreferences = true; viewModel.finishCompletion() },
                onRecipes = {
                    viewModel.finishCompletion()
                    showPreferences = false
                },
            )
            state.saved != null -> {
                AppButton("К плану питания", { showPreferences = false })
                MealRecipeSafetyText()
                MealPreferencesSummary(state.saved!!, state.profile, onEditStep = viewModel::editStep)
                AppButton("Изменить параметры", viewModel::beginEdit, isSecondary = true)
            }
        }
    }
}

@Composable
private fun MealPreferencesCompletion(
    check: MealCatalogCheck,
    onRetry: () -> Unit,
    onSummary: () -> Unit,
    onRecipes: () -> Unit,
) {
    val motion = appMotionEnabled()
    var showCheck by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { showCheck = true }

    AppCard(animateEnter = false, highlight = true) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (motion) {
                AnimatedVisibility(
                    visible = showCheck,
                    enter = fadeIn(AppMotion.tweenMedium()) + scaleIn(AppMotion.tweenMedium(), initialScale = 0.8f),
                ) { MealCompletionCheck() }
            } else {
                MealCompletionCheck()
            }
            Text("Параметры приняты", style = MaterialTheme.typography.titleLarge)
            when (check) {
                MealCatalogCheck.Loading -> {
                    Text("Подбираем рецепты по вашим параметрам", style = MaterialTheme.typography.bodyMedium)
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                }
                MealCatalogCheck.Failed -> {
                    FeatureInlineNotice(
                        text = "Не удалось загрузить каталог. Ваши параметры уже сохранены.",
                        isError = true,
                    )
                    AppButton("Повторить подбор", onRetry)
                }
                is MealCatalogCheck.Done -> {
                    Text("Подбор по вашим параметрам", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            check.total == 0 -> "Каталог пока пуст."
                            check.unknown == check.total -> "Каталог не сообщил, какие рецепты подходят."
                            check.matches.isEmpty() -> "В каталоге пока нет отмеченных совпадений."
                            else -> "Совпадений в каталоге: ${check.matches.size} из ${check.total}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (check.unknown in 1 until check.total) {
                        Text(
                            "У ${check.unknown} рецептов соответствие неизвестно.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    check.matches.take(3).forEach { recipe ->
                        Text("• ${recipe.title}", style = MaterialTheme.typography.bodySmall)
                    }
                    AppButton("Открыть рецепты и план", onRecipes)
                }
            }
        }
    }
    MealRecipeSafetyText()
    AppButton("К сохранённым параметрам", onSummary, isSecondary = true)
}

@Composable
private fun MealCompletionCheck() {
    Icon(
        Icons.Filled.CheckCircle,
        contentDescription = null,
        modifier = Modifier.size(36.dp),
        tint = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun MealRecipeSafetyText() {
    Text(
        "Подбор не гарантирует отсутствие аллергенов. Проверяйте состав.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
