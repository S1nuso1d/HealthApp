package com.example.healtapp.data.network.api

import com.example.healtapp.data.network.dto.hydration.CreateHydrationRequestDto
import com.example.healtapp.data.network.dto.hydration.HydrationDto
import com.example.healtapp.data.network.dto.hydration.HydrationSummaryDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface HydrationApi {

    @GET("hydration/history")
    suspend fun getHydrationHistory(@Header("X-Expected-User-Id") expectedUserId: Int? = null): List<HydrationDto>

    @GET("hydration/today")
    suspend fun getTodayHydrationSummary(): HydrationSummaryDto

    @POST("hydration/")
    suspend fun addHydration(
        @Body request: CreateHydrationRequestDto,
        @Header("X-Expected-User-Id") expectedUserId: Int? = null,
        @Header("Idempotency-Key") key: String? = null,
    ): HydrationDto

    @PUT("hydration/{id}")
    suspend fun updateHydration(
        @Path("id") id: Int,
        @Body request: CreateHydrationRequestDto,
        @Header("X-Expected-User-Id") expectedUserId: Int? = null,
        @Header("Idempotency-Key") key: String? = null,
        @Header("If-Match") ifMatch: String? = null,
    ): HydrationDto

    @DELETE("hydration/{id}")
    suspend fun deleteHydration(
        @Path("id") id: Int,
        @Header("X-Expected-User-Id") expectedUserId: Int? = null,
        @Header("Idempotency-Key") key: String? = null,
        @Header("If-Match") ifMatch: String? = null,
    ): Map<String, String>
}
