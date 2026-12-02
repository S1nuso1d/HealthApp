package com.example.healtapp.data.network.api

import com.example.healtapp.data.network.dto.daytag.DayTagDto
import com.example.healtapp.data.network.dto.daytag.DayTagRequestDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Пометки дней: болезнь, поездка, стресс. Такие дни не учитываются в закономерностях. */
interface DayTagApi {
    @GET("day-tags")
    suspend fun list(@Query("days") days: Int = 7): List<DayTagDto>

    @PUT("day-tags/{day}")
    suspend fun set(@Path("day") day: String, @Body body: DayTagRequestDto): DayTagDto

    @DELETE("day-tags/{day}")
    suspend fun clear(@Path("day") day: String): Map<String, String>
}
