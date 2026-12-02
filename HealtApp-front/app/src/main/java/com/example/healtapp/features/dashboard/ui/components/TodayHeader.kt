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

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = dateText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = greeting,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        BalanceRing(
            score = score,
            label = stringResource(R.string.today_balance_label),
            description = if (score != null) {
                stringResource(R.string.today_balance_desc, score)
            } else {
                stringResource(R.string.today_balance_desc_none)
            },
            modifier = Modifier.padding(vertical = 14.dp),
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Text(
                text = caption,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
