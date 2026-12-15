package com.example.healtapp.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.animation.AppMotion
import com.example.healtapp.core.ui.theme.accentColor
import com.example.healtapp.core.ui.theme.contentPrimaryColor

@Composable
fun ProgressRing(
    progress: Float,
    text: String,
    color: Color = accentColor(),
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    textColor: Color = contentPrimaryColor(),
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = AppMotion.springGentle(),
        label = "progressRing",
    )
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.size(72.dp),
            color = color,
            trackColor = trackColor,
            strokeWidth = 7.dp,
            strokeCap = StrokeCap.Round,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = textColor,
        )
    }
}

