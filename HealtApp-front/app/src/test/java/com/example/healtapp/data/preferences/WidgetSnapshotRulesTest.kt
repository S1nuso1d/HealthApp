package com.example.healtapp.data.preferences

import com.example.healtapp.data.network.offline.OfflineScope
import com.example.healtapp.data.network.dto.hydration.HydrationDto
import com.example.healtapp.data.network.dto.hydration.HydrationSummaryDto
import com.example.healtapp.widget.isWidgetWaterPreset
import com.example.healtapp.widget.observedWaterFor
import com.example.healtapp.widget.withObservedCalories
import com.example.healtapp.widget.withObservedSteps
import com.example.healtapp.widget.withObservedWater
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class WidgetSnapshotRulesTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private val now = Instant.parse("2026-12-22T21:05:00Z")
    private val scope = WidgetSnapshotScope(OfflineScope("https://example.invalid/", 1), "session1", LocalDate.of(2026, 12, 23))

    @Test fun expiredOrChangedIdentityCannotDisplay() {
        assertTrue(isCurrentWidgetSnapshot(scope, scope, now.minusSeconds(20).toEpochMilli(), now, zone))
        assertFalse(isCurrentWidgetSnapshot(scope, scope, now.minusSeconds(600).toEpochMilli(), now, zone))
        assertFalse(isCurrentWidgetSnapshot(scope, scope, now.plusSeconds(5).toEpochMilli(), now, zone))
        assertFalse(isCurrentWidgetSnapshot(scope, null, now.toEpochMilli(), now, zone))
        assertFalse(isCurrentWidgetSnapshot(scope, scope.copy(sessionId = "session2"), now.toEpochMilli(), now, zone))
        assertFalse(isCurrentWidgetSnapshot(scope, scope.copy(account = scope.account.copy(userId = 2)), now.toEpochMilli(), now, zone))
        assertFalse(isCurrentWidgetSnapshot(scope, scope.copy(account = scope.account.copy(origin = "https://other.invalid/")), now.toEpochMilli(), now, zone))
    }

    @Test fun undatedEmptyHydrationDoesNotEstablishZeroForLocalDay() {
        val today = "2026-12-23"
        assertNull(HydrationSummaryDto().observedWaterFor(1, today))
        val row = HydrationDto(1, 1, 250, "2026-12-23T09:00:00")
        assertEquals(250, HydrationSummaryDto(250, listOf(row)).observedWaterFor(1, today))
        assertNull(HydrationSummaryDto(250, listOf(row)).observedWaterFor(2, today))
        assertNull(HydrationSummaryDto(250, listOf(row)).observedWaterFor(1, "2026-12-22"))
    }

    @Test fun onlyConfirmedMetricsDistinguishZeroFromUnknown() {
        assertTrue(WidgetSnapshot().withObservedSteps(0).stepsObserved)
        assertFalse(WidgetSnapshot().withObservedSteps(null).stepsObserved)
        assertTrue(WidgetSnapshot().withObservedWater(0).waterObserved)
        assertFalse(WidgetSnapshot().withObservedWater(null).waterObserved)
        assertTrue(WidgetSnapshot().withObservedCalories(listOf(0f)).caloriesObserved)
        assertFalse(WidgetSnapshot().withObservedCalories(listOf(100f, null)).caloriesObserved)
        assertTrue(isWidgetWaterPreset(250))
        assertFalse(isWidgetWaterPreset(100_000))
    }}
