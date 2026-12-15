package com.example.healtapp.core.export

import com.example.healtapp.data.network.dto.export.DoctorReportDto
import com.example.healtapp.data.network.dto.export.DoctorReportMetaDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthReportExporterTest {

    @Test
    fun doctorReportUsesReadableRussianCategoryAndFieldNames() {
        val report = DoctorReportDto(
            meta = DoctorReportMetaDto(
                startDate = "2026-12-01",
                endDate = "2026-12-15",
                periodDays = 15,
            ),
            data = linkedMapOf(
                "sleep" to listOf(
                    linkedMapOf(
                        "duration_hours" to 7.5,
                        "deep_sleep_minutes" to 92,
                    ),
                ),
                "medication_intakes" to listOf(
                    linkedMapOf(
                        "medication_name" to "Препарат А",
                        "dosage" to "1 таблетка",
                    ),
                ),
            ),
            disclaimer = "Данные не являются медицинским заключением.",
        )

        val text = HealthReportExporter.buildDoctorReportText(report)

        assertTrue(text.contains("Сон"))
        assertTrue(text.contains("Продолжительность, ч: 7.5"))
        assertTrue(text.contains("Глубокий сон, мин: 92"))
        assertTrue(text.contains("Фактический приём лекарств"))
        assertTrue(text.contains("Препарат: Препарат А"))
        assertTrue(text.contains("Дозировка: 1 таблетка"))
        assertTrue(text.contains("Данные не являются медицинским заключением."))
        assertFalse(text.contains("duration_hours"))
        assertFalse(text.contains("medication_name"))
    }

    @Test
    fun doctorReportDoesNotInventRecordsForEmptyCategories() {
        val report = DoctorReportDto(
            meta = DoctorReportMetaDto(startDate = "2026-12-01", endDate = "2026-12-15"),
            data = mapOf("hydration" to emptyList()),
        )

        val text = HealthReportExporter.buildDoctorReportText(report)

        assertTrue(text.contains("Вода"))
        assertTrue(text.contains("Записей за выбранный период нет"))
        assertFalse(text.contains("0 мл"))
    }

    @Test
    fun doctorReportChartsAggregateOnlyRecordedValuesByDate() {
        val report = DoctorReportDto(
            meta = DoctorReportMetaDto(startDate = "2026-12-01", endDate = "2026-12-04"),
            data = mapOf(
                "hydration" to listOf(
                    mapOf("recorded_at" to "2026-12-01T08:00:00Z", "amount_ml" to 250),
                    mapOf("recorded_at" to "2026-12-01T13:00:00Z", "amount_ml" to 350),
                    mapOf("recorded_at" to "2026-12-03T09:00:00Z", "amount_ml" to 400),
                    mapOf("recorded_at" to "2026-12-04T09:00:00Z", "amount_ml" to -100),
                    mapOf("amount_ml" to 500),
                ),
            ),
        )

        val chart = HealthReportExporter.buildDoctorReportCharts(report).single()

        assertEquals("Потребление воды", chart.title)
        assertEquals(
            listOf(
                java.time.LocalDate.parse("2026-12-01") to 600.0,
                java.time.LocalDate.parse("2026-12-03") to 400.0,
            ),
            chart.values,
        )
    }

    @Test
    fun doctorReportDoesNotCreateChartsForEmptyOrUnusableData() {
        val report = DoctorReportDto(
            meta = DoctorReportMetaDto(),
            data = mapOf(
                "hydration" to emptyList(),
                "sleep" to listOf(
                    mapOf("started_at" to "not-a-date", "duration_hours" to 7.0),
                    mapOf("started_at" to "2026-12-01T22:00:00Z", "duration_hours" to -1.0),
                ),
            ),
        )

        assertTrue(HealthReportExporter.buildDoctorReportCharts(report).isEmpty())
    }

    @Test
    fun doctorReportKeepsUnknownFieldsInsteadOfDroppingThem() {
        val report = DoctorReportDto(
            meta = DoctorReportMetaDto(),
            data = mapOf(
                "future_category" to listOf(
                    mapOf("new_metric" to "значение"),
                ),
            ),
        )

        val text = HealthReportExporter.buildDoctorReportText(report)

        assertTrue(text.contains("future_category"))
        assertTrue(text.contains("new_metric: значение"))
    }
}
