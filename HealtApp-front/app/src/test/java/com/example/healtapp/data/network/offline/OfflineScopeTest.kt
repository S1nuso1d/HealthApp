package com.example.healtapp.data.network.offline

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineScopeTest {
    private val serverA = OfflineScope("https://a.example/", 1)

    @Test fun onlyExactOriginAndOwnerMayReplay() {
        assertTrue(canReplayOffline(serverA, serverA))
        assertFalse(canReplayOffline(serverA, OfflineScope("https://b.example/", 1)))
        assertFalse(canReplayOffline(serverA, OfflineScope("https://a.example/", 2)))
    }

    @Test fun legacyAndSignedOutRecordsAreNotReplayed() {
        assertFalse(canReplayOffline(null, serverA))
        assertFalse(canReplayOffline(serverA, null))
        assertFalse(canReplayOffline(null, null))
    }
    @Test fun migratedLegacyEntriesStayReadableWithoutGainingAuthorization() {
        val gson = Gson()
        val legacy = gson.fromJson(
            """{"id":"legacy","path":"sleep/","method":"POST","body":"{}"}""",
            OfflineAction::class.java,
        )
        val fresh = OfflineAction(path = "sleep/", method = "POST", body = "{}", scope = serverA)
        val restored = gson.fromJson(gson.toJson(fresh), OfflineAction::class.java)
        assertEquals("legacy", legacy.id)
        assertFalse(canReplayOffline(legacy.scope, serverA))
        assertTrue(canReplayOffline(restored.scope, serverA))
    }
}
