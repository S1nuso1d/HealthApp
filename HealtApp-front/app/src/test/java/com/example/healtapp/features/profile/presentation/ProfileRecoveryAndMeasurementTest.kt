package com.example.healtapp.features.profile.presentation

import com.example.healtapp.data.preferences.WeightEntry
import com.example.healtapp.features.profile.ui.components.validWeightMeasurements
import com.example.healtapp.features.profile.ui.components.weightMeasurementDetails
import com.example.healtapp.features.settings.ui.notificationDeliveryWarning
import com.google.gson.Gson
import java.net.SocketTimeoutException
import org.junit.Assert.*
import org.junit.Test

class ProfileRecoveryAndMeasurementTest {
    @Test
    fun blockedAndroidDeliveryIsDistinctFromAppPreference() {
        assertNull(notificationDeliveryWarning(3, canPost = true))
        assertTrue(notificationDeliveryWarning(3, canPost = false).orEmpty().startsWith("В приложении включено, Android запретил"))
        assertEquals("Android запретил уведомления HealthApp.", notificationDeliveryWarning(0, canPost = false))
    }

    @Test
    fun transientErrorOffersRetryWhileValidationAndExpiredSessionGiveRecovery() {
        val network = profileSaveRecovery(SocketTimeoutException())
        assertTrue(network.canRetry)
        assertTrue(network.message.contains("остались в форме"))
        assertTrue(profileSaveRecoveryForStatus(503).canRetry)
        assertFalse(profileSaveRecoveryForStatus(401).canRetry)
        assertTrue(profileSaveRecoveryForStatus(401).message.contains("войти"))
        assertFalse(profileSaveRecoveryForStatus(422).canRetry)
    }

    @Test
    fun measurementsUseStoredDateAndOnlyKnownProvenance() {
        val legacy = Gson().fromJson("""{"date":"2026-11-18","weightKg":71.2}""", WeightEntry::class.java)
        val current = WeightEntry("2026-12-03", 70f, "manual")
        val ordered = validWeightMeasurements(listOf(current, legacy, WeightEntry("invalid", 69f), WeightEntry("2026-12-05", Float.NaN)))
        assertEquals(listOf(legacy, current), ordered)
        assertEquals("18 ноября 2026 · Источник не указан", weightMeasurementDetails(legacy))
        assertEquals("3 декабря 2026 · Введено вручную", weightMeasurementDetails(current))
        assertTrue(validWeightMeasurements(emptyList()).isEmpty())
    }
}
