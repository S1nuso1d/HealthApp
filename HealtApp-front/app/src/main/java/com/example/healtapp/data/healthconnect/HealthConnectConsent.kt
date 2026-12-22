package com.example.healtapp.data.healthconnect

import com.example.healtapp.data.network.offline.OfflineScope

@ConsistentCopyVisibility
data class HealthConnectAccount internal constructor(val scope: OfflineScope, val sessionId: String?)
internal data class HealthConnectConsentState(
    val account: HealthConnectAccount?,
    val grantId: String? = null,
) {
    fun grantFor(origin: String): HealthConnectGrant? =
        account?.takeIf { it.scope.origin == origin }?.let { owner ->
            grantId?.let { HealthConnectGrant(owner, it) }
        }

    fun canChange(expected: HealthConnectAccount, origin: String): Boolean =
        account == expected && expected.scope.origin == origin
}

internal data class HealthConnectGrant(val account: HealthConnectAccount, val id: String)

internal class HealthConnectConsentRequired : SecurityException(
    "Разрешите Health Connect для этого аккаунта в «Профиль → Интеграции».",
)

/** Reject stale data even if the same account has opted in again since the query started. */
internal fun requireHealthConnectGrant(
    expected: HealthConnectGrant,
    current: HealthConnectGrant?,
) {
    if (expected != current) throw HealthConnectConsentRequired()
}

internal fun checkReadPermissions(
    recordTypes: Set<String>,
    permissionsByType: Map<String, String>,
    granted: Set<String>,
) {
    if (recordTypes.any { permissionsByType[it] !in granted }) {
        throw SecurityException("Изменились разрешения Android на чтение из Health Connect. Повторите импорт.")
    }
}
