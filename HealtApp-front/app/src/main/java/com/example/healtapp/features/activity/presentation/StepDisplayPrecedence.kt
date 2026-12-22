package com.example.healtapp.features.activity.presentation

import com.example.healtapp.data.network.dto.dashboard.GoalsCalendarDayDto

internal data class DisplayedSteps(val count: Int, val recorded: Boolean)

internal fun displaySteps(
    live: Int?,
    server: GoalsCalendarDayDto?,
    fallback: Int,
    fallbackRecorded: Boolean,
): DisplayedSteps = when {
    live != null -> DisplayedSteps(live, true)
    server?.steps_recorded != null -> DisplayedSteps(server.steps, server.steps_recorded)
    server?.steps_observed == true -> DisplayedSteps(server.steps, true)
    else -> DisplayedSteps(fallback, fallbackRecorded)
}
