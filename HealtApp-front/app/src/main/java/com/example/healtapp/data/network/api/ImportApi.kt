package com.example.healtapp.data.network.api

import com.example.healtapp.data.network.dto.dataimport.CsvImportRequestDto
import com.example.healtapp.data.network.dto.dataimport.ImportBatchRequestDto
import com.example.healtapp.data.network.dto.dataimport.ImportBatchResponseDto
import com.example.healtapp.data.network.dto.dataimport.HealthConnectStepsRequestDto
import com.example.healtapp.data.network.dto.dataimport.HealthConnectStepsResponseDto
import com.example.healtapp.data.network.dto.dataimport.HealthConnectRecordsRequestDto
import retrofit2.http.Body
import retrofit2.http.POST

interface ImportApi {

    @POST("import/batch")
    suspend fun importBatch(@Body body: ImportBatchRequestDto): ImportBatchResponseDto

    @POST("import/health-connect/v1")
    suspend fun importHealthConnectSteps(@Body body: HealthConnectStepsRequestDto): HealthConnectStepsResponseDto

    @POST("import/health-connect/v1")
    suspend fun importHealthConnectRecords(@Body body: HealthConnectRecordsRequestDto): ImportBatchResponseDto

    @POST("import/csv")
    suspend fun importCsv(@Body body: CsvImportRequestDto): ImportBatchResponseDto
}
