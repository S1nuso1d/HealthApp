package com.example.healtapp.features.dashboard.presentation

import java.net.ConnectException
import java.net.SocketTimeoutException
import org.junit.Assert.*
import org.junit.Test

class DashboardReachabilityTest {
    @Test fun cachedColdStartDoesNotClaimOfflineUntilRequestsFinish() {
        val unknown = dashboardReachability(emptyList())
        assertEquals(DashboardReachability.Unknown, unknown)
        assertFalse(unknown.showOfflineCache(hasDashboardData = true))
    }

    @Test fun confirmedConnectionFailuresShowOnlyWhenThereIsDataToKeep() {
        val offline = dashboardReachability(listOf(Result.failure<Unit>(ConnectException()),
            Result.failure<Unit>(SocketTimeoutException())))
        assertEquals(DashboardReachability.Offline, offline)
        assertTrue(offline.showOfflineCache(hasDashboardData = true))
        assertFalse(offline.showOfflineCache(hasDashboardData = false))
    }

    @Test fun successIncludingEmptyDataPreventsFalseOfflineAndClearsPreviousWarning() {
        val reached = dashboardReachability(listOf(Result.success(null), Result.failure<Unit>(ConnectException())))
        assertEquals(DashboardReachability.Reachable, reached)
        assertFalse(reached.showOfflineCache(hasDashboardData = true))
    }

    @Test fun nonNetworkFailureDoesNotClaimOffline() {
        val failure = dashboardReachability(listOf(Result.failure<Unit>(IllegalStateException("HTTP 403")),
            Result.failure<Unit>(SocketTimeoutException())))
        assertEquals(DashboardReachability.LoadError, failure)
        assertFalse(failure.showOfflineCache(hasDashboardData = true))
    }
}
