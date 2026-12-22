package com.example.healtapp.features.activity.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

/** The caller decides whether an authenticated decision can be remembered. */
@Composable
internal fun WorkoutMapModeButton(
    onlineEnabled: Boolean,
    onOnlineChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    canRememberDecision: Boolean = false,
    enabled: Boolean = true,
) {
    var showConsent by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    IconButton(
        enabled = enabled,
        onClick = { if (onlineEnabled) onOnlineChange(false) else showConsent = true },
        modifier = modifier.clip(CircleShape).background(
            if (onlineEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        ),
    ) {
        Icon(
            Icons.Filled.Map,
            contentDescription = if (onlineEnabled) "Выключить онлайн-карту" else "Включить онлайн-карту",
            tint = if (onlineEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
    }
    if (showConsent) {
        AlertDialog(
            onDismissRequest = { showConsent = false },
            title = { Text("Онлайн-карта OpenFreeMap") },
            text = {
                Column {
                    Text("Для показа карты сервис получит IP-адрес и запросы видимых участков, по которым можно приблизительно определить местоположение. История тренировок, аккаунт и GPS-трек не отправляются поставщику. Можно выключить карту в любой момент; запись маршрута продолжится локально.")
                    if (canRememberDecision) {
                        Text("Выбор действует для текущего входа. Его можно изменить кнопкой карты.")
                    }
                    TextButton(onClick = { runCatching { uriHandler.openUri("https://openfreemap.org/privacy/") } }) {
                        Text("Политика приватности OpenFreeMap")
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showConsent = false }) { Text("Оставить схему") } },
            confirmButton = {
                TextButton(onClick = { showConsent = false; onOnlineChange(true) }) { Text("Включить карту") }
            },
        )
    }
}
/** Appears on the first workout without taking focus or preventing local Start. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkoutMapConsentPrompt(canRememberDecision: Boolean, onChoice: (Boolean) -> Unit) {
    val uriHandler = LocalUriHandler.current
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
            Text("Показывать карту OpenFreeMap?", style = MaterialTheme.typography.titleSmall)
            Text(
                "Сервис получит IP и запросы участков карты, по которым можно определить примерное местоположение. GPS-трек не передаётся." +
                    if (canRememberDecision) " Выбор сохранится для текущего входа." else " Только для этой тренировки.",
                style = MaterialTheme.typography.bodySmall,
            )
            FlowRow {
                TextButton(onClick = { onChoice(true) }) { Text("Включить карту") }
                TextButton(onClick = { onChoice(false) }) { Text("Оставить схему") }
                TextButton(onClick = { runCatching { uriHandler.openUri("https://openfreemap.org/privacy/") } }) {
                    Text("Приватность")
                }
            }
        }
    }
}
