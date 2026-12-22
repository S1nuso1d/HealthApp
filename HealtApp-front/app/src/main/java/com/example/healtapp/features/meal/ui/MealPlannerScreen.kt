package com.example.healtapp.features.meal.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import com.example.healtapp.core.ui.components.FeatureScreenShell
import com.example.healtapp.features.meal.presentation.MealPlannerViewModel

@Composable
fun MealPlannerScreen(
    onBack: () -> Unit,
    onRecipePlanning: () -> Unit = {},
) {
    val viewModel: MealPlannerViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val goBack = { if (!viewModel.back()) onBack() }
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
            onContinue = if (step == 9) viewModel::confirm else viewModel::next,
        )
        return
    }

    FeatureScreenShell(
        title = "План питания",
        subtitle = "",
        icon = Icons.Filled.Restaurant,
        onBack = onBack,
        scrollStateKey = "meal_planner",
        compactHeader = true,
        centerTitle = true,
    ) {
        when {
            state.loading -> CircularProgressIndicator()
            state.loadError != null -> {
                FeatureInlineNotice(text = state.loadError.orEmpty(), isError = true)
                AppButton("Повторить", viewModel::reload)
            }
            state.saved != null -> {
                AppButton("Рецепты и меню на неделю", onRecipePlanning)
                Text(
                    "Параметры помогают выбирать блюда, но не гарантируют отсутствие аллергенов. Проверяйте состав.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MealPreferencesSummary(state.saved!!, state.profile)
                AppButton("Изменить параметры", viewModel::beginEdit, isSecondary = true)
            }
        }
    }
}
