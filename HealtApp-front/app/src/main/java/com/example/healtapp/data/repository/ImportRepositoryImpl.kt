package com.example.healtapp.data.repository

import com.example.healtapp.data.network.api.ImportApi
import com.example.healtapp.data.network.dto.dataimport.CsvImportRequestDto
import com.example.healtapp.data.network.dto.dataimport.ImportBatchRequestDto
import com.example.healtapp.data.network.dto.dataimport.ImportBatchResponseDto
import com.example.healtapp.domain.repository.ImportRepository
import com.example.healtapp.domain.repository.ServerConfirmationRequired
import com.example.healtapp.data.healthconnect.stepImportRequest
import com.example.healtapp.data.network.ApiServerConfig
import com.example.healtapp.data.network.api.ProfileApi
import com.example.healtapp.data.network.dto.dataimport.HealthConnectStepsResponseDto
import com.example.healtapp.data.preferences.TokenStorage
import kotlinx.coroutines.CancellationException
import java.time.Instant
import javax.inject.Inject

class ImportRepositoryImpl @Inject constructor(
    private val api: ImportApi,
    private val profileApi: ProfileApi,
    private val serverConfig: ApiServerConfig,
    private val tokenStorage: TokenStorage,
) : ImportRepository {

    override suspend fun importHealthConnectSteps(
        readObservations: suspend () -> Map<String, Int>,
    ): Result<HealthConnectStepsResponseDto?> = try {
        val response = serverConfig.withStableEndpoint {
            val origin = serverConfig.networkBaseUrl()
            val session = tokenStorage.readSessionTokens(origin)
            val observations = readObservations()
            if (observations.isEmpty()) return@withStableEndpoint null
            if (tokenStorage.offlineScope()?.origin != origin) throw ServerConfirmationRequired()
            check(!session.first.isNullOrBlank()) { "Войди в HealthApp, чтобы отправить шаги на сервер" }
            check(tokenStorage.readSessionTokens(origin) == session) { "Сессия изменилась. Повтори синхронизацию" }

            val profile = profileApi.getMyProfile()
            check(tokenStorage.readSessionTokens(origin) == session) { "Сессия изменилась. Повтори синхронизацию" }
            api.importHealthConnectSteps(stepImportRequest(profile.user_id, observations, Instant.now()))
        }
        Result.success(response)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun importBatch(request: ImportBatchRequestDto): Result<ImportBatchResponseDto> {
        return runCatching { api.importBatch(request) }
    }

    override suspend fun importCsv(text: String): Result<ImportBatchResponseDto> {
        return runCatching { api.importCsv(CsvImportRequestDto(text = text)) }
    }
}
