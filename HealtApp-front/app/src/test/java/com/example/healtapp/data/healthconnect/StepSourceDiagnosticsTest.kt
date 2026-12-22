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
    @Test
    fun onlyExactKnownPackagesGetFriendlyNames() {
        assertEquals("Mi Fitness", stepWriterLabel("com.xiaomi.wearable"))
        assertEquals("Zepp Life", stepWriterLabel("com.xiaomi.hm.health"))
        assertEquals("Zepp", stepWriterLabel("com.huami.watch.hmwatchmanager"))
        assertEquals("com.xiaomi.wearable.dev", stepWriterLabel("com.xiaomi.wearable.dev"))
        assertEquals("example.writer", stepWriterLabel("example.writer"))
    }
}
