package com.example.healtapp.core.ui.design

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign

/**
 * Главное кольцо дня: одна крупная цифра вместо россыпи показателей.
 * Дуга заполняется при появлении, число «набегает» синхронно с ней.
 * score == null — данных ещё нет: показываем пустое кольцо и «—».
 */
@Composable
fun BalanceRing(
    score: Int?,
    label: String,
    description: String,
    modifier: Modifier = Modifier,
    diameter: Dp = 190.dp,
    strokeWidth: Dp = 16.dp,
) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }

    val spec = tween<Float>(durationMillis = 900, easing = FastOutSlowInEasing)
    val sweep by animateFloatAsState(
        targetValue = if (score == null || !started) 0f else score.coerceIn(0, 100) / 100f,
        animationSpec = spec,
        label = "balance_sweep",
    )
    val shown by animateIntAsState(
        targetValue = if (started) (score ?: 0).coerceIn(0, 100) else 0,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "balance_number",
    )

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val arcColor = MaterialTheme.colorScheme.primary

    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Box(
        modifier = modifier.size(diameter).clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val topLeft = Offset(stroke / 2, stroke / 2)
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke),
            )
            if (sweep > 0f) {
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = 360f * sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (score == null) "—" else shown.toString(),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = (56 / scale).sp,
                    lineHeight = (60 / scale).sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = (14 / scale.coerceAtLeast(1.3f) * 1.3f).sp,
                    lineHeight = (20 / scale).sp,
                ),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
