package com.example.healtapp.features.profile.ui.components

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppMessageBanner
import com.example.healtapp.core.ui.components.AppMessageType
import com.example.healtapp.core.ui.components.NumericRingField
import com.example.healtapp.core.ui.theme.areaMoveColor
import com.example.healtapp.core.ui.theme.screenBackgroundGradient
import com.example.healtapp.core.ui.theme.areaSleepColor
import com.example.healtapp.core.ui.theme.areaWaterColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileGoalsEditSheet(
    visible: Boolean,
    targetSleep: String,
    targetWater: String,
    targetSteps: String,
    isSaving: Boolean,
    error: String? = null,
    canRetry: Boolean = false,
    onDismiss: () -> Unit,
    onSleepChange: (String) -> Unit,
    onWaterChange: (String) -> Unit,
    onStepsChange: (String) -> Unit,
    onSave: () -> Unit,
    additionalFields: @Composable () -> Unit = {},
) {
    if (!visible) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
        containerColor = screenBackgroundGradient().first(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Дневные цели",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Закрыть")
                }
            }

            NumericRingField(
                label = "Шаги", value = targetSteps, unit = "шагов",
                min = 1000, max = 100_000, initial = 8000, step = 100,
                accentColor = areaMoveColor(), enabled = !isSaving,
                onValueChange = onStepsChange,
            )
            NumericRingField(
                label = "Сон", value = targetSleep, unit = "ч",
                min = 1, max = 96, scale = 4, initial = 32,
                accentColor = areaSleepColor(), enabled = !isSaving,
                onValueChange = onSleepChange,
            )
            NumericRingField(
                label = "Вода", value = targetWater, unit = "мл",
                min = 50, max = 10_000, initial = 2000, step = 50,
                accentColor = areaWaterColor(), enabled = !isSaving,
                onValueChange = onWaterChange,
            )

            additionalFields()
            error?.let { AppMessageBanner(text = it, type = AppMessageType.Error) }

            AppButton(
                text = if (isSaving) "Сохраняем…" else if (error != null && canRetry) "Повторить" else "Сохранить цели",
                onClick = onSave,
                enabled = !isSaving,
            )
        }
    }
}
