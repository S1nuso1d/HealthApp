package com.example.healtapp.data.network.api

import com.example.healtapp.data.network.dto.profile.ProfileDto
import com.example.healtapp.data.network.dto.profile.NutritionTargetsUpdateDto
import com.example.healtapp.data.network.dto.profile.UpdateProfileRequestDto
import com.example.healtapp.data.network.dto.profile.MealPreferencesDto
import okhttp3.RequestBody
import retrofit2.Response
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part

interface ProfileApi {

    @GET("profile/meal-preferences")
    suspend fun getMealPreferences(): Response<MealPreferencesDto?>

    @PUT("profile/meal-preferences")
    suspend fun updateMealPreferences(@Body request: RequestBody): MealPreferencesDto

    @GET("profile/me")
    suspend fun getMyProfile(): ProfileDto

    @PUT("profile/me")
    suspend fun updateMyProfile(
        @Body request: UpdateProfileRequestDto,
    ): ProfileDto

    @PUT("profile/me")
    suspend fun updateNutritionTargets(
        @Body request: NutritionTargetsUpdateDto,
    ): ProfileDto

    @Multipart
    @POST("profile/me/avatar")
    suspend fun uploadAvatar(
        @Part file: MultipartBody.Part,
    ): ProfileDto

    @DELETE("profile/me/avatar")
    suspend fun deleteAvatar(): ProfileDto
}