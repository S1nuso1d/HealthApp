package com.example.healtapp.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.example.healtapp.core.ui.animation.appPressScale
import com.example.healtapp.core.ui.haptics.rememberAppHaptics
import com.example.healtapp.core.ui.theme.brandingGradient
import com.example.healtapp.core.ui.theme.isAppDarkTheme

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isSecondary: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberAppHaptics()
    val clickWithFeedback = {
        haptics.tick()
        onClick()
    }
    // Кнопки — «таблетки», как в макете: спокойно и узнаваемо
    val shape = RoundedCornerShape(percent = 50)

    if (isSecondary) {
        OutlinedButton(
            onClick = clickWithFeedback,
            enabled = enabled,
            interactionSource = interaction,
            modifier = modifier
                .height(AppFormMetrics.ControlHeight)
                .appPressScale(interaction, pressedScale = 0.98f),
            shape = shape,
            border = BorderStroke(
                width = 1.5.dp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f),
            ),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    } else {
        Button(
            onClick = clickWithFeedback,
            enabled = enabled,
            interactionSource = interaction,
            modifier = modifier
                .height(AppFormMetrics.ControlHeight)
                .appPressScale(interaction, pressedScale = 0.98f),
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                // Главная кнопка — «чернильная»: тёмная на светлой теме, светлая на тёмной
                containerColor = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.background,
            ),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
