package com.example.healtapp.features.dashboard.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.design.BalanceRing
import androidx.compose.ui.unit.lerp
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
    collapseFraction: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val ru = Locale.forLanguageTag("ru")
    val dateText = LocalDate.now()
        .format(DateTimeFormatter.ofPattern("EEEE, d MMMM", ru))
        .replaceFirstChar { it.uppercase(ru) }

    val progress = collapseFraction.coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(lerp(270.dp, 72.dp, progress)),
    ) {
        val ringSize = lerp(168.dp, 52.dp, progress)
        val ringX = lerp((maxWidth - 168.dp) / 2, maxWidth - ringSize, progress)
        val ringY = lerp(64.dp, 0.dp, progress)
        val greetingWidth = lerp(maxWidth, maxWidth - ringSize - 12.dp, progress)

        Column(
            modifier = Modifier
                .width(greetingWidth)
                .align(Alignment.TopStart),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                greeting,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                dateText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
            Text(
                caption,
                modifier = Modifier.alpha(1f - progress),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        BalanceRing(
            score = score,
            label = "Баланс дня",
            description = if (score == null) "Баланс дня пока недоступен" else "Баланс дня $score из 100",
            diameter = ringSize,
            strokeWidth = lerp(14.dp, 7.dp, progress),
            labelAlpha = (1f - progress * 2.5f).coerceIn(0f, 1f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = ringX, y = ringY),
        )
    }
}
