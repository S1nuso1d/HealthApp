package com.example.healtapp.features.dashboard.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.healtapp.R
import com.example.healtapp.core.ui.design.BalanceRing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Верх экрана «Сегодня»: дата, приветствие и одно главное кольцо дня.
 * Вместо градиентного блока — спокойный фон и одна крупная цифра.
 */
@Composable
fun TodayHeader(
    greeting: String,
    score: Int?,
    caption: String,
    modifier: Modifier = Modifier,
) {
    val ru = Locale.forLanguageTag("ru")
    val dateText = LocalDate.now()
        .format(DateTimeFormatter.ofPattern("EEEE, d MMMM", ru))
        .replaceFirstChar { it.uppercase(ru) }

    androidx.compose.foundation.layout.Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(dateText, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(greeting, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(score?.toString() ?: "—", style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary)
            Text("Баланс дня", style = MaterialTheme.typography.labelMedium)
        }
    }
}
