package com.example.healtapp.features.meal.presentation

import com.example.healtapp.data.network.api.ProfileApi
import com.example.healtapp.data.network.dto.profile.MealPreferencesDto
import com.google.gson.GsonBuilder
import kotlinx.coroutines.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import javax.inject.Inject

class MealPreferencesRemote @Inject constructor(private val api: ProfileApi) {
    private val serializer = GsonBuilder().serializeNulls().create()

    suspend fun load(): Result<MealPreferencesDto?> = attempt {
        val response = api.getMealPreferences()
        if (!response.isSuccessful) throw HttpException(response)
        response.body()
    }

    suspend fun save(snapshot: MealPreferencesDto): Result<MealPreferencesDto> = attempt {
        api.updateMealPreferences(serializer.toJson(snapshot).toRequestBody("application/json".toMediaType()))
    }

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        Result.failure(failure)
    }
}
