package com.example.healtapp.data.network.dto.auth

import com.google.gson.annotations.SerializedName

data class ResetPasswordRequestDto(
    val email: String,
    val code: String,
    @SerializedName("new_password")
    val newPassword: String,
)
