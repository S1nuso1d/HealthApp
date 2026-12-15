package com.example.healtapp.core.feature

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoFeatureGateTest {

    @Test
    fun experimentalFeaturesAreHiddenByDefault() {
        DemoFeature.values().forEach { feature ->
            assertFalse(DemoFeatureGate.isAvailable(feature, demoModeEnabled = false))
        }
    }

    @Test
    fun experimentalFeaturesAreAvailableInDemoMode() {
        DemoFeature.values().forEach { feature ->
            assertTrue(DemoFeatureGate.isAvailable(feature, demoModeEnabled = true))
        }
    }

    @Test
    fun availableFeaturesContainsAllFeaturesOnlyInDemoMode() {
        assertTrue(DemoFeatureGate.availableFeatures(demoModeEnabled = false).isEmpty())
        assertTrue(
            DemoFeatureGate.availableFeatures(demoModeEnabled = true)
                .containsAll(DemoFeature.values().toSet())
        )
    }
}
