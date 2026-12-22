package com.example.healtapp.data.network.api

import com.example.healtapp.data.network.dto.auth.ChangePasswordRequestDto
import com.example.healtapp.data.network.dto.auth.ForgotPasswordRequestDto
import com.example.healtapp.data.network.dto.auth.ResetPasswordRequestDto
import com.example.healtapp.data.network.dto.auth.NicknameCheckResponseDto
import com.example.healtapp.data.network.dto.auth.PasswordConfirmDto
import com.example.healtapp.data.network.dto.auth.RegisterRequestDto
import com.example.healtapp.data.network.dto.auth.RegisterStartResponseDto
import com.example.healtapp.data.network.dto.auth.RegisterVerifyDto
import com.example.healtapp.data.network.dto.auth.TokenResponseDto
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Tag
import com.example.healtapp.data.network.interceptor.RefreshOrigin

import com.example.healtapp.data.network.dto.auth.RefreshTokenRequestDto

interface AuthApi {

    @GET("auth/check-nickname")
    suspend fun checkNickname(@Query("nickname") nickname: String): NicknameCheckResponseDto

    @POST("auth/refresh")
    suspend fun refreshToken(@Body body: RefreshTokenRequestDto, @Tag origin: RefreshOrigin): TokenResponseDto

    @POST("auth/delete-account")
    suspend fun deleteAccount(@Body body: PasswordConfirmDto): Map<String, String>

    @FormUrlEncoded
    @POST("auth/login")
    suspend fun login(
        @Field("username") username: String,
        @Field("password") password: String
    ): TokenResponseDto

    @POST("auth/register/start")
    suspend fun registerStart(@Body body: RegisterRequestDto): RegisterStartResponseDto

    @POST("auth/register/complete")
    suspend fun registerComplete(@Body body: RegisterVerifyDto): TokenResponseDto

    @POST("auth/forgot-password")
    suspend fun forgotPassword(@Body body: ForgotPasswordRequestDto): RegisterStartResponseDto

    @POST("auth/reset-password")
    suspend fun resetPassword(@Body body: ResetPasswordRequestDto): RegisterStartResponseDto

    @POST("auth/change-password")
    suspend fun changePassword(@Body body: ChangePasswordRequestDto): Map<String, String>
}