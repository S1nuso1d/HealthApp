package com.example.healtapp.features.profile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.floor
import kotlin.math.ceil
import java.util.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import java.time.format.DateTimeFormatter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.common.BmiHelper
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.SectionHeader
import com.example.healtapp.core.ui.components.NumericRingField
import com.example.healtapp.data.preferences.GentleMode
import com.example.healtapp.data.preferences.WeightEntry
import java.time.LocalDate

@Composable
fun ProfileBodyStatsCard(
    heightCm: String,
    weightKg: String,
    weightHistory: List<WeightEntry> = emptyList(),
    weightWeeklyReminder: String? = null,
    modifier: Modifier = Modifier,
    age: String = "",
    onOpenWeight: (() -> Unit)? = null,
) {
    val gentle by GentleMode.enabled.collectAsStateWithLifecycle()
    if (gentle) {
        AppCard(modifier = modifier) { Text("Показатели тела скрыты") }
        return
    }
    val bmi = BmiHelper.calculate(BmiHelper.parseMetric(heightCm), BmiHelper.parseMetric(weightKg))
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppCard(animateEnter = false) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader("Показатели тела")
                MetricLine("Рост", heightCm.ifBlank { "—" } + " см")
                if (bmi != null) {
                    BmiScale(bmi, (age.toIntOrNull() ?: 0) >= 20)
                } else {
                    MetricLine("ИМТ", "—")
                }
            }
        }
        AppCard(onClick = onOpenWeight, animateEnter = false) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader("Вес")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        LatestWeightSummary(weightKg, weightHistory, MaterialTheme.typography.headlineMedium)
                    }
                    if (onOpenWeight != null) Text("›", style = MaterialTheme.typography.headlineMedium)
                }
                WeightSparkline(weightHistory, Modifier.fillMaxWidth().height(88.dp))
                weightWeeklyReminder?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

private fun bmiColor(category: BmiHelper.Category): Color = when (category) {
    BmiHelper.Category.UNDERWEIGHT -> Color(0xFF397EBA)
    BmiHelper.Category.NORMAL -> Color(0xFF25855B)
    BmiHelper.Category.OVERWEIGHT -> Color(0xFFB36B16)
    BmiHelper.Category.OBESE -> Color(0xFFC64C4C)
}

@Composable
private fun BmiScale(bmi: BmiHelper.Result, adult: Boolean) {
    val colors = listOf(Color(0xFF40A9E8), Color(0xFF30C96B), Color(0xFFFFBE00), Color(0xFFFF8900))
    val names = listOf("Недостаток веса", "Норма", "Лишний вес", "Ожирение")
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val marker = MaterialTheme.colorScheme.onSurface
    val neutral = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surface
    val position = when {
        bmi.value < 18.5f -> .25f * ((bmi.value - 12f) / 6.5f).coerceIn(0f, 1f)
        bmi.value < 25f -> .25f + .29f * (bmi.value - 18.5f) / 6.5f
        bmi.value < 30f -> .54f + .21f * (bmi.value - 25f) / 5f
        else -> .75f + .25f * ((bmi.value - 30f) / 10f).coerceIn(0f, 1f)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(BmiHelper.formatValue(bmi.value), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text("ИМТ", style = MaterialTheme.typography.bodySmall, color = muted)
        }
        Box(Modifier.width(1.dp).height(42.dp).background(neutral))
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(if (adult) bmi.labelRu else "Не определён", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = if (adult) bmiColor(bmi.category) else marker)
            Text("Уровень", style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
    HorizontalDivider(color = neutral)
    Spacer(Modifier.height(8.dp))
    Canvas(Modifier.fillMaxWidth().height(34.dp)) {
        val pad = 7.dp.toPx()
        val w = (size.width - 2 * pad).coerceAtLeast(1f)
        val y = 12.dp.toPx()
        val h = 20.dp.toPx()
        val radius = h / 2f
        drawRoundRect(if (adult) colors.last() else neutral, Offset(pad, y), Size(w, h), androidx.compose.ui.geometry.CornerRadius(radius))
        if (adult) {
            drawRoundRect(colors[0], Offset(pad, y), Size(w * .25f, h), androidx.compose.ui.geometry.CornerRadius(radius))
            drawRect(colors[0], Offset(pad + radius, y), Size((w * .25f - radius).coerceAtLeast(0f), h))
            drawRect(colors[1], Offset(pad + w * .25f, y), Size(w * .29f, h))
            drawRect(colors[2], Offset(pad + w * .54f, y), Size(w * .21f, h))
            listOf(.25f, .54f, .75f).forEach { f -> drawLine(surface, Offset(pad + w*f, y), Offset(pad + w*f, y+h), 1.5.dp.toPx()) }
        }
        val x = pad + w * position
        val arrow = Path().apply { moveTo(x-5.dp.toPx(), 2.dp.toPx()); lineTo(x+5.dp.toPx(), 2.dp.toPx()); lineTo(x, y); close() }
        drawPath(arrow, marker)
    }
    if (adult) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(20.dp)) {
            val w = maxWidth - 14.dp
            listOf(.25f to "18,5", .54f to "25,0", .75f to "30,0").forEach { (f, label) ->
                Text(label, Modifier.offset(x = 7.dp + w*f - 18.dp).width(36.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = muted)
            }
        }
        for (row in 0..1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in row*2..row*2+1) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(10.dp).background(colors[i], RoundedCornerShape(3.dp)))
                        Text(names[i], style = MaterialTheme.typography.labelSmall, color = muted)
                    }
                }
            }
        }
    } else {
        Text("Для определения уровня необходим возраст от 20 лет", style = MaterialTheme.typography.labelSmall, color = muted)
    }
}

@Composable
private fun MetricLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun WeightSparkline(entries: List<WeightEntry>, modifier: Modifier) {
    val valid = validWeightMeasurements(entries).takeLast(8)
    if (valid.isEmpty()) return
    val values = valid.map { it.weightKg }
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant
    Column {
    Canvas(modifier) {
        val pad = 5.dp.toPx()
        for (fraction in listOf(.2f, .5f, .8f)) {
            val y = size.height * fraction
            drawLine(track, Offset(pad, y), Offset(size.width - pad, y), 1.dp.toPx())
        }
        val lo = values.minOrNull() ?: return@Canvas
        val hi = values.maxOrNull() ?: return@Canvas
        val span = (hi - lo).coerceAtLeast(.5f)
        val points = values.mapIndexed { i, v -> Offset(if (values.size == 1) size.width / 2f else pad + (size.width - 2*pad) * i / values.lastIndex, size.height/2 - (v - (hi+lo)/2)/span * (size.height-2*pad)) }
        if (points.size > 1) {
            val area = Path().apply {
                moveTo(points.first().x, size.height - pad)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, size.height - pad)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = .26f), color.copy(alpha = 0f))))
        }
        points.zipWithNext().forEach { (a,b) -> drawLine(color,a,b, 2.dp.toPx(), StrokeCap.Round) }
        points.forEach { drawCircle(color, 3.dp.toPx(), it) }
    }
    if (valid.isNotEmpty()) {
        val format = DateTimeFormatter.ofPattern("dd.MM")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (valid.size == 1) Arrangement.Center else Arrangement.SpaceBetween) {
            Text(LocalDate.parse(valid.first().date).format(format), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (valid.size > 1) Text(LocalDate.parse(valid.last().date).format(format), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    }
}

@Composable
fun ProfileWeightDetail(weight: String, history: List<WeightEntry>, height: String, age: String, tab: Int = 0, onTabChange: (Int) -> Unit = {}, period: Int = 30) {
    val gentle by GentleMode.enabled.collectAsStateWithLifecycle()
    if (gentle) return
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(18.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("Последний", "Тренды").forEachIndexed { i, label ->
            Surface(onClick = { onTabChange(i) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), color = if (tab == i) MaterialTheme.colorScheme.surface else Color.Transparent) {
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) { Text(label, fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal) }
            }
        }
    }
    if (tab == 1) {
        WeightTrends(history, period)
        return
    }
    AppCard {
        LatestWeightSummary(weight, history, MaterialTheme.typography.displaySmall)
        WeightSparkline(history, Modifier.fillMaxWidth().height(100.dp))
    }
    val bmi = BmiHelper.calculate(height, weight)
    val adult = (age.toIntOrNull() ?: 0) >= 20
    val range = if (adult) BmiHelper.parseMetric(height)?.let { BmiHelper.healthyWeightRangeKg(it) } else null
    AppCard {
        SectionHeader("Состав тела")
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(range?.let { "%.0f–%.0f кг".format(it.first, it.second) } ?: "—", style = MaterialTheme.typography.titleLarge)
                Text("Диапазон веса", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.width(1.dp).height(44.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                val tint = if (adult && bmi != null) bmiColor(bmi.category) else MaterialTheme.colorScheme.onSurface
                Text(bmi?.let { BmiHelper.formatValue(it.value) } ?: "—", style = MaterialTheme.typography.titleLarge, color = tint)
                Text(if (adult && bmi != null) "ИМТ · ${bmi.labelRu}" else "ИМТ", style = MaterialTheme.typography.labelSmall, color = tint)
            }
        }
    }
}

@Composable
private fun WeightTrends(history: List<WeightEntry>, period: Int) {
    val end = LocalDate.now()
    val start = end.minusDays(period.toLong() - 1)
    val entries = history.filter { entry ->
        entry.weightKg.isFinite() && entry.weightKg > 0f && runCatching {
            LocalDate.parse(entry.date) in start..end
        }.getOrDefault(false)
    }.sortedBy { it.date }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surface
    fun format(v: Float) = String.format(Locale.forLanguageTag("ru-RU"), "%.1f", v)
    Text("Вес", Modifier.fillMaxWidth().padding(top = 18.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        listOf("Начальный вес" to entries.firstOrNull(), "Последний вес" to entries.lastOrNull()).forEach { (label, entry) ->
            Column(Modifier.weight(1f)) {
                Text(entry?.let { format(it.weightKg) + " кг" } ?: "—", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text(label, style = MaterialTheme.typography.bodyMedium, color = muted)
                entry?.let { Text(weightMeasurementDetails(it), style = MaterialTheme.typography.bodyMedium, color = muted) }
            }
        }
    }
    if (entries.isEmpty()) {
        Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) { Text("Нет измерений за период", color = muted) }
    } else {
        val min = entries.minOf { it.weightKg }
        val max = entries.maxOf { it.weightKg }
        val step = ceil(((max - min) / 3f).coerceAtLeast(.5f) * 2f) / 2f
        val low = floor((min - step / 2f) / step) * step
        val high = ceil((max + step / 2f) / step) * step
        val ticks = (0..4).map { high - (high - low) * it / 4f }
        Row(Modifier.fillMaxWidth().height(240.dp)) {
            Canvas(Modifier.weight(1f).fillMaxHeight()) {
                val pad = 6.dp.toPx()
                val bottom = size.height - pad
                fun y(v: Float) = pad + (high - v) / (high - low) * (bottom - pad)
                ticks.forEach { drawLine(track, Offset(pad, y(it)), Offset(size.width - pad, y(it)), 1.dp.toPx()) }
                val points = entries.map { entry ->
                    val fraction = (LocalDate.parse(entry.date).toEpochDay() - start.toEpochDay()).toFloat() / (period - 1).coerceAtLeast(1)
                    Offset(pad + fraction * (size.width - 2 * pad), y(entry.weightKg))
                }
                if (points.size > 1) {
                    val area = Path().apply {
                        moveTo(points.first().x, bottom)
                        points.forEach { lineTo(it.x, it.y) }
                        lineTo(points.last().x, bottom)
                        close()
                    }
                    drawPath(area, Brush.verticalGradient(listOf(accent.copy(alpha = .38f), accent.copy(alpha = .02f))))
                    points.zipWithNext().forEach { (a, b) -> drawLine(accent, a, b, 2.5.dp.toPx(), StrokeCap.Round) }
                }
                points.forEach { drawCircle(accent, 4.dp.toPx(), it); drawCircle(surface, 2.dp.toPx(), it) }
            }
            Column(Modifier.width(42.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.End) {
                ticks.forEach { Text(format(it), style = MaterialTheme.typography.labelSmall, color = muted) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(end = 42.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val formatter = DateTimeFormatter.ofPattern("dd.MM")
            (0..3).forEach { i -> Text(start.plusDays((period - 1L) * i / 3).format(formatter), style = MaterialTheme.typography.labelSmall, color = muted) }
        }
    }
    meaningfulWeightTrendDelta(entries)?.let { delta ->
        val formatted = (if (delta > 0f) "+" else "") + format(delta) + " кг"
        val description = if (delta > 0f) "Увеличение за период" else "Снижение за период"
        AppCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Изменения", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(description, style = MaterialTheme.typography.bodyMedium, color = muted)
                }
                Text(formatted, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

internal fun meaningfulWeightTrendDelta(entries: List<WeightEntry>): Float? {
    if (entries.size < 2) return null
    val first = entries.first().weightKg
    val last = entries.last().weightKg
    if (!first.isFinite() || !last.isFinite()) return null
    // Compare the stored measurements' decimal values, not binary Float rounding.
    val delta = last.toString().toBigDecimal() - first.toString().toBigDecimal()
    return delta.toFloat().takeIf { it.isFinite() && delta.abs() >= "0.05".toBigDecimal() }
}

private val weightDateFormatter = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.forLanguageTag("ru-RU"))

internal fun validWeightMeasurements(history: List<WeightEntry>): List<WeightEntry> =
    history.filter { it.weightKg.isFinite() && it.weightKg > 0 && runCatching { LocalDate.parse(it.date) }.isSuccess }
        .sortedBy { LocalDate.parse(it.date) }

internal fun weightMeasurementDetails(entry: WeightEntry): String {
    val date = LocalDate.parse(entry.date).format(weightDateFormatter)
    val source = when (entry.source) {
        "manual" -> "Введено вручную"
        else -> "Источник не указан"
    }
    return "$date · $source"
}

@Composable
private fun LatestWeightSummary(
    profileWeight: String,
    history: List<WeightEntry>,
    valueStyle: androidx.compose.ui.text.TextStyle,
) {
    val latest = validWeightMeasurements(history).lastOrNull()
    val storedWeight = BmiHelper.parseMetric(profileWeight)
    val measured = latest?.let { String.format(Locale.forLanguageTag("ru-RU"), "%.1f кг", it.weightKg) }
    val hasProfileWeight = storedWeight?.let { it.isFinite() && it > 0f } == true
    val value = measured ?: if (hasProfileWeight) "$profileWeight кг" else "Нет данных о весе"
    val subtitle = when {
        latest != null -> weightMeasurementDetails(latest)
        hasProfileWeight -> "Вес в профиле. Дата измерения и источник не указаны."
        else -> null
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(value, style = if (measured != null || hasProfileWeight) valueStyle else MaterialTheme.typography.titleMedium)
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ProfileWeightAddButton(
    weight: String,
    saving: Boolean,
    onSave: (String) -> Unit,
    modifier: Modifier = Modifier,
    saveConfirmed: Boolean = false,
    saveError: String? = null,
    canRetry: Boolean = false,
) {
    val gentle by GentleMode.enabled.collectAsStateWithLifecycle()
    if (gentle) return
    var editing by rememberSaveable { mutableStateOf(false) }
    var awaitingSave by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(saveConfirmed, awaitingSave, saving) {
        if (awaitingSave && saveConfirmed && !saving) {
            editing = false
            awaitingSave = false
        }
    }
    FloatingActionButton(modifier = modifier, shape = RoundedCornerShape(28.dp), onClick = {
        if (!saving) {
            draft = weight
            awaitingSave = false
            editing = true
        }
    }) { Icon(Icons.Filled.Add, contentDescription = "Добавить вес") }
    if (editing) {
        val error = saveError.takeIf { awaitingSave }
        AlertDialog(onDismissRequest = {
            if (!saving) { editing = false; awaitingSave = false }
        }, title = { Text("Добавить вес") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumericRingField("Вес", draft, "кг", 200, 3500, scale = 10, initial = 700, enabled = !saving, onValueChange = {
                    awaitingSave = false
                    draft = it
                })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }, confirmButton = {
            TextButton(
                enabled = !saving && BmiHelper.parseMetric(draft)?.let { it in 20f..350f } == true,
                onClick = { awaitingSave = true; onSave(draft.replace(',', '.')) },
            ) { Text(if (saving) "Сохраняем…" else if (error != null && canRetry) "Повторить" else "Сохранить") }
        }, dismissButton = {
            TextButton(enabled = !saving, onClick = { editing = false; awaitingSave = false }) { Text("Отмена") }
        })
    }
}
