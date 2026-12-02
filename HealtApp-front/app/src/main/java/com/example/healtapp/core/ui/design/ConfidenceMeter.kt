package com.example.healtapp.core.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.animation.AppMotion

/**
 * «Насколько мы уверены»: 4 штрих-деления и подпись словами ("Скорее всего", а не "87.3%").
 * level — от 0 до steps.
 */
@Composable
fun ConfidenceMeter(
    level: Int,
    caption: String,
    modifier: Modifier = Modifier,
    steps: Int = 4,
) {
    val filled = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.outline.copy(alpha = 0.9f)

    Row(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = caption },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(steps) { index ->
            val color by animateColorAsState(
                targetValue = if (index < level) filled else empty,
                animationSpec = AppMotion.tweenMedium(),
                label = "confidence_step_$index",
            )
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .width(16.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color),
            )
        }
        Text(
            text = caption,
            modifier = Modifier.padding(start = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
