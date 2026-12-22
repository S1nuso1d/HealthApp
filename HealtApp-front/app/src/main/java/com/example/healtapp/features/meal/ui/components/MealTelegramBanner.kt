package com.example.healtapp.features.meal.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val RECEPTORIA_BOT_URL = "https://t.me/ReceptoriaBot"
private val Context.mealTelegramPreferences by preferencesDataStore(name = "meal_telegram_banner")
private val dismissedKey = booleanPreferencesKey("dismissed")
private val dismissedInProcess = MutableStateFlow(false)

/** Install-wide promotional opt-out, independent of login and server. */
@Composable
internal fun MealTelegramBanner(onOpenBot: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.applicationContext
    val store = remember(app) { app.mealTelegramPreferences }
    val visible by remember(store) {
        store.data.map { preferences -> preferences[dismissedKey] != true }
            .catch { error -> if (error is IOException) emit(false) else throw error }
            .combine(dismissedInProcess) { storedVisible, justDismissed -> storedVisible && !justDismissed }
    }.collectAsState(initial = false)
    val coroutine = rememberCoroutineScope()
    if (!visible) return

    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceVariant,
        contentColor = colors.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val ink = colors.onSurfaceVariant
            val plane = colors.surfaceVariant
            Canvas(Modifier.size(24.dp)) {
                drawCircle(ink)
                val u = size.width / 24f
                val path = Path().apply {
                    moveTo(4.7f * u, 11.6f * u)
                    lineTo(18.9f * u, 6.4f * u)
                    lineTo(16.7f * u, 17.9f * u)
                    lineTo(12.1f * u, 14.5f * u)
                    lineTo(9.8f * u, 16.7f * u)
                    lineTo(10.2f * u, 13.3f * u)
                    lineTo(16.1f * u, 8.7f * u)
                    lineTo(8.7f * u, 13.0f * u)
                    close()
                }
                drawPath(path, plane)
            }
            Text(
                text = "Receptoria",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
            )
            Button(
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.onSurface,
                    contentColor = colors.surface,
                ),
                onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RECEPTORIA_BOT_URL)))
                    } catch (_: ActivityNotFoundException) {
                        onOpenBot()
                    }
                },
            ) { Text("В Telegram") }
            IconButton(onClick = {
                dismissedInProcess.value = true
                coroutine.launch(start = CoroutineStart.UNDISPATCHED) {
                    withContext(NonCancellable) {
                        try {
                            store.edit { it[dismissedKey] = true }
                        } catch (_: IOException) {
                            // Stay dismissed for the running installation process if storage is unavailable.
                        }
                    }
                }
            }) {
                Icon(Icons.Filled.Close, contentDescription = "Больше не показывать баннер Receptoria")
            }
        }
    }
}
