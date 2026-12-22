package com.example.healtapp.data.repository

import com.example.healtapp.data.network.api.ImportApi
import com.example.healtapp.data.network.dto.dataimport.CsvImportRequestDto
import com.example.healtapp.data.network.dto.dataimport.ImportBatchRequestDto
import com.example.healtapp.data.network.dto.dataimport.ImportBatchResponseDto
import com.example.healtapp.domain.repository.ImportRepository
import com.example.healtapp.domain.repository.ServerConfirmationRequired
import com.example.healtapp.data.healthconnect.stepImportRequest
import com.example.healtapp.data.healthconnect.HealthConnectConsent
import com.example.healtapp.data.healthconnect.HealthConnectReader
import com.example.healtapp.data.network.ApiServerConfig
import com.example.healtapp.data.network.api.ProfileApi
import com.example.healtapp.data.network.dto.dataimport.HealthConnectStepsResponseDto
import com.example.healtapp.data.preferences.TokenStorage
import kotlinx.coroutines.CancellationException
import java.time.Instant
import com.example.healtapp.data.network.dto.dataimport.HealthConnectRecordsRequestDto
import com.example.healtapp.data.network.dto.dataimport.HealthConnectRecordsSnapshot
import javax.inject.Inject

class ImportRepositoryImpl @Inject constructor(
    private val api: ImportApi,
    private val profileApi: ProfileApi,
    private val serverConfig: ApiServerConfig,
    private val tokenStorage: TokenStorage,
    private val healthConnectConsent: HealthConnectConsent,
    private val healthConnectReader: HealthConnectReader,
) : ImportRepository {

    override suspend fun importHealthConnectSteps(
        readObservations: suspend () -> Map<String, Int>,
    ): Result<HealthConnectStepsResponseDto?> = try {
        val response = serverConfig.withStableEndpoint {
            val origin = serverConfig.networkBaseUrl()
            val grant = healthConnectConsent.requireGrant()
            val session = tokenStorage.readSessionTokens(origin)
            val observations = readObservations()
            healthConnectConsent.recheck(grant)
            if (observations.isEmpty()) return@withStableEndpoint null
            if (tokenStorage.offlineScope()?.origin != origin) throw ServerConfirmationRequired()
            check(!session.first.isNullOrBlank()) { "Войди в HealthApp, чтобы отправить шаги на сервер" }
            check(tokenStorage.readSessionTokens(origin) == session) { "Сессия изменилась. Повтори синхронизацию" }

            val profile = profileApi.getMyProfile()
            check(profile.user_id == grant.account.scope.userId) { "Аккаунт изменился. Повторите синхронизацию." }
            check(tokenStorage.readSessionTokens(origin) == session) { "Сессия изменилась. Повтори синхронизацию" }
            healthConnectReader.requireUploadPermissions(grant, setOf("StepsDaily"))
            api.importHealthConnectSteps(stepImportRequest(profile.user_id, observations, Instant.now()))
        }
        Result.success(response)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun importHealthConnectRecords(
        readSnapshot: suspend () -> HealthConnectRecordsSnapshot,
    ): Result<ImportBatchResponseDto> = try {
        val response = serverConfig.withStableEndpoint {
            val origin = serverConfig.networkBaseUrl()
            val grant = healthConnectConsent.requireGrant()
            val session = tokenStorage.readSessionTokens(origin)
            val snapshot = readSnapshot()
            healthConnectConsent.recheck(grant)
            var result = ImportBatchResponseDto(warnings = snapshot.warnings)
            if (snapshot.records.isEmpty()) return@withStableEndpoint result
            if (tokenStorage.offlineScope()?.origin != origin) throw ServerConfirmationRequired()
            check(!session.first.isNullOrBlank()) { "Вход в HealthApp необходим для отправки данных" }
            check(tokenStorage.readSessionTokens(origin) == session) { "Сессия изменилась. Повтори синхронизацию" }

            val profile = profileApi.getMyProfile()
            check(profile.user_id == grant.account.scope.userId) { "Аккаунт изменился. Повторите синхронизацию." }
            for (chunk in snapshot.records.chunked(500)) {
                if (tokenStorage.readSessionTokens(origin) != session) {
                    if (result.applied == 0) error("Сессия изменилась. Повтори синхронизацию")
                    result = result.copy(warnings = result.warnings + "Сессия изменилась. Оставшиеся записи не отправлены.")
                    break
                }
                val received = try {
                    healthConnectReader.requireUploadPermissions(grant, chunk.map { it.record_type }.toSet())
                    api.importHealthConnectRecords(HealthConnectRecordsRequestDto(profile.user_id, chunk))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (result.applied == 0) throw e
                    result = result.copy(warnings = result.warnings + "Получен неполный результат. Повтори синхронизацию.")
                    break
                }
                result = ImportBatchResponseDto(
                    hydration_created = result.hydration_created + received.hydration_created,
                    meals_created = result.meals_created + received.meals_created,
                    sleeps_created = result.sleeps_created + received.sleeps_created,
                    activities_created = result.activities_created + received.activities_created,
                    health_samples_created = result.health_samples_created + received.health_samples_created,
                    errors = result.errors + received.errors.orEmpty(),
                    applied = result.applied + received.applied,
                    warnings = result.warnings + received.warnings.orEmpty(),
                )
            }
            result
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
