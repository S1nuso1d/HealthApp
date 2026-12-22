package com.example.healtapp.features.insights

import com.example.healtapp.core.common.analyticsUnitLabel
import com.example.healtapp.core.common.localizeAnalyticsScoreText
import org.junit.Assert.assertEquals
import org.junit.Test

class AnalyticsPresentationTest {
    @Test
    fun scoreIsShownAsTenPointScale() {
        assertEquals("из 10", analyticsUnitLabel("score_1_10"))
        assertEquals("из 10", analyticsUnitLabel("score_1__10"))
        assertEquals("из 10", analyticsUnitLabel("из 10"))
    }

    @Test
    fun knownUnitsStayReadableWithoutInventingUnknownUnits() {
        assertEquals("ч", analyticsUnitLabel("hours"))
        assertEquals("ч", analyticsUnitLabel("hour_of_day"))
        assertEquals("мл", analyticsUnitLabel("ml"))
        assertEquals("балл", analyticsUnitLabel("points"))
        assertEquals("", analyticsUnitLabel("unknown_unit"))
        assertEquals("", analyticsUnitLabel(null))
    }

    @Test
    fun proofTextAlsoLocalizesBothScoreTokens() {
        assertEquals("Энергия 4,9 из 10, без фактора — 7,3 из 10.",
            localizeAnalyticsScoreText("Энергия 4,9 score_1_10, без фактора — 7,3 score_1__10."))
        assertEquals("Сон 7,5 ч.", localizeAnalyticsScoreText("Сон 7,5 ч."))
    }
}
