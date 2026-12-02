package com.example.healtapp.core.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties

/** Блокирующее окно: сервер больше не поддерживает эту версию приложения (ответ 426). */
@Composable
fun UpdateRequiredDialog() {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text("Нужно обновить приложение") },
        text = {
            Text("Эта версия HealthApp больше не поддерживается. Обновите приложение, чтобы продолжить.")
        },
        confirmButton = {
            TextButton(onClick = { openStorePage(context) }) { Text("Обновить") }
        },
    )
}

private fun openStorePage(context: Context) {
    val packageName = context.packageName.removeSuffix(".debug")
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(market)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
