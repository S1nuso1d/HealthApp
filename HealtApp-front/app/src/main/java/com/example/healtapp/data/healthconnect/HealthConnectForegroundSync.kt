package com.example.healtapp.data.healthconnect

import com.example.healtapp.data.network.dto.dataimport.ImportBatchResponseDto
import com.example.healtapp.domain.repository.ImportRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Raw records are imported only after a user action until incremental sync is available. */
@Singleton
class HealthConnectForegroundSync @Inject constructor(
    private val reader: HealthConnectReader,
    private val importRepository: ImportRepository,
) {
    suspend fun importSleep(): Result<ImportBatchResponseDto> =
        importRepository.importHealthConnectRecords { reader.readRecordSnapshot(14, "SleepSessionRecord") }

    suspend fun importWorkouts(): Result<ImportBatchResponseDto> =
        importRepository.importHealthConnectRecords { reader.readRecordSnapshot(14, "ExerciseSessionRecord") }
}
