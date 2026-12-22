package com.example.healtapp.features.activity.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler

/** Opt-in for this screen/workout; no persistent consent across sessions/accounts. */
@Composable
internal fun WorkoutMapModeButton(
    onlineEnabled: Boolean,
    onOnlineChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showConsent by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    IconButton(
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