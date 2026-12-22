package com.example.healtapp.data.repository

import com.example.healtapp.data.network.api.AuthApi
import com.example.healtapp.data.network.ApiServerConfig
import com.example.healtapp.data.network.dto.auth.ChangePasswordRequestDto
import com.example.healtapp.data.network.dto.auth.ForgotPasswordRequestDto
import com.example.healtapp.data.network.dto.auth.ResetPasswordRequestDto
import com.example.healtapp.data.network.dto.auth.PasswordConfirmDto
import com.example.healtapp.data.network.dto.auth.RegisterProfileDraftDto
import com.example.healtapp.data.network.dto.auth.RegisterRequestDto
import com.example.healtapp.data.network.dto.auth.RegisterVerifyDto
import com.example.healtapp.data.network.realtime.RealtimeUpdatesClient
import com.example.healtapp.data.preferences.DashboardCache
import com.example.healtapp.data.preferences.ProfileCache
import com.example.healtapp.data.preferences.TokenStorage
import com.example.healtapp.data.preferences.TrainingPrefs
import com.example.healtapp.domain.repository.AuthRepository
import com.example.healtapp.domain.repository.NicknameAvailability
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.example.healtapp.data.preferences.WidgetSnapshotStore
import com.example.healtapp.widget.refreshAllWidgets
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor(
    private val authApi: AuthApi,
    private val serverConfig: ApiServerConfig,
    private val tokenStorage: TokenStorage,
    private val profileCache: ProfileCache,
    private val dashboardCache: DashboardCache,
    private val trainingPrefs: TrainingPrefs,
    private val realtimeUpdatesClient: RealtimeUpdatesClient,
    private val widgetSnapshotStore: WidgetSnapshotStore,
    @ApplicationContext private val appContext: Context,
) : AuthRepository {

    private suspend fun clearLocalUserData() {
        profileCache.clear()
        dashboardCache.clear()
        trainingPrefs.clear()
        widgetSnapshotStore.clear()
        refreshAllWidgets(appContext)
    }

    override suspend fun login(email: String, password: String): Result<Unit> {
        return runCatching {
            serverConfig.withStableEndpoint {
                clearLocalUserData()
                val response = authApi.login(
                    username = email,
                    password = password,
                )
                tokenStorage.saveTokens(response.access_token, response.refresh_token, serverConfig.networkBaseUrl())
            }
            realtimeUpdatesClient.start()
        }
    }

    override suspend fun sendRegistrationCode(email: String, password: String): Result<String> {
        return runCatching {
            authApi.registerStart(
                RegisterRequestDto(
                    email = email,
                    password = password,
                ),
            ).message
        }
    }

    override suspend fun checkNickname(nickname: String): Result<NicknameAvailability> {
        return runCatching {
            val response = authApi.checkNickname(nickname.trim())
            NicknameAvailability(
                available = response.available,
                message = response.message,
            )
        }
    }

    override suspend fun confirmRegistration(
        email: String,
        password: String,
        code: String,
        profile: RegisterProfileDraftDto?,
    ): Result<Unit> {
        return runCatching {
            serverConfig.withStableEndpoint {
                clearLocalUserData()
                val response = authApi.registerComplete(
                    RegisterVerifyDto(
                        email = email,
                        password = password,
                        code = code.trim(),
                        profile = profile,
                    ),
                )
                tokenStorage.saveTokens(response.access_token, response.refresh_token, serverConfig.networkBaseUrl())
            }
            realtimeUpdatesClient.start()
        }
    }

    override suspend fun logout() = serverConfig.withSessionLock {
        realtimeUpdatesClient.stop()
        tokenStorage.clearToken()
        clearLocalUserData()
    }

    override suspend fun deleteAccount(password: String): Result<Unit> {
        return runCatching {
            serverConfig.withStableEndpoint {
                authApi.deleteAccount(PasswordConfirmDto(password = password))
                realtimeUpdatesClient.stop()
                tokenStorage.clearToken()
                clearLocalUserData()
            }
        }
    }

    override suspend fun forgotPassword(email: String): Result<String> {
        return runCatching {
            authApi.forgotPassword(ForgotPasswordRequestDto(email = email.trim())).message
        }
    }

    override suspend fun resetPassword(email: String, code: String, newPassword: String): Result<String> {
        return runCatching {
            authApi.resetPassword(
                ResetPasswordRequestDto(
                    email = email.trim(),
                    code = code.trim(),
                    newPassword = newPassword,
                ),
            ).message
        }
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        return runCatching {
            authApi.changePassword(
                ChangePasswordRequestDto(
                    currentPassword = currentPassword,
                    newPassword = newPassword,
                ),
            )
            Unit
        }
    }
}