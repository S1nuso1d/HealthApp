package com.example.healtapp.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.example.healtapp.core.ui.animation.appPressScale
import com.example.healtapp.core.ui.haptics.rememberAppHaptics
import com.example.healtapp.core.ui.theme.Dimens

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

    val buttonModifier = modifier
        .heightIn(min = AppFormMetrics.ControlHeight)
        .appPressScale(interaction, pressedScale = 0.98f)

    if (isSecondary) {
        OutlinedButton(
            onClick = clickWithFeedback,
            enabled = enabled,
            interactionSource = interaction,
            modifier = buttonModifier,
            shape = shape,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            border = BorderStroke(
                width = Dimens.BorderWidth,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.32f else 0.12f),
            ),
        ) {
            Text(
                text = text,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    } else {
        Button(
            onClick = clickWithFeedback,
            enabled = enabled,
            interactionSource = interaction,
            modifier = buttonModifier,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                // Главная кнопка — «чернильная»: тёмная на светлой теме, светлая на тёмной
                containerColor = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.background,
            ),
        ) {
            Text(
                text = text,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
