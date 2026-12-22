package com.example.healtapp.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.animation.AppAnimatedVisibility

@Composable
fun GlobalPendingSyncBanner(
    count: Int,
    heldCount: Int = 0,
    isFlushing: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    ageReviewCount: Int = 0,
) {
    var showReview by rememberSaveable { mutableStateOf(false) }
    val ready = (count - heldCount).coerceAtLeast(0)
    val label = when {
        isFlushing -> "Отправляем готовые записи…"
        heldCount >= count -> "Записи сохранены. Нужна проверка"
        heldCount > 0 -> "Готово: $ready · Нужна проверка: $heldCount"
        count == 1 -> "1 запись ждёт подключения. Нажмите, чтобы отправить."
        else -> "Ожидают подключения: $count. Нажмите, чтобы отправить."
    }
    if (showReview && count > 0) {
        AlertDialog(
            onDismissRequest = { showReview = false },
            title = { Text("Проверка офлайн-записей") },
            text = {
                Text(buildString {
                    if (ageReviewCount > 0) {
                        append("Давние записи или записи без времени сохранения: $ageReviewCount. ")
                    }
                    if (heldCount > ageReviewCount) {
                        append("Для других записей не подтверждены данные очереди, аккаунт или сервер либо запись отклонена. ")
                    }
                    append("Эти записи сохранены на устройстве и автоматически не отправятся. Сначала проверьте дневник: запись могла успеть попасть на сервер.")
                })
            },
            confirmButton = {
                if (ready > 0 && !isFlushing) {
                    TextButton(onClick = { showReview = false; onTap() }) { Text("Отправить готовые") }
                }
            },
            dismissButton = { TextButton(onClick = { showReview = false }) { Text("Закрыть") } },
        )
    }
    AppAnimatedVisibility(visible = count > 0, modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isFlushing) {
                    if (heldCount > 0) showReview = true else onTap()
                },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
fun GlobalLanTunnelBanner(
    visible: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppAnimatedVisibility(visible = visible, modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onTap),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f),
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Вы не в домашней сети — вставьте туннель к серверу",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
    }
}
