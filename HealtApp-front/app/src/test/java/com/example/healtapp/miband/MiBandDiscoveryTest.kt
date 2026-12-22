package com.example.healtapp.miband

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiBandDiscoveryTest {
    @Test
    fun onlyBand8StandardNamesGiveAModelHint() {
        assertTrue(isStandardBand8NameHint("Xiaomi Smart Band 8"))
        assertTrue(isStandardBand8NameHint("M2239B1"))
        assertFalse(isStandardBand8NameHint("Xiaomi Smart Band 8 Active"))
        assertFalse(isStandardBand8NameHint("Smart Band 8 Pro"))
        assertFalse(isStandardBand8NameHint("Smart Band 80"))
        assertFalse(isStandardBand8NameHint("Xiaomi Band"))
    }
}
