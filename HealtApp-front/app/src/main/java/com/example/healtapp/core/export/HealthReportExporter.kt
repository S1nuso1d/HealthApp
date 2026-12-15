package com.example.healtapp.core.export

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.healtapp.BuildConfig
import com.example.healtapp.core.common.LocaleRu
import com.example.healtapp.data.network.dto.export.DoctorReportDto
import com.example.healtapp.data.network.dto.export.ExportReportDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object HealthReportExporter {

    fun buildReportText(report: ExportReportDto): String {
        val dateFmt = DateTimeFormatter.ofPattern("d MMMM yyyy", LocaleRu)
        return buildString {
            appendLine("HealthApp — отчёт о здоровье")
            appendLine(
                "Период: ${report.meta?.startDate.orEmpty()} — ${report.meta?.endDate.orEmpty()} " +
                    "(${report.meta?.periodDays?.let { "$it дн." } ?: "длительность не указана"})",
            )
            appendLine("Сформирован: ${LocalDate.now().format(dateFmt)}")
            appendLine()
            report.profile?.let { profile ->
                appendLine("Профиль")
                profile.age?.let { appendLine("• Возраст: $it") }
                profile.heightCm?.let { appendLine("• Рост: ${it.toInt()} см") }
                profile.weightKg?.let { appendLine("• Вес: ${"%.1f".format(it)} кг") }
                profile.goal?.let { appendLine("• Цель: $it") }
                appendLine()
            }
            val scores = report.scores.orEmpty()
            if (scores.isNotEmpty()) {
                appendLine("Средние баллы за период")
                scores["health_score"]?.let { appendLine("• Health score: $it") }
                scores["sleep_score"]?.let { appendLine("• Сон: $it") }
                scores["hydration_score"]?.let { appendLine("• Вода: $it") }
                scores["activity_score"]?.let { appendLine("• Активность: $it") }
                scores["nutrition_score"]?.let { appendLine("• Питание: $it") }
                scores["state_score"]?.let { appendLine("• Состояние: $it") }
                appendLine()
            }
            if (report.daily.isNotEmpty()) {
                appendLine("Дни")
                report.daily.takeLast(31).forEach { day ->
                    val values = buildList {
                        day.sleepHours?.let { add("сон ${"%.1f".format(it)} ч") }
                        day.waterMl?.let { add("вода ${it.toInt()} мл") }
                        day.steps?.let { add("шаги $it") }
                        day.calories?.let { add("энергия ${it.toInt()} ккал") }
                        day.caffeineMg?.let { add("кофеин ${it.toInt()} мг") }
                        day.activeMinutes?.let { add("активность $it мин") }
                        day.workouts?.let { add("тренировки $it") }
                        day.stateScore?.let { add("состояние ${"%.1f".format(it)}") }
                    }
                    val details = values.takeIf { it.isNotEmpty() }?.joinToString(", ")
                        ?: "нет записанных показателей"
                    appendLine("• ${day.date ?: "дата не указана"}: $details")
                }
            }
            appendLine()
            appendLine("Сформировано в HealthApp")
        }
    }

    fun buildDoctorReportText(report: DoctorReportDto): String {
        val categoryNames = mapOf(
            "sleep" to "Сон",
            "hydration" to "Вода",
            "nutrition" to "Питание",
            "activity" to "Активность",
            "state" to "Самочувствие",
            "measurements" to "Измерения",
            "symptoms" to "Симптомы",
            "medication_intakes" to "Фактический приём лекарств",
        )
        val fieldNames = mapOf(
            "started_at" to "Начало",
            "ended_at" to "Окончание",
            "recorded_at" to "Дата и время",
            "duration_hours" to "Продолжительность, ч",
            "quality_score" to "Оценка качества",
            "deep_sleep_minutes" to "Глубокий сон, мин",
            "rem_sleep_minutes" to "Быстрый сон (REM), мин",
            "amount_ml" to "Объём, мл",
            "drink_type" to "Тип напитка",
            "meal_type" to "Приём пищи",
            "name" to "Название",
            "calories" to "Калорийность, ккал",
            "protein_g" to "Белки, г",
            "fat_g" to "Жиры, г",
            "carbs_g" to "Углеводы, г",
            "activity_type" to "Вид активности",
            "duration_minutes" to "Продолжительность, мин",
            "steps" to "Шаги",
            "distance_km" to "Расстояние, км",
            "calories_burned" to "Сожжено, ккал",
            "average_heart_rate" to "Средний пульс, уд/мин",
            "mood" to "Настроение",
            "energy" to "Энергия",
            "stress" to "Стресс",
            "focus" to "Концентрация",
            "wellbeing" to "Самочувствие",
            "notes" to "Заметки",
            "symptom" to "Симптом",
            "severity" to "Выраженность, из 10",
            "medication_name" to "Препарат",
            "dosage" to "Дозировка",
            "period_end" to "Окончание периода",
            "metric" to "Показатель",
            "value1" to "Значение",
            "value2" to "Дополнительное значение",
            "text_value" to "Текстовое значение",
            "source" to "Источник данных",
        )
        return buildString {
            appendLine("HealthApp — медицинский отчёт")
            appendLine("Период: ${report.meta.startDate.orEmpty()} — ${report.meta.endDate.orEmpty()}")
            report.meta.periodDays?.let { appendLine("Продолжительность: $it дн.") }
            appendLine()
            report.data.forEach { (category, records) ->
                appendLine(categoryNames[category] ?: category)
                if (records.isEmpty()) {
                    appendLine("Записей за выбранный период нет")
                } else {
                    records.forEachIndexed { index, record ->
                        appendLine("Запись ${index + 1}")
                        record.forEach { (field, value) ->
                            if (value != null) {
                                appendLine("• ${fieldNames[field] ?: field}: $value")
                            }
                        }
                    }
                }
                appendLine()
            }
            report.disclaimer?.let {
                appendLine(it)
                appendLine()
            }
            appendLine("Сформировано в HealthApp")
        }
    }

    suspend fun shareDoctorReport(
        context: Context,
        report: DoctorReportDto,
    ) = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val pdfFile = File(dir, "doctor_report_${System.currentTimeMillis()}.pdf")
        writeDoctorReportPdf(pdfFile, buildDoctorReportText(report), report)
        val uri = fileUri(context, pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "HealthApp — отчёт для врача")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(
                Intent.createChooser(intent, "Поделиться медицинским отчётом").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        }
    }

    suspend fun shareReport(
        context: Context,
        report: ExportReportDto,
        csvBytes: ByteArray?,
    ) = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val text = buildReportText(report)
        val txtFile = File(dir, "health_report_$stamp.txt").apply { writeText(text) }
        val pdfFile = File(dir, "health_report_$stamp.pdf")
        writePdf(pdfFile, text)
        val csvFile = csvBytes?.let { bytes ->
            File(dir, "health_report_$stamp.csv").apply { writeBytes(bytes) }
        }
        val uris = buildList {
            add(fileUri(context, pdfFile))
            add(fileUri(context, txtFile))
            csvFile?.let { add(fileUri(context, it)) }
        }
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "application/pdf"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            putExtra(Intent.EXTRA_SUBJECT, "HealthApp — отчёт")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        withContext(Dispatchers.Main) {
            val chooser = Intent.createChooser(intent, "Экспорт отчёта").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    private fun fileUri(context: Context, file: File) = FileProvider.getUriForFile(
        context,
        "${BuildConfig.APPLICATION_ID}.fileprovider",
        file,
    )

    internal data class DoctorReportChart(
        val title: String,
        val unit: String,
        val values: List<Pair<LocalDate, Double>>,
    )

    internal fun buildDoctorReportCharts(report: DoctorReportDto): List<DoctorReportChart> {
        data class MetricDefinition(
            val category: String,
            val field: String,
            val title: String,
            val unit: String,
            val aggregation: (List<Double>) -> Double,
        )

        val definitions = listOf(
            MetricDefinition("sleep", "duration_hours", "Продолжительность сна", "ч") { it.sum() },
            MetricDefinition("hydration", "amount_ml", "Потребление воды", "мл") { it.sum() },
            MetricDefinition("nutrition", "calories", "Полученная энергия", "ккал") { it.sum() },
            MetricDefinition("activity", "steps", "Количество шагов", "шагов") { it.sum() },
            MetricDefinition("symptoms", "severity", "Максимальная выраженность симптомов", "из 10") { it.maxOrNull() ?: 0.0 },
        )

        return definitions.mapNotNull { definition ->
            val records = report.data[definition.category].orEmpty()
            val daily = records.mapNotNull { record ->
                val rawDate = record["recorded_at"] ?: record["started_at"]
                val dateText = rawDate?.toString()?.take(10) ?: return@mapNotNull null
                val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
                    ?: return@mapNotNull null
                val value = (record[definition.field] as? Number)?.toDouble()
                    ?: record[definition.field]?.toString()?.toDoubleOrNull()
                    ?: return@mapNotNull null
                if (!value.isFinite() || value < 0.0) return@mapNotNull null
                date to value
            }.groupBy({ it.first }, { it.second })
                .toSortedMap()
                .map { (date, values) -> date to definition.aggregation(values) }
            daily.takeIf { it.isNotEmpty() }?.let {
                DoctorReportChart(definition.title, definition.unit, it)
            }
        }
    }

    private fun writeDoctorReportPdf(file: File, text: String, report: DoctorReportDto) {
        val document = PdfDocument()
        try {
            val paint = Paint().apply {
                textSize = 11f
                isAntiAlias = true
            }
            val pageWidth = 595
            val pageHeight = 842
            val margin = 40f
            val lineHeight = 16f
            val linesPerPage = ((pageHeight - margin * 2) / lineHeight).toInt()
            val maxTextWidth = pageWidth - margin * 2
            val wrappedLines = text.lines().flatMap { line -> wrapPdfLine(line, paint, maxTextWidth) }
            val textPages = wrappedLines.chunked(linesPerPage.coerceAtLeast(1))
            textPages.forEachIndexed { index, pageLines ->
                val page = document.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create(),
                )
                var y = margin + 12f
                pageLines.forEach { line ->
                    page.canvas.drawText(line, margin, y, paint)
                    y += lineHeight
                }
                document.finishPage(page)
            }
            buildDoctorReportCharts(report).forEachIndexed { index, chart ->
                val page = document.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth, pageHeight, textPages.size + index + 1).create(),
                )
                drawDoctorReportChart(page.canvas, chart, pageWidth, pageHeight)
                document.finishPage(page)
            }
            file.outputStream().use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }

    private fun drawDoctorReportChart(
        canvas: android.graphics.Canvas,
        chart: DoctorReportChart,
        pageWidth: Int,
        pageHeight: Int,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            textSize = 16f
        }
        canvas.drawText(chart.title, 40f, 64f, paint)
        paint.textSize = 10f
        canvas.drawText("Только дни с фактическими записями · \${chart.unit}", 40f, 86f, paint)

        val left = 58f
        val top = 130f
        val right = pageWidth - 40f
        val bottom = pageHeight - 100f
        val chartWidth = right - left
        val chartHeight = bottom - top
        val maxValue = chart.values.maxOf { it.second }.let { if (it <= 0.0) 1.0 else it * 1.15 }
        paint.strokeWidth = 1f
        canvas.drawLine(left, top, left, bottom, paint)
        canvas.drawLine(left, bottom, right, bottom, paint)

        val slotWidth = chartWidth / chart.values.size
        val barWidth = (slotWidth * 0.58f).coerceAtMost(22f)
        chart.values.forEachIndexed { index, (date, value) ->
            val barHeight = (value / maxValue * chartHeight).toFloat()
            val centerX = left + slotWidth * (index + 0.5f)
            val bar = RectF(
                centerX - barWidth / 2f,
                bottom - barHeight,
                centerX + barWidth / 2f,
                bottom,
            )
            paint.style = Paint.Style.FILL
            canvas.drawRect(bar, paint)
            paint.textSize = 8f
            paint.textAlign = Paint.Align.CENTER
            val label = date.format(DateTimeFormatter.ofPattern("dd.MM"))
            canvas.drawText(label, centerX, bottom + 18f, paint)
            val valueLabel = if (value % 1.0 == 0.0) value.toLong().toString()
                else String.format(java.util.Locale.ROOT, "%.1f", value)
            canvas.drawText(valueLabel, centerX, (bottom - barHeight - 7f).coerceAtLeast(top + 10f), paint)
        }
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 9f
        canvas.drawText("Значения агрегированы по календарным дням; отсутствующие дни не заменены нулями.", 40f, pageHeight - 48f, paint)
    }

    private fun writePdf(file: File, text: String) {
        val document = PdfDocument()
        val paint = Paint().apply {
            textSize = 11f
            isAntiAlias = true
        }
        val lines = text.lines()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val lineHeight = 16f
        val linesPerPage = ((pageHeight - margin * 2) / lineHeight).toInt()
        val maxTextWidth = pageWidth - margin * 2
        val wrappedLines = lines.flatMap { line -> wrapPdfLine(line, paint, maxTextWidth) }
        wrappedLines.chunked(linesPerPage.coerceAtLeast(1)).forEachIndexed { index, pageLines ->
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create(),
            )
            var y = margin + 12f
            pageLines.forEach { line ->
                page.canvas.drawText(line, margin, y, paint)
                y += lineHeight
            }
            document.finishPage(page)
        }
        try {
            file.outputStream().use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }

    private fun wrapPdfLine(line: String, paint: Paint, maxWidth: Float): List<String> {
        if (line.isEmpty()) return listOf("")
        val result = mutableListOf<String>()
        var current = StringBuilder()
        line.split(Regex("\\s+")).forEach { word ->
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) result += current.toString()
                current = StringBuilder()
                var remaining = word
                while (remaining.isNotEmpty() && paint.measureText(remaining) > maxWidth) {
                    var splitAt = remaining.length
                    while (splitAt > 1 && paint.measureText(remaining.substring(0, splitAt)) > maxWidth) {
                        splitAt--
                    }
                    result += remaining.substring(0, splitAt)
                    remaining = remaining.substring(splitAt)
                }
                current.append(remaining)
            }
        }
        if (current.isNotEmpty()) result += current.toString()
        return result.ifEmpty { listOf("") }
    }
}
