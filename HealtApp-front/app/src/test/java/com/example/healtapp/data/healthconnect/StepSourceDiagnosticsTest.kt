package com.example.healtapp.data.healthconnect

import org.junit.Assert.assertEquals
import org.junit.Test

class StepSourceDiagnosticsTest {
    @Test
    fun onlyObservedUniqueWriterPackagesBecomeFindings() {
        assertEquals(
            StepSourceDiagnostics.Observed(listOf("com.android.healthconnect", "com.xiaomi.wearable")),
            classifyStepSourceWriters(listOf("com.xiaomi.wearable", "", "com.android.healthconnect", "com.xiaomi.wearable")),
        )
    }

    @Test
    fun emptyAggregationDoesNotClaimAConnection() {
        assertEquals(StepSourceDiagnostics.Empty, classifyStepSourceWriters(emptyList()))
    }
}
