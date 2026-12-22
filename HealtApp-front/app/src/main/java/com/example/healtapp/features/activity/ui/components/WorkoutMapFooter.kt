package com.example.healtapp.features.activity.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
internal fun WorkoutMapFooter(
    mode: WorkoutMapMode,
    hasPosition: Boolean,
    modifier: Modifier = Modifier,
    failedChoice: Boolean? = null,
    onRetrySave: () -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    val hasCredits = mode == WorkoutMapMode.Online
    val text = when (mode) {
        WorkoutMapMode.Online -> "OpenFreeMap · © OpenMapTiles · © OpenStreetMap contributors"
        WorkoutMapMode.WaitingForGps -> "Онлайн-карта появится после определения GPS"
        WorkoutMapMode.Unavailable -> "Карта недоступна · GPS-схема"
        WorkoutMapMode.Local -> if (hasPosition) "GPS-схема · без онлайн-карты" else "GPS-схема · ждём GPS"
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = text,
                modifier = Modifier.then(
                    if (hasCredits) Modifier.clickable(onClickLabel = "Условия и авторство карты") {
                        runCatching { uriHandler.openUri("https://openfreemap.org/#attribution") }
                    } else Modifier,
                ).padding(horizontal = 10.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
            )
            if (failedChoice != null) {
                Text(
                    if (failedChoice) "Карта включена сейчас, но выбор не сохранился."
                    else "Карта отключена сейчас, но выбор не сохранился. Повторите сохранение перед выходом.",
                    modifier = Modifier.padding(horizontal = 10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                TextButton(onClick = onRetrySave) { Text("Повторить сохранение") }
            }
        }
    }
}
