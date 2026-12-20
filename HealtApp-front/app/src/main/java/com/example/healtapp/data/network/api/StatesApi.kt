package com.example.healtapp.data.network.api

import com.example.healtapp.data.network.dto.wellness.UserStateCreateDto
import com.example.healtapp.data.network.dto.wellness.UserStateDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface StatesApi {
    @POST("states/")
    suspend fun createState(
        @Body body: UserStateCreateDto,
        @Header("X-Expected-User-Id") expectedUserId: Int? = null,
        @Header("Idempotency-Key") key: String? = null,
    ): UserStateDto

    @PUT("states/{id}")
    suspend fun updateState(
        @Path("id") id: Int,
        @Body body: UserStateCreateDto,
        @Header("X-Expected-User-Id") expectedUserId: Int? = null,
        @Header("Idempotency-Key") key: String? = null,
        @Header("If-Match") ifMatch: String? = null,
    ): UserStateDto

    @DELETE("states/{id}")
    suspend fun deleteState(
        @Path("id") id: Int,
        @Header("X-Expected-User-Id") expectedUserId: Int? = null,
        @Header("Idempotency-Key") key: String? = null,
        @Header("If-Match") ifMatch: String? = null,
    ): Map<String, String>

    @GET("states/")
    suspend fun listStates(@Header("X-Expected-User-Id") expectedUserId: Int? = null): List<UserStateDto>
}
