package com.example.healtapp.features.profile.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Female
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.common.Constants
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.NumericRingField
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.core.ui.components.DatePickerField
import com.example.healtapp.core.ui.theme.chipSelectedColor
import com.example.healtapp.core.ui.theme.themedCardBlue
import com.example.healtapp.core.ui.theme.themedCardMint
import com.example.healtapp.features.onboarding.ui.components.ActivityLevelSelector
import com.example.healtapp.features.onboarding.ui.components.GoalSelector
import com.example.healtapp.features.profile.presentation.ProfileEditUiState

@Composable
fun ProfilePersonalDataFields(
    uiState: ProfileEditUiState,
    onFirstNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onNicknameChange: (String) -> Unit,
    onBirthDateChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onWeightChange: (String) -> Unit,
    onSexChange: (String) -> Unit,
    onIsVegetarianChange: (Boolean) -> Unit,
    onHasAllergiesChange: (Boolean) -> Unit,
    onAllergiesTextChange: (String) -> Unit,
    onSave: () -> Unit,
    includeSave: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTextField(
            value = uiState.firstName,
            onValueChange = onFirstNameChange,
            label = "Имя",
            enabled = true,
        )
        AppTextField(
            value = uiState.lastName,
            onValueChange = onLastNameChange,
            label = "Фамилия",
            enabled = true,
        )
        AppTextField(
            value = uiState.nickname,
            onValueChange = onNicknameChange,
            label = "Никнейм",
            enabled = true,
        )
        DatePickerField(
            value = uiState.birthDate,
            onValueChange = onBirthDateChange,
            label = "Дата рождения",
            enabled = true,
        )
        Text(
            text = "Пол",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Constants.Sex.MALE to "Мужской", Constants.Sex.FEMALE to "Женский").forEach { (sex, label) ->
                val selected = uiState.sex == sex
                val color by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    label = "sexSelection",
                )
                FilterChip(
                    modifier = Modifier.weight(1f),
                    selected = selected,
                    onClick = { onSexChange(sex) },
                    label = { Text(label) },
                    leadingIcon = { Icon(if (sex == Constants.Sex.MALE) Icons.Filled.Male else Icons.Filled.Female, null) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = color, selectedContainerColor = color),
                )
            }
        }
        NumericRingField(
            label = "Рост", value = uiState.height, unit = "см",
            min = 50, max = 250, initial = 170,
            enabled = !uiState.isSaving && !uiState.isLoading,
            onValueChange = onHeightChange,
        )
        NumericRingField(
            label = "Вес", value = uiState.weight, unit = "кг",
            min = 200, max = 3500, scale = 10, initial = 700,
            enabled = !uiState.isSaving && !uiState.isLoading,
            onValueChange = onWeightChange,
        )
        if (includeSave) {
            AppButton(
                text = when {
                    uiState.isSaving -> "Сохраняем..."
                    uiState.isLoading -> "Загрузка..."
                    else -> "Сохранить данные"
                },
                enabled = !uiState.isSaving && !uiState.isLoading,
                onClick = onSave,
            )
        }
    }
}

@Composable
fun ProfileGoalsHabitsFields(
    uiState: ProfileEditUiState,
    onGoalChange: (String) -> Unit,
    onActivityLevelChange: (String) -> Unit,
    onSave: () -> Unit,
    includeSave: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Цель и уровень активности",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        GoalSelector(
            selectedGoal = uiState.goal.ifBlank { Constants.Goals.IMPROVE_ENERGY },
            onGoalSelected = onGoalChange,
        )
        ActivityLevelSelector(
            selected = uiState.activityLevel.ifBlank { Constants.ActivityLevel.MEDIUM },
            onSelected = onActivityLevelChange,
        )
        if (includeSave) AppButton(
            text = when {
                uiState.isSaving -> "Сохраняем..."
                uiState.isLoading -> "Загрузка..."
                else -> "Сохранить"
            },
            enabled = !uiState.isSaving && !uiState.isLoading && !uiState.isChangingPassword,
            onClick = onSave,
        )
    }
}

@Composable
fun ProfileDietFields(
    uiState: ProfileEditUiState,
    onIsVegetarianChange: (Boolean) -> Unit,
    onHasAllergiesChange: (Boolean) -> Unit,
    onAllergiesTextChange: (String) -> Unit,
    onSave: () -> Unit,
    includeSave: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Вегетарианец?",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = !uiState.isVegetarian,
                onClick = { onIsVegetarianChange(false) },
                label = { Text("Нет") },
            )
            FilterChip(
                selected = uiState.isVegetarian,
                onClick = { onIsVegetarianChange(true) },
                label = { Text("Да") },
                leadingIcon = { Icon(Icons.Filled.Eco, contentDescription = null) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = chipSelectedColor(themedCardMint()),
                ),
            )
        }
        Text(
            text = "Аллергии?",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = !uiState.hasAllergies,
                onClick = { onHasAllergiesChange(false) },
                label = { Text("Нет") },
            )
            FilterChip(
                selected = uiState.hasAllergies,
                onClick = { onHasAllergiesChange(true) },
                label = { Text("Да") },
            )
        }
        if (uiState.hasAllergies) {
            AppTextField(
                uiState.allergiesText,
                onAllergiesTextChange,
                label = "На что аллергия",
            )
        }
        if (includeSave) {
            AppButton(
                text = if (uiState.isSaving) "Сохраняем..." else "Сохранить",
                enabled = !uiState.isSaving && !uiState.isLoading,
                onClick = onSave,
            )
        }
    }
}
