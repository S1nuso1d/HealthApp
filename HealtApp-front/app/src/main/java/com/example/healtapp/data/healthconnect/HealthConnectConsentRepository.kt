package com.example.healtapp.data.healthconnect

import com.example.healtapp.data.network.ApiServerConfig
import com.example.healtapp.data.preferences.TokenStorage
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Singleton
class HealthConnectConsent @Inject constructor(
    private val tokens: TokenStorage,
    private val server: ApiServerConfig,
) {
    private suspend fun origin(): String? = try {
        server.networkBaseUrl()
    } catch (_: IOException) {
        null
    }

    internal val states = tokens.healthConnectConsentFlow().map { state ->
        state.takeIf { it.account?.scope?.origin == origin() } ?: HealthConnectConsentState(null)
    }.distinctUntilChanged()

    internal suspend fun grant(): HealthConnectGrant? =
        origin()?.let { tokens.healthConnectConsent().grantFor(it) }

    internal suspend fun requireGrant(): HealthConnectGrant = grant() ?: throw HealthConnectConsentRequired()

    internal suspend fun recheck(expected: HealthConnectGrant) = requireHealthConnectGrant(expected, grant())

    internal suspend fun setEnabled(account: HealthConnectAccount, enabled: Boolean): Boolean =
        origin()?.let { tokens.setHealthConnectConsent(account, it, enabled) } ?: false
}
