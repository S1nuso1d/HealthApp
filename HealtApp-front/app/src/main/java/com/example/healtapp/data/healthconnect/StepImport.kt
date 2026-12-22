package com.example.healtapp.data.healthconnect

import com.example.healtapp.data.network.dto.dataimport.HealthConnectDailyStepsDataDto
import com.example.healtapp.data.network.dto.dataimport.HealthConnectStepChangeDto
import com.example.healtapp.data.network.dto.dataimport.HealthConnectStepsRequestDto
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

internal fun stepImportRequest(
    userId: Int,
    observedSteps: Map<String, Int>,
    observedAt: Instant,
): HealthConnectStepsRequestDto = HealthConnectStepsRequestDto(
    expected_user_id = userId,
    changes = observedSteps.toSortedMap().map { (date, steps) ->
        HealthConnectStepChangeDto(
            external_id = date,
            modified_at = observedAt.toString(),
            data = HealthConnectDailyStepsDataDto(
                recorded_at = LocalDate.parse(date).atStartOfDay().toInstant(ZoneOffset.UTC).toString(),
                text_value = date,
                value1 = steps,
            ),
        )
    },
)
