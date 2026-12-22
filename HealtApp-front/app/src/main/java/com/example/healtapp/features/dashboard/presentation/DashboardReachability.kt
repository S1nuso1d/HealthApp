package com.example.healtapp.features.dashboard.presentation

import com.example.healtapp.data.network.isOfflineLike
import java.io.InterruptedIOException
import java.net.SocketException

enum class DashboardReachability {
    Unknown,
    Reachable,
    Offline,
    LoadError;

    internal fun showOfflineCache(hasDashboardData: Boolean): Boolean = this == Offline && hasDashboardData
}

/** Pass only direct server responses: a successful local cache read is not connectivity evidence. */
internal fun dashboardReachability(requests: List<Result<*>>): DashboardReachability = when {
    requests.isEmpty() -> DashboardReachability.Unknown
    requests.any { it.isSuccess } -> DashboardReachability.Reachable
    requests.all { result ->
        val error = result.exceptionOrNull()
        error?.isOfflineLike() == true || error is SocketException ||
            (error is InterruptedIOException && error.message?.contains("timeout", ignoreCase = true) == true)
    } -> DashboardReachability.Offline
    else -> DashboardReachability.LoadError
}
