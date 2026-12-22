package com.example.healtapp.features.meal.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.data.network.dto.profile.MealPreferencesDto
import com.example.healtapp.data.network.dto.profile.ProfileDto
import com.example.healtapp.features.meal.presentation.mealCuisineOptions
import com.example.healtapp.features.meal.presentation.mealDietOptions
import com.example.healtapp.features.meal.presentation.mealEquipmentOptions
import com.example.healtapp.features.meal.presentation.mealPriorityOptions
import com.example.healtapp.features.meal.presentation.mealRestrictionOptions
import com.example.healtapp.features.meal.presentation.mealSkillOptions
import com.example.healtapp.features.meal.presentation.mealSlotOptions
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun MealPreferencesSummary(
    preferences: MealPreferencesDto,
    profile: ProfileDto?,
    onEditStep: (Int) -> Unit,
) {
    val profileNumbers = listOf(
        profile?.target_daily_calories to "ккал",
        profile?.target_protein_g to "г белка",
        profile?.target_fat_g to "г жиров",
        profile?.target_carbs_g to "г углеводов",
    ).mapNotNull { (value, units) -> nutritionGoalValue(value)?.let { "$it $units" } }
    AppCard(animateEnter = false, quiet = true) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Текущая цель профиля", style = MaterialTheme.typography.titleMedium)
            Text(
                if (profile == null) "Цель профиля пока недоступна" else confirmedMealGoalLabel(profile.goal),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (profileNumbers.isNotEmpty()) {
                Text(
                    profileNumbers.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (profile != null && (profile.is_vegetarian == true || profile.has_allergies == true)) {
                val restrictions = listOfNotNull(
                    "вегетарианское питание".takeIf { profile.is_vegetarian == true },
                    (profile.allergies_text?.takeIf(String::isNotBlank)?.let { "аллергены: $it" } ?: "указаны аллергии")
                        .takeIf { profile.has_allergies == true },
                )
                Text(
                    "В профиле отдельно сохранены: ${restrictions.joinToString(" · ")}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    val rows = listOf(
        "Стиль питания" to (mealDietOptions[preferences.diet_style] ?: "Неизвестный вариант"),
        "Ограничения и аллергии" to
            "Ограничения: ${namedOptions(preferences.restrictions, mealRestrictionOptions)}\nАллергены: ${freeText(preferences.allergies)}",
        "Исключённые продукты" to freeText(preferences.excluded_foods),
        "Кухни" to
            "Любимые: ${namedOptions(preferences.liked_cuisines, mealCuisineOptions)}\nНелюбимые: ${namedOptions(preferences.disliked_cuisines, mealCuisineOptions)}",
        "Навыки готовки" to (mealSkillOptions[preferences.skill] ?: "Неизвестный вариант"),
        "Кухонная техника" to namedOptions(preferences.equipment, mealEquipmentOptions),
        "Приёмы пищи" to namedOptions(preferences.meal_slots, mealSlotOptions),
        "Время на готовку" to (preferences.max_cooking_minutes?.let { "До $it мин." } ?: "Без ограничения"),
        "Приоритеты" to mealPriorityOptions.entries.joinToString("\n") { (id, label) ->
            "$label: ${preferences.priorities[id]?.takeIf { it in 1..5 }?.let { "$it/5" } ?: "Не указано"}"
        },
    )
    AppCard(animateEnter = false, quiet = true) {
        Column {
            rows.forEachIndexed { index, (title, value) ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget)
                        .clickable(role = Role.Button, onClickLabel = "Изменить: $title") { onEditStep(index) }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

internal fun nutritionGoalValue(value: Number?): String? =
    value?.toDouble()?.takeIf { it.isFinite() && it >= 0.0 }?.let {
        NumberFormat.getNumberInstance(Locale.forLanguageTag("ru-RU")).apply {
            maximumFractionDigits = 1
            isGroupingUsed = false
        }.format(it)
    }

internal fun confirmedMealGoalLabel(raw: String?): String = when (raw?.trim()?.lowercase()) {
    null, "" -> "Цель не указана"
    "lose_weight" -> "Снижение веса"
    "gain_muscle" -> "Набор мышечной массы"
    "improve_energy" -> "Больше энергии"
    "better_sleep" -> "Лучше спать"
    "maintain", "maintain_weight" -> "Поддержание веса"
    else -> raw.orEmpty().trim().takeIf { it.any { char -> char in 'А'..'я' || char == 'ё' || char == 'Ё' } }
        ?: "Другая цель"
}

private fun namedOptions(values: List<String>, options: Map<String, String>): String =
    values.mapNotNull { it.trim().takeIf(String::isNotEmpty) }
        .map { options[it] ?: "Неизвестный вариант" }.distinct().joinToString(", ").ifBlank { "Не указаны" }

private fun freeText(values: List<String>): String =
    values.map { it.trim() }.filter(String::isNotEmpty).joinToString(", ").ifBlank { "Не указаны" }
