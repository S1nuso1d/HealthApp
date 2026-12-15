package com.example.healtapp.data.network.api

import com.example.healtapp.data.network.dto.health.MedicationIntakeCreateDto
import com.example.healtapp.data.network.dto.health.MedicationIntakeDto
import com.example.healtapp.data.network.dto.health.SymptomEntryCreateDto
import com.example.healtapp.data.network.dto.health.SymptomEntryDto
import com.example.healtapp.data.network.dto.health.SymptomEntryUpdateDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.PATCH
import retrofit2.http.Query

interface HealthDiaryApi {
    @POST("health-diary/symptoms")
    suspend fun createSymptom(@Body request: SymptomEntryCreateDto): SymptomEntryDto

    @GET("health-diary/symptoms")
    suspend fun getSymptoms(
        @Query("start_at") startAt: String? = null,
        @Query("end_at") endAt: String? = null,
        @Query("limit") limit: Int = 100,
        @Query("offset") offset: Int = 0,
    ): List<SymptomEntryDto>

    @PATCH("health-diary/symptoms/{entryId}")
    suspend fun updateSymptom(
        @Path("entryId") entryId: Int,
        @Body request: SymptomEntryUpdateDto,
    ): SymptomEntryDto

    @DELETE("health-diary/symptoms/{entryId}")
    suspend fun deleteSymptom(@Path("entryId") entryId: Int)

    @POST("health-diary/medication-intakes")
    suspend fun createMedicationIntake(
        @Body request: MedicationIntakeCreateDto,
    ): MedicationIntakeDto

    @GET("health-diary/medication-intakes")
    suspend fun getMedicationIntakes(
        @Query("start_at") startAt: String? = null,
        @Query("end_at") endAt: String? = null,
        @Query("limit") limit: Int = 100,
        @Query("offset") offset: Int = 0,
    ): List<MedicationIntakeDto>

    @DELETE("health-diary/medication-intakes/{entryId}")
    suspend fun deleteMedicationIntake(@Path("entryId") entryId: Int)
}
