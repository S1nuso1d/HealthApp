package com.example.healtapp.domain.repository

import com.example.healtapp.data.network.dto.dataimport.CsvImportRequestDto
import com.example.healtapp.data.network.dto.dataimport.ImportBatchRequestDto
import com.example.healtapp.data.network.dto.dataimport.ImportBatchResponseDto

import com.example.healtapp.data.network.dto.dataimport.HealthConnectStepsResponseDto

import com.example.healtapp.data.network.dto.dataimport.HealthConnectRecordsSnapshot

interface ImportRepository {
    suspend fun importHealthConnectRecords(readSnapshot: suspend () -> HealthConnectRecordsSnapshot): Result<ImportBatchResponseDto>
    suspend fun importHealthConnectSteps(
        readObservations: suspend () -> Map<String, Int>,
    ): Result<HealthConnectStepsResponseDto?>
    suspend fun importBatch(request: ImportBatchRequestDto): Result<ImportBatchResponseDto>
    suspend fun importCsv(text: String): Result<ImportBatchResponseDto>
}

class ServerConfirmationRequired : Exception()
