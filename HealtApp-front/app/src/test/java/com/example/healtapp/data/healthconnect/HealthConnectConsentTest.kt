package com.example.healtapp.data.healthconnect

import com.example.healtapp.data.network.offline.OfflineScope
import org.junit.Assert.*
import org.junit.Test

class HealthConnectConsentTest {
    private val a = HealthConnectAccount(OfflineScope("https://a.example/", 1), "login-a")
    private val b = HealthConnectAccount(OfflineScope("https://a.example/", 2), "login-b")

    @Test fun noGrantForNewAccountEvenWithSameServer() {
        assertNull(HealthConnectConsentState(b).grantFor(a.scope.origin))
        assertFalse(HealthConnectConsentState(b).canChange(a, a.scope.origin))
        assertNull(HealthConnectConsentState(a, "grant-a").grantFor("https://other.example/"))
    }

    @Test fun staleReadIsRejectedOnRevokeRegrantOrNewLogin() {
        val grant = HealthConnectConsentState(a, "grant-a").grantFor(a.scope.origin)!!
        requireHealthConnectGrant(grant, grant)
        for (replacement in listOf(
            HealthConnectConsentState(a),
            HealthConnectConsentState(a, "grant-new"),
            HealthConnectConsentState(a.copy(sessionId = "new-login"), "grant-a"),
            HealthConnectConsentState(b, "grant-b"),
        )) {
            assertThrows(HealthConnectConsentRequired::class.java) {
                requireHealthConnectGrant(grant, replacement.grantFor(a.scope.origin))
            }
        }
    }

    @Test fun egressRejectsRevokedOrUnknownAndroidRecordPermissions() {
        val permissions = mapOf("StepsDaily" to "steps", "SleepSessionRecord" to "sleep")
        checkReadPermissions(setOf("StepsDaily"), permissions, setOf("steps"))
        assertThrows(SecurityException::class.java) {
            checkReadPermissions(setOf("StepsDaily", "SleepSessionRecord"), permissions, setOf("steps"))
        }
        assertThrows(SecurityException::class.java) {
            checkReadPermissions(setOf("UnknownRecord"), permissions, setOf("steps", "sleep"))
        }
    }
}
