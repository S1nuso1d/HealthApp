package com.example.healtapp.data.repository

import com.example.healtapp.data.network.api.MealApi
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class TodayMealTransportTest {
    private fun repository(status: Int, json: String): MealRepositoryImpl {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            okhttp3.Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("Synthetic response")
                .body(json.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/")
            .client(client).addConverterFactory(GsonConverterFactory.create())
            .build().create(MealApi::class.java)
        return MealRepositoryImpl(api)
    }

    @Test fun noMealIsSuccessfulEmptyDiary() = runBlocking {
        val result = repository(200, "null").getTodayMeal()
        assertTrue("Empty diary should not report an error: ${result.exceptionOrNull()}", result.isSuccess)
        assertNull(result.getOrThrow())
    }

    @Test fun populatedDiaryDecodesActualMeal() = runBlocking {
        val result = repository(200, """{"id":1,"user_id":2,"meal_type":"breakfast","name":"Oats","calories":250,"meal_time":"2026-12-22T08:00:00","source":"manual"}""").getTodayMeal()
        assertEquals(250f, result.getOrThrow()!!.calories!!, 0.001f)
    }

    @Test fun serverErrorIsNotAnEmptyDiary() = runBlocking {
        val result = repository(503, "{} ").getTodayMeal()
        assertTrue(result.isFailure)
        assertEquals(503, (result.exceptionOrNull() as HttpException).code())
    }

    @Test fun invalidPayloadIsNotAnEmptyDiary() = runBlocking {
        assertTrue(repository(200, "[]").getTodayMeal().isFailure)
    }
}
