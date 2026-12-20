package com.example.healtapp.features.dashboard.ui

internal object DashboardHeaderMotion {
    fun collapseFraction(scrollOffset: Int, collapseDistance: Int): Float {
        if (collapseDistance <= 0) return 1f
        return (scrollOffset.toFloat() / collapseDistance.toFloat()).coerceIn(0f, 1f)
    }
}
